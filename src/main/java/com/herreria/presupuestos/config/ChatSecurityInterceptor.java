package com.herreria.presupuestos.config;

import com.herreria.presupuestos.model.AutorMensaje;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Seguridad del chat. Se ejecuta con CADA mensaje STOMP que llega del navegador:
 *
 * <ul>
 *   <li>CONNECT: entra el herrero (si tiene su sesión iniciada) o un cliente que presenta un código
 *       de seguimiento que existe. Cualquier otro caso se rechaza.</li>
 *   <li>SUBSCRIBE / SEND: un cliente solo puede usar el canal de SU pedido; el herrero, cualquiera.
 *       Los destinos se comparan con una expresión regular estricta, así nadie puede suscribirse con
 *       comodines (por ejemplo /topic/chat/**) para espiar otros chats.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class ChatSecurityInterceptor implements ChannelInterceptor {

    public static final String ATTR_ROL = "chat.rol";
    public static final String ATTR_CODIGO = "chat.codigo";

    private static final String UUID_REGEX = "([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})";
    private static final Pattern DESTINO_CHAT = Pattern.compile("^/topic/chat/" + UUID_REGEX + "$");
    private static final Pattern DESTINO_ENVIO = Pattern.compile("^/app/chat/" + UUID_REGEX + "$");
    private static final String DESTINO_PANEL = "/topic/panel";

    private final PedidoRepository pedidoRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (acc == null || acc.getCommand() == null) {
            return message;
        }
        StompCommand comando = acc.getCommand();
        if (comando == StompCommand.CONNECT || comando == StompCommand.STOMP) {
            conectar(acc);
        } else if (comando == StompCommand.SUBSCRIBE) {
            suscribir(acc);
        } else if (comando == StompCommand.SEND) {
            enviar(acc);
        }
        return message;
    }

    private void conectar(StompHeaderAccessor acc) {
        Map<String, Object> sesion = sesion(acc);
        if (esHerrero(acc.getUser())) {
            sesion.put(ATTR_ROL, AutorMensaje.HERRERO);
            return;
        }
        UUID codigo = parsear(acc.getFirstNativeHeader("codigo"));
        if (codigo == null || !pedidoRepository.existsByCodigoSeguimiento(codigo)) {
            throw denegar("Código de seguimiento inválido");
        }
        sesion.put(ATTR_ROL, AutorMensaje.CLIENTE);
        sesion.put(ATTR_CODIGO, codigo.toString());
    }

    private void suscribir(StompHeaderAccessor acc) {
        Map<String, Object> sesion = sesion(acc);
        String destino = acc.getDestination();
        if (DESTINO_PANEL.equals(destino)) {
            exigirHerrero(sesion);
            return;
        }
        autorizarCanal(sesion, DESTINO_CHAT, destino);
    }

    private void enviar(StompHeaderAccessor acc) {
        autorizarCanal(sesion(acc), DESTINO_ENVIO, acc.getDestination());
    }

    private void autorizarCanal(Map<String, Object> sesion, Pattern patron, String destino) {
        Matcher m = destino == null ? null : patron.matcher(destino);
        if (m == null || !m.matches()) {
            throw denegar("Destino no permitido");
        }
        Object rol = sesion.get(ATTR_ROL);
        if (rol == AutorMensaje.HERRERO) {
            return;
        }
        String codigoDeLaSesion = (String) sesion.get(ATTR_CODIGO);
        if (rol != AutorMensaje.CLIENTE || codigoDeLaSesion == null || !codigoDeLaSesion.equalsIgnoreCase(m.group(1))) {
            throw denegar("No podés acceder al chat de otro pedido");
        }
    }

    private void exigirHerrero(Map<String, Object> sesion) {
        if (sesion.get(ATTR_ROL) != AutorMensaje.HERRERO) {
            throw denegar("Solo el herrero puede hacer esto");
        }
    }

    private Map<String, Object> sesion(StompHeaderAccessor acc) {
        Map<String, Object> sesion = acc.getSessionAttributes();
        if (sesion == null) {
            throw denegar("Sesión inválida");
        }
        return sesion;
    }

    private boolean esHerrero(Principal principal) {
        return principal instanceof Authentication auth && auth.isAuthenticated()
                && auth.getAuthorities().stream().anyMatch(a -> "ROLE_HERRERO".equals(a.getAuthority()));
    }

    private UUID parsear(String texto) {
        try {
            return texto == null ? null : UUID.fromString(texto);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private MessageDeliveryException denegar(String motivo) {
        return new MessageDeliveryException(motivo);
    }
}

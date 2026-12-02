package com.herreria.presupuestos.chat;

import com.herreria.presupuestos.config.ChatSecurityInterceptor;
import com.herreria.presupuestos.model.AutorMensaje;
import com.herreria.presupuestos.repository.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Reglas de seguridad del chat, probadas sin levantar el servidor. */
@ExtendWith(MockitoExtension.class)
class ChatSecurityInterceptorTest {

    @Mock PedidoRepository pedidos;
    ChatSecurityInterceptor interceptor;

    final UUID codigoA = UUID.randomUUID();
    final UUID codigoB = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        interceptor = new ChatSecurityInterceptor(pedidos);
        lenient().when(pedidos.existsByCodigoSeguimiento(any())).thenReturn(false);
        lenient().when(pedidos.existsByCodigoSeguimiento(codigoA)).thenReturn(true);
        lenient().when(pedidos.existsByCodigoSeguimiento(codigoB)).thenReturn(true);
    }

    private Message<byte[]> frame(StompCommand comando, Map<String, Object> sesion, Principal usuario, String destino, String codigoHeader) {
        StompHeaderAccessor acc = StompHeaderAccessor.create(comando);
        acc.setSessionAttributes(sesion);
        acc.setUser(usuario);
        if (destino != null) acc.setDestination(destino);
        if (codigoHeader != null) acc.addNativeHeader("codigo", codigoHeader);
        acc.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], acc.getMessageHeaders());
    }

    private Map<String, Object> conectarCliente(UUID codigo) {
        Map<String, Object> sesion = new HashMap<>();
        interceptor.preSend(frame(StompCommand.CONNECT, sesion, null, null, codigo.toString()), null);
        return sesion;
    }

    private Map<String, Object> conectarHerrero() {
        Map<String, Object> sesion = new HashMap<>();
        interceptor.preSend(frame(StompCommand.CONNECT, sesion, herrero(), null, null), null);
        return sesion;
    }

    private Principal herrero() {
        return new UsernamePasswordAuthenticationToken("herrero", "x", AuthorityUtils.createAuthorityList("ROLE_HERRERO"));
    }

    private void suscribir(Map<String, Object> sesion, String destino) {
        interceptor.preSend(frame(StompCommand.SUBSCRIBE, sesion, null, destino, null), null);
    }

    private void enviar(Map<String, Object> sesion, String destino) {
        interceptor.preSend(frame(StompCommand.SEND, sesion, null, destino, null), null);
    }

    // ---------------------------------------------------------------- CONNECT

    @Test
    void elClienteConUnCodigoExistenteEntraComoCliente() {
        Map<String, Object> sesion = conectarCliente(codigoA);

        assertThat(sesion).containsEntry(ChatSecurityInterceptor.ATTR_ROL, AutorMensaje.CLIENTE)
                .containsEntry(ChatSecurityInterceptor.ATTR_CODIGO, codigoA.toString());
    }

    @Test
    void sinCodigoNiSesionDeHerreroNoSePuedeConectar() {
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, new HashMap<>(), null, null, null), null))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void conCodigoInexistenteOMalFormadoSeRechaza() {
        assertThatThrownBy(() -> conectarCliente(UUID.randomUUID())).isInstanceOf(MessageDeliveryException.class);
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, new HashMap<>(), null, null, "no-es-uuid"), null))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void unUsuarioAnonimoDeSpringSecurityNoEsHerrero() {
        var anonimo = new AnonymousAuthenticationToken("k", "anon", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, new HashMap<>(), anonimo, null, null), null))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void unUsuarioAutenticadoSinRolHerreroTampocoEntra() {
        var otro = new UsernamePasswordAuthenticationToken("x", "x", AuthorityUtils.createAuthorityList("ROLE_USER"));
        assertThatThrownBy(() -> interceptor.preSend(frame(StompCommand.CONNECT, new HashMap<>(), otro, null, null), null))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void elHerreroEntraSinCodigo() {
        assertThat(conectarHerrero()).containsEntry(ChatSecurityInterceptor.ATTR_ROL, AutorMensaje.HERRERO);
    }

    // ---------------------------------------------------------------- SUBSCRIBE

    @Test
    void elClienteSoloPuedeSuscribirseASuPropioChat() {
        Map<String, Object> sesion = conectarCliente(codigoA);

        suscribir(sesion, "/topic/chat/" + codigoA);                      // permitido
        suscribir(sesion, "/topic/chat/" + codigoA.toString().toUpperCase());   // mayúsculas: es el mismo código
        assertThatThrownBy(() -> suscribir(sesion, "/topic/chat/" + codigoB)).isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void losComodinesNoSirvenParaEspiarOtrosChats() {
        Map<String, Object> sesion = conectarCliente(codigoA);

        for (String destino : new String[]{"/topic/chat/**", "/topic/chat/*", "/topic/**", "/topic/*", "/topic/chat/",
                "/topic/chat/" + codigoA + "/extra", "/topic/chat/" + codigoA + ".*", "/queue/x", "/user/queue/x"}) {
            assertThatThrownBy(() -> suscribir(sesion, destino)).as(destino).isInstanceOf(MessageDeliveryException.class);
        }
    }

    @Test
    void elClienteNoPuedeSuscribirseAlPanel() {
        assertThatThrownBy(() -> suscribir(conectarCliente(codigoA), "/topic/panel")).isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void elHerreroPuedeSuscribirseAlPanelYACualquierChat() {
        Map<String, Object> sesion = conectarHerrero();
        suscribir(sesion, "/topic/panel");
        suscribir(sesion, "/topic/chat/" + codigoA);
        suscribir(sesion, "/topic/chat/" + codigoB);
        assertThatThrownBy(() -> suscribir(sesion, "/topic/chat/**")).isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void sinHaberHechoConnectNoSePuedeSuscribir() {
        assertThatThrownBy(() -> suscribir(new HashMap<>(), "/topic/chat/" + codigoA)).isInstanceOf(MessageDeliveryException.class);
    }

    // ---------------------------------------------------------------- SEND

    @Test
    void elClienteSoloPuedeEscribirEnSuPropioChat() {
        Map<String, Object> sesion = conectarCliente(codigoA);

        enviar(sesion, "/app/chat/" + codigoA);
        assertThatThrownBy(() -> enviar(sesion, "/app/chat/" + codigoB)).isInstanceOf(MessageDeliveryException.class);
        assertThatThrownBy(() -> enviar(sesion, "/topic/chat/" + codigoA)).isInstanceOf(MessageDeliveryException.class);
        assertThatThrownBy(() -> enviar(sesion, "/app/otra-cosa")).isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void elHerreroPuedeEscribirEnCualquierChat() {
        Map<String, Object> sesion = conectarHerrero();
        enviar(sesion, "/app/chat/" + codigoA);
        enviar(sesion, "/app/chat/" + codigoB);
    }

    @Test
    void elRolNoSePuedeCambiarDesdeElNavegador() {
        // aunque el cliente mande un header "chat.rol", se ignora: el rol solo lo fija el servidor al conectar
        Map<String, Object> sesion = new HashMap<>();
        StompHeaderAccessor acc = StompHeaderAccessor.create(StompCommand.CONNECT);
        acc.setSessionAttributes(sesion);
        acc.addNativeHeader("codigo", codigoA.toString());
        acc.addNativeHeader("chat.rol", "HERRERO");
        interceptor.preSend(MessageBuilder.createMessage(new byte[0], acc.getMessageHeaders()), null);

        assertThat(sesion.get(ChatSecurityInterceptor.ATTR_ROL)).isEqualTo(AutorMensaje.CLIENTE);
    }
}

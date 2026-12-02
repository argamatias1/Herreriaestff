package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.config.ChatSecurityInterceptor;
import com.herreria.presupuestos.dto.EnviarMensaje;
import com.herreria.presupuestos.model.AutorMensaje;
import com.herreria.presupuestos.service.ChatService;
import com.herreria.presupuestos.service.RecursoNoEncontradoException;
import com.herreria.presupuestos.service.ValidacionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;

import java.util.Map;

/** Mensajes de texto que llegan por WebSocket. El interceptor ya verificó que el canal le corresponde. */
@Slf4j
@Controller
@RequiredArgsConstructor
public class ChatStompController {

    private final ChatService chatService;

    @MessageMapping("/chat/{codigo}")
    public void mensaje(@DestinationVariable String codigo, @Payload EnviarMensaje mensaje, SimpMessageHeaderAccessor headers) {
        Map<String, Object> sesion = headers.getSessionAttributes();
        // el autor sale de la sesión autenticada: aunque el navegador mande otro, no se usa
        AutorMensaje autor = sesion == null ? null : (AutorMensaje) sesion.get(ChatSecurityInterceptor.ATTR_ROL);
        if (autor == null || mensaje == null) {
            return;
        }
        try {
            chatService.enviarTexto(codigo, autor, mensaje.texto());
        } catch (ValidacionException | RecursoNoEncontradoException e) {
            log.debug("Mensaje de chat descartado: {}", e.getMessage());   // el navegador ya valida; esto es defensa extra
        }
    }
}

package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.MensajeDto;
import com.herreria.presupuestos.dto.PanelEvento;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/** Envía los mensajes a los navegadores conectados por WebSocket (broker en memoria). */
@Component
@RequiredArgsConstructor
public class ChatPublisher {

    public static final String TOPIC_CHAT = "/topic/chat/";
    public static final String TOPIC_PANEL = "/topic/panel";

    private final SimpMessagingTemplate template;

    public void chat(String codigo, MensajeDto mensaje) {
        template.convertAndSend(TOPIC_CHAT + codigo, mensaje);
    }

    public void panel(PanelEvento evento) {
        template.convertAndSend(TOPIC_PANEL, evento);
    }
}

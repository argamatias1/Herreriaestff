package com.herreria.presupuestos.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * Chat en tiempo real con STOMP sobre WebSocket.
 * <ul>
 *   <li>El navegador se conecta a /ws, se suscribe a /topic/chat/{codigo} y envía a /app/chat/{codigo}.</li>
 *   <li>Broker en memoria (alcanza para una sola instancia, como en Render gratuito).</li>
 *   <li>No se configuran orígenes permitidos: Spring acepta solo el mismo origen, lo que evita que otro
 *       sitio abra un WebSocket usando la sesión del herrero (Cross-Site WebSocket Hijacking).</li>
 *   <li>Heartbeat cada 10 s: mantiene viva la conexión a través del proxy y detecta cortes rápido.</li>
 * </ul>
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final ChatSecurityInterceptor seguridad;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[]{10_000, 10_000})
                .setTaskScheduler(brokerScheduler());
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(seguridad);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registry) {
        registry.setMessageSizeLimit(8 * 1024)           // los mensajes son texto corto; las fotos van por HTTP
                .setSendBufferSizeLimit(256 * 1024)
                .setSendTimeLimit(10_000);
    }

    @Bean
    ThreadPoolTaskScheduler brokerScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        return scheduler;
    }
}

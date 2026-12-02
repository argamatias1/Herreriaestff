package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.AutorMensaje;
import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Mensaje;
import com.herreria.presupuestos.model.TipoMensaje;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Mensaje tal como viaja al navegador (por WebSocket y por HTTP). No incluye los bytes de la foto:
 * se piden aparte con el id. "estadoPedido" es el estado ACTUAL del pedido, así la barra de progreso
 * se actualiza sola con cada mensaje.
 */
public record MensajeDto(Long id, AutorMensaje autor, TipoMensaje tipo, String texto, boolean tieneFoto,
                         BigDecimal monto, LocalDateTime fecha, EstadoPedido estadoPedido) {

    public static MensajeDto desde(Mensaje m, EstadoPedido estadoActual) {
        return new MensajeDto(m.getId(), m.getAutor(), m.getTipo(), m.getTexto(), m.isTieneFoto(), m.getMonto(),
                m.getFecha(), estadoActual);
    }
}

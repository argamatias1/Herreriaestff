package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Tarjeta de la lista de pedidos del panel. */
public record PedidoResumenDto(Long id, String productoNombre, String medidas, String clienteNombre, String zona,
                               EstadoPedido estado, BigDecimal precioEstimado, BigDecimal precioFinal,
                               LocalDateTime fechaCreacion) {

    public static PedidoResumenDto desde(Pedido p) {
        return new PedidoResumenDto(p.getId(), p.getProductoNombre(), PedidoSeguimientoDto.medidas(p),
                p.getClienteNombre(), p.getZona(), p.getEstado(), p.getPrecioEstimado(), p.getPrecioFinal(),
                p.getFechaCreacion());
    }
}

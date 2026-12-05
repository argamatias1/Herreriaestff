package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Lo que ve un comprador de cada uno de SUS pedidos en "Mis pedidos" (lo mismo que en su página de seguimiento). */
public record PedidoPublicoDto(String codigo, String productoNombre, String medidas, EstadoPedido estado,
                               BigDecimal precio, boolean esPrecioFinal, boolean presupuestoListo,
                               LocalDateTime fechaCreacion) {

    public static PedidoPublicoDto desde(Pedido p) {
        boolean final_ = p.getPrecioFinal() != null && p.presupuestoEnviado();
        return new PedidoPublicoDto(p.getCodigoSeguimiento().toString(), p.getProductoNombre(),
                PedidoSeguimientoDto.medidas(p), p.getEstado(),
                final_ ? p.getPrecioFinal() : p.getPrecioEstimado(), final_, p.presupuestoEnviado(), p.getFechaCreacion());
    }
}

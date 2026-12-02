package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Detalle completo para el herrero (incluye el desglose interno con margen). */
public record PedidoDetalleDto(Long id, String codigo, String productoNombre, String medidas, String terminacion,
                               String zona, String descripcion, String clienteNombre, String clienteTelefono,
                               String telefonoWhatsapp, EstadoPedido estado, BigDecimal precioEstimado,
                               BigDecimal precioFinal, LocalDateTime fechaCreacion, LocalDateTime fechaPresupuesto,
                               List<Long> fotoIds, ResultadoPresupuesto desglose) {

    public static PedidoDetalleDto desde(Pedido p, List<Long> fotoIds, ResultadoPresupuesto desglose) {
        String digitos = p.getClienteTelefono().replaceAll("\\D", "");
        return new PedidoDetalleDto(p.getId(), p.getCodigoSeguimiento().toString(), p.getProductoNombre(),
                PedidoSeguimientoDto.medidas(p), p.getTerminacionNombre(), p.getZona(), p.getDescripcion(),
                p.getClienteNombre(), p.getClienteTelefono(), digitos, p.getEstado(), p.getPrecioEstimado(),
                p.getPrecioFinal(), p.getFechaCreacion(), p.getFechaPresupuesto(), fotoIds, desglose);
    }
}

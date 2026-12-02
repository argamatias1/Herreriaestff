package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.Producto;

import java.math.BigDecimal;
import java.util.List;

/** Respuesta pública del estimado en vivo. Adrede NO incluye margen ni subtotal. */
public record EstimadoDto(BigDecimal total, List<LineaDesglose> lineas, boolean aplicoMedidaMinima,
                          BigDecimal medidaMinima, String unidadMedida) {

    public static EstimadoDto desde(Producto producto, ResultadoPresupuesto r) {
        return new EstimadoDto(r.total(), r.lineas(), r.aplicoMedidaMinima(),
                producto.getMedidaMinima(), producto.getUnidadMedida().getEtiqueta());
    }
}

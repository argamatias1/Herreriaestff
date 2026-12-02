package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.UnidadMedida;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado completo del cálculo. Es INTERNO (incluye margen y subtotal): al cliente se le muestra
 * solo {@link EstimadoDto}. Se guarda como snapshot en el pedido.
 */
public record ResultadoPresupuesto(
        UnidadMedida unidad,
        BigDecimal medidaReal,
        BigDecimal medidaCobrada,
        boolean aplicoMedidaMinima,
        BigDecimal precioBase,       // modo SIMPLE
        BigDecimal materiales,       // modo MATERIALES
        BigDecimal manoObra,         // modo MATERIALES
        BigDecimal terminacion,
        BigDecimal cargoFijo,
        BigDecimal subtotal,
        BigDecimal margenPct,
        BigDecimal margen,
        BigDecimal totalSinRedondeo,
        BigDecimal total,
        List<DetalleMaterial> detalleMateriales,
        List<LineaDesglose> lineas) {
}

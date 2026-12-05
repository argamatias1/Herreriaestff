package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.EstadoPedido;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Números del negocio para la pantalla "Resumen" del vendedor. */
public record ResumenDto(long totalPedidos, Map<EstadoPedido, Long> porEstado,
                         BigDecimal ingresosConfirmados, BigDecimal ingresosConfirmadosMes, BigDecimal enNegociacion,
                         Integer tasaAceptacion, long sinLeer, long materialesDesactualizados, long productosActivos,
                         List<TopProducto> masPedidos, List<PedidoResumenDto> ultimos) {

    public record TopProducto(String nombre, long cantidad) {
    }
}

package com.herreria.presupuestos.dto;

import java.math.BigDecimal;

/** Copia de los datos de un material usados en un cálculo (para el snapshot del pedido). */
public record DetalleMaterial(String nombre, BigDecimal cantidadPorUnidad, BigDecimal precioCompra,
                              BigDecimal contenidoUnidadCompra) {
}

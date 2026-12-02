package com.herreria.presupuestos.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Parámetros del estimado en vivo (query string de GET /api/estimado). */
public record EstimadoRequest(
        @NotNull(message = "Elegí un tipo de trabajo") Long productoId,
        Long terminacionId,
        BigDecimal ancho,
        BigDecimal alto,
        @Min(value = 1, message = "La cantidad debe ser al menos 1")
        @Max(value = 999, message = "La cantidad no puede superar 999") Integer cantidad) {
}

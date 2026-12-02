package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.TipoEntidadPrecio;

import java.math.BigDecimal;

/** Un precio que cambiaría (o cambió) con un aumento masivo. */
public record CambioPrecio(TipoEntidadPrecio tipo, Long entidadId, String nombre, BigDecimal anterior, BigDecimal nuevo) {
}

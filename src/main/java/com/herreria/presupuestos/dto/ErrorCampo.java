package com.herreria.presupuestos.dto;

/** Un error de validación asociado a un campo del formulario (o general si campo es null). */
public record ErrorCampo(String campo, String mensaje) {
}

package com.herreria.presupuestos.dto;

/** Datos del negocio para el encabezado de todas las páginas. Se consulta SIN traer el logo (bytes). */
public record HerreriaPublicaDto(String nombre, String zonaTrabajo, String telefonoWhatsapp, boolean tieneLogo) {
}

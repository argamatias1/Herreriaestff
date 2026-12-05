package com.herreria.presupuestos.dto;

/** Datos del negocio para el encabezado, el pie y las pantallas informativas. Se consulta SIN traer el logo (bytes). */
public record HerreriaPublicaDto(String nombre, String zonaTrabajo, String telefonoWhatsapp, boolean tieneLogo,
                                 Integer diasValidezPresupuesto, String condicionesPago) {
}

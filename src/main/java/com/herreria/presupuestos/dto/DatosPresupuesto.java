package com.herreria.presupuestos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Todo lo que lleva el PDF del presupuesto. Es solo datos: el generador no toca la base de datos. */
public record DatosPresupuesto(
        String numero, LocalDate fecha, LocalDate vence, int diasValidez,
        String herreriaNombre, String herreriaTelefono, String herreriaZona, byte[] logo, String condicionesPago,
        String clienteNombre, String clienteTelefono, String clienteZona,
        String trabajo, String medidas, String terminacion, String descripcion,
        List<LineaDesglose> lineas, BigDecimal total) {
}

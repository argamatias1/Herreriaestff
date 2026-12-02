package com.herreria.presupuestos.dto;

import java.math.BigDecimal;

/** Renglón del desglose que ve el cliente (el margen ya viene repartido adentro, no se muestra aparte). */
public record LineaDesglose(String concepto, BigDecimal monto) {
}

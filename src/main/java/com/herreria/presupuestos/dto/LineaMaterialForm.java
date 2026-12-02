package com.herreria.presupuestos.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Una fila de la lista de materiales de un producto: qué material y cuánto lleva por unidad de medida. */
@Getter
@Setter
public class LineaMaterialForm {
    private Long materialId;
    private BigDecimal cantidad;

    public boolean estaVacia() {
        return materialId == null && cantidad == null;
    }
}

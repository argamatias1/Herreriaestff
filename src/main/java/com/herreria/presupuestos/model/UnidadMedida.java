package com.herreria.presupuestos.model;

import lombok.Getter;

@Getter
public enum UnidadMedida {
    M2("m²", "por m²"),
    METRO_LINEAL("metro lineal", "por metro"),
    ESCALON("escalón", "por escalón"),
    UNIDAD("unidad", "por unidad");

    private final String etiqueta;
    private final String precioPor;

    UnidadMedida(String etiqueta, String precioPor) {
        this.etiqueta = etiqueta;
        this.precioPor = precioPor;
    }
}

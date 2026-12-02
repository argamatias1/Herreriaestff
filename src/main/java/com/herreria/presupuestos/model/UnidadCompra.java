package com.herreria.presupuestos.model;

import lombok.Getter;

/** Cómo se compra un material. La "unidad de uso" es en lo que se expresan las cantidades de los productos. */
@Getter
public enum UnidadCompra {
    BARRA("barra", "m"),
    KG("kg", "kg"),
    METRO("metro", "m"),
    UNIDAD("unidad", "u"),
    PLANCHA("plancha", "m²");

    private final String etiqueta;
    private final String unidadDeUso;

    UnidadCompra(String etiqueta, String unidadDeUso) {
        this.etiqueta = etiqueta;
        this.unidadDeUso = unidadDeUso;
    }
}

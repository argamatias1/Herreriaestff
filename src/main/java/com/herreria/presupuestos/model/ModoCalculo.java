package com.herreria.presupuestos.model;

/** Cómo se calcula el precio de un producto. */
public enum ModoCalculo {
    /** Precio fijo por unidad de medida (por m², por metro, por escalón o por unidad). */
    SIMPLE,
    /** Suma de materiales (con su precio actual) + mano de obra por unidad de medida. */
    MATERIALES
}

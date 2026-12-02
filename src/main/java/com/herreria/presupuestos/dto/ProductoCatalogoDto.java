package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.Producto;

/** Lo mínimo que necesita la grilla de tipos de trabajo del cliente. */
public record ProductoCatalogoDto(Long id, String nombre, String categoria, String descripcion, String unidad) {

    public static ProductoCatalogoDto desde(Producto p) {
        return new ProductoCatalogoDto(p.getId(), p.getNombre(), p.getCategoria(),
                p.getDescripcion(), p.getUnidadMedida().getPrecioPor());
    }
}

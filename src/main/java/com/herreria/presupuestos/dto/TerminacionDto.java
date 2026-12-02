package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.Terminacion;

public record TerminacionDto(Long id, String nombre) {
    public static TerminacionDto desde(Terminacion t) {
        return new TerminacionDto(t.getId(), t.getNombre());
    }
}

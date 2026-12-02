package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.Producto;
import com.herreria.presupuestos.model.Terminacion;
import com.herreria.presupuestos.model.UnidadMedida;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Lo que necesita la pantalla del cliente de cada producto. No incluye precios: el cliente
 * solo ve el resultado del cálculo.
 */
public record ProductoCatalogoDto(Long id, String nombre, String categoria, String descripcion, String unidad,
                                  UnidadMedida unidadMedida, BigDecimal medidaMinima,
                                  List<TerminacionDto> terminaciones, List<Long> fotoIds) {

    public static ProductoCatalogoDto desde(Producto p, List<Long> fotoIds) {
        List<TerminacionDto> terminaciones = p.getTerminaciones().stream()
                .filter(Terminacion::isActiva)
                .filter(t -> t.aplicaA(p.getUnidadMedida()))
                .sorted(Comparator.comparing(Terminacion::getNombre))
                .map(TerminacionDto::desde)
                .toList();
        return new ProductoCatalogoDto(p.getId(), p.getNombre(), p.getCategoria(), p.getDescripcion(),
                p.getUnidadMedida().getPrecioPor(), p.getUnidadMedida(), p.getMedidaMinima(), terminaciones, fotoIds);
    }
}

package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.model.Producto;
import com.herreria.presupuestos.model.Terminacion;

/** Resultado de un cálculo junto con las entidades que se usaron. */
public record EstimadoCalculado(Producto producto, Terminacion terminacion, ResultadoPresupuesto resultado) {
}

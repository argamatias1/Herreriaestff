package com.herreria.presupuestos.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Aumento masivo de precios. */
@Getter
@Setter
public class AumentoForm {

    @NotNull(message = "Ingresá el porcentaje de aumento")
    @DecimalMin(value = "0.1", message = "El aumento debe ser de al menos 0,1 %")
    @DecimalMax(value = "100", message = "El aumento no puede superar 100 %")
    private BigDecimal porcentaje;

    /** Materiales elegidos (vacío = ninguno). */
    private List<Long> materialIds = new ArrayList<>();

    private boolean incluirTerminaciones;
    private boolean incluirProductos;
}

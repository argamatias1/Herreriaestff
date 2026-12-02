package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "terminacion")
@Getter
@Setter
public class Terminacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Ingresá el nombre de la terminación")
    @Size(max = 80)
    private String nombre;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_precio")
    private TipoPrecioTerminacion tipoPrecio = TipoPrecioTerminacion.POR_M2;

    @NotNull
    @DecimalMin(value = "0", message = "El valor no puede ser negativo")
    private BigDecimal valor;

    private boolean activa = true;

    /** Una terminación "por m²" solo se puede cotizar en trabajos medidos en m²; el porcentaje sirve para todos. */
    public boolean aplicaA(UnidadMedida unidad) {
        return tipoPrecio == TipoPrecioTerminacion.PORCENTAJE || unidad == UnidadMedida.M2;
    }
}

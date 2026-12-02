package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Margen de ganancia y redondeo del precio final. Una sola fila (id = 1). */
@Entity
@Table(name = "configuracion_general")
@Getter
@Setter
public class ConfiguracionGeneral {

    public static final long ID_UNICO = 1L;

    @Id
    private Long id = ID_UNICO;

    @NotNull
    @DecimalMin(value = "0", message = "El margen no puede ser negativo")
    @Column(name = "margen_ganancia_pct")
    private BigDecimal margenGananciaPct = BigDecimal.ZERO;

    /** Múltiplo al que se redondea el total (100 = a la centena más cercana). 0 o 1 = sin redondeo. */
    @Min(0)
    private int redondeo = 100;
}

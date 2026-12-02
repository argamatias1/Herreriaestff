package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "material")
@Getter
@Setter
public class Material {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Ingresá el nombre del material")
    @Size(max = 120)
    private String nombre;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_compra")
    private UnidadCompra unidadCompra;

    /** Cuántas unidades de uso trae una unidad de compra (barra de 6 m = 6). */
    @NotNull
    @DecimalMin(value = "0.001", message = "El contenido debe ser mayor a 0")
    @Column(name = "contenido_unidad_compra")
    private BigDecimal contenidoUnidadCompra = BigDecimal.ONE;

    @NotNull
    @DecimalMin(value = "0", message = "El precio no puede ser negativo")
    private BigDecimal precio;

    @Column(name = "fecha_actualizacion")
    private LocalDateTime fechaActualizacion = LocalDateTime.now();

    /** Precio de una unidad de uso (por metro, por kg, por m²...). */
    public BigDecimal getPrecioPorUnidadDeUso() {
        return precio.divide(contenidoUnidadCompra, 4, java.math.RoundingMode.HALF_UP);
    }
}

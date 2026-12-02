package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Un tipo de trabajo que el cliente puede pedir. Lo carga y edita el herrero. */
@Entity
@Table(name = "producto")
@Getter
@Setter
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Ingresá el nombre del producto")
    @Size(max = 120)
    private String nombre;

    @Size(max = 80)
    private String categoria;

    @Size(max = 1000)
    private String descripcion;

    private boolean activo = true;

    private int orden;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "modo_calculo")
    private ModoCalculo modoCalculo = ModoCalculo.SIMPLE;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_medida")
    private UnidadMedida unidadMedida = UnidadMedida.M2;

    /** Modo SIMPLE: precio por unidad de medida. */
    @DecimalMin(value = "0", message = "El precio no puede ser negativo")
    @Column(name = "precio_unitario")
    private BigDecimal precioUnitario;

    /** Modo MATERIALES: mano de obra por unidad de medida. */
    @DecimalMin(value = "0", message = "La mano de obra no puede ser negativa")
    @Column(name = "mano_obra_unitaria")
    private BigDecimal manoObraUnitaria;

    @NotNull
    @DecimalMin(value = "0", message = "La medida mínima no puede ser negativa")
    @Column(name = "medida_minima")
    private BigDecimal medidaMinima = BigDecimal.ZERO;

    @NotNull
    @DecimalMin(value = "0", message = "El cargo fijo no puede ser negativo")
    @Column(name = "cargo_fijo")
    private BigDecimal cargoFijo = BigDecimal.ZERO;

    @OneToMany(mappedBy = "producto", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductoMaterial> materiales = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "producto_terminacion",
            joinColumns = @JoinColumn(name = "producto_id"),
            inverseJoinColumns = @JoinColumn(name = "terminacion_id"))
    private Set<Terminacion> terminaciones = new LinkedHashSet<>();
}

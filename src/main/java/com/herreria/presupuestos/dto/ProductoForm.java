package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.ModoCalculo;
import com.herreria.presupuestos.model.UnidadMedida;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Formulario de producto. Las reglas que dependen del modo de cálculo se validan en el servicio. */
@Getter
@Setter
public class ProductoForm {

    @NotBlank(message = "Ingresá el nombre del producto")
    @Size(max = 120, message = "El nombre es demasiado largo (máximo 120 caracteres)")
    private String nombre;

    @Size(max = 80, message = "La categoría es demasiado larga (máximo 80 caracteres)")
    private String categoria;

    @Size(max = 1000, message = "La descripción es demasiado larga (máximo 1000 caracteres)")
    private String descripcion;

    private boolean activo = true;

    @NotNull(message = "Elegí cómo se calcula el precio")
    private ModoCalculo modoCalculo = ModoCalculo.SIMPLE;

    @NotNull(message = "Elegí la unidad de medida")
    private UnidadMedida unidadMedida = UnidadMedida.M2;

    @DecimalMin(value = "0", message = "El precio no puede ser negativo")
    @DecimalMax(value = "1000000000", message = "El precio es demasiado grande")
    private BigDecimal precioUnitario;

    @DecimalMin(value = "0", message = "La mano de obra no puede ser negativa")
    @DecimalMax(value = "1000000000", message = "La mano de obra es demasiado grande")
    private BigDecimal manoObraUnitaria;

    @NotNull(message = "Ingresá la medida mínima (puede ser 0)")
    @DecimalMin(value = "0", message = "La medida mínima no puede ser negativa")
    @DecimalMax(value = "1000", message = "La medida mínima es demasiado grande")
    private BigDecimal medidaMinima = BigDecimal.ZERO;

    @NotNull(message = "Ingresá el cargo fijo (puede ser 0)")
    @DecimalMin(value = "0", message = "El cargo fijo no puede ser negativo")
    @DecimalMax(value = "1000000000", message = "El cargo fijo es demasiado grande")
    private BigDecimal cargoFijo = BigDecimal.ZERO;

    private List<Long> terminacionIds = new ArrayList<>();

    @Valid
    private List<LineaMaterialForm> materiales = new ArrayList<>();
}

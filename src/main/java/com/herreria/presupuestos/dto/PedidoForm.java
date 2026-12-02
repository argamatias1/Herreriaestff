package com.herreria.presupuestos.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Datos del formulario "Pedí tu presupuesto". */
@Getter
@Setter
public class PedidoForm {

    @NotNull(message = "Elegí el tipo de trabajo")
    private Long productoId;

    private Long terminacionId;

    private BigDecimal ancho;
    private BigDecimal alto;

    @NotNull(message = "Ingresá la cantidad")
    @Min(value = 1, message = "La cantidad debe ser al menos 1")
    @Max(value = 999, message = "La cantidad no puede superar 999")
    private Integer cantidad = 1;

    @Size(max = 200, message = "La zona es demasiado larga (máximo 200 caracteres)")
    private String zona;

    @NotBlank(message = "Ingresá tu nombre")
    @Size(min = 2, max = 120, message = "El nombre debe tener entre 2 y 120 caracteres")
    private String clienteNombre;

    @NotBlank(message = "Ingresá tu teléfono para poder contactarte")
    @Pattern(regexp = "^[+0-9()\\s-]{8,20}$", message = "Ingresá un teléfono válido (solo números, de 8 a 20 dígitos)")
    private String clienteTelefono;

    @Size(max = 2000, message = "La descripción es demasiado larga (máximo 2000 caracteres)")
    private String descripcion;

    private List<MultipartFile> fotos = new ArrayList<>();

    /**
     * Honeypot (trampa para bots): este campo está escondido para las personas, así que solo lo completa un
     * programa que rellena todos los campos del formulario. Si llega con algo, el pedido se descarta.
     */
    private String sitioWeb;
}

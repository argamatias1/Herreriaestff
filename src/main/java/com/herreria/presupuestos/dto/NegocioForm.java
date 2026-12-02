package com.herreria.presupuestos.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;

/** Datos del negocio + configuración general (margen y redondeo), en una sola pantalla. */
@Getter
@Setter
public class NegocioForm {

    @NotBlank(message = "Ingresá el nombre de la herrería")
    @Size(max = 120, message = "El nombre es demasiado largo (máximo 120 caracteres)")
    private String nombre;

    @Pattern(regexp = "^$|^[+0-9()\\s-]{8,20}$", message = "Ingresá un teléfono válido, con código de país (ej. 54 9 11 5555-0000)")
    private String telefonoWhatsapp;

    @Size(max = 200, message = "La zona es demasiado larga (máximo 200 caracteres)")
    private String zonaTrabajo;

    @NotNull(message = "Ingresá los días de validez")
    @Min(value = 1, message = "La validez debe ser de al menos 1 día")
    @Max(value = 365, message = "La validez no puede superar 365 días")
    private Integer diasValidezPresupuesto = 15;

    @Size(max = 1000, message = "Las condiciones son demasiado largas (máximo 1000 caracteres)")
    private String condicionesPago;

    private MultipartFile logo;
    private boolean quitarLogo;
    private boolean tieneLogo;      // solo para mostrar el estado actual

    @NotNull(message = "Ingresá el margen de ganancia (puede ser 0)")
    @DecimalMin(value = "0", message = "El margen no puede ser negativo")
    @DecimalMax(value = "500", message = "El margen no puede superar 500 %")
    private BigDecimal margenGananciaPct = BigDecimal.ZERO;

    @NotNull(message = "Ingresá el redondeo (0 = sin redondeo)")
    @Min(value = 0, message = "El redondeo no puede ser negativo")
    @Max(value = 100000, message = "El redondeo es demasiado grande")
    private Integer redondeo = 100;
}

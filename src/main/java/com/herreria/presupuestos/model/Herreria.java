package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/** Datos del negocio. Hay una sola fila (id = 1) que completa el herrero. */
@Entity
@Table(name = "herreria")
@Getter
@Setter
public class Herreria {

    public static final long ID_UNICO = 1L;

    @Id
    private Long id = ID_UNICO;

    @NotBlank(message = "Ingresá el nombre de la herrería")
    @Size(max = 120)
    private String nombre;

    @Column(name = "logo")
    private byte[] logo;

    @Column(name = "logo_content_type")
    private String logoContentType;

    @Column(name = "telefono_whatsapp")
    @Pattern(regexp = "^\\d{8,15}$", message = "Ingresá el teléfono solo con números, con código de país (ej. 5491155550000)")
    private String telefonoWhatsapp;

    @Size(max = 200)
    @Column(name = "zona_trabajo")
    private String zonaTrabajo;

    @Min(value = 1, message = "La validez debe ser de al menos 1 día")
    @Column(name = "dias_validez_presupuesto")
    private int diasValidezPresupuesto = 15;

    @Size(max = 1000)
    @Column(name = "condiciones_pago")
    private String condicionesPago;
}

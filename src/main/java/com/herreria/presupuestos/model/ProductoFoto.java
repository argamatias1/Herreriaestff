package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Foto de ejemplo de un trabajo ya hecho. */
@Entity
@Table(name = "producto_foto")
@Getter
@Setter
public class ProductoFoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(nullable = false)
    private byte[] datos;

    private int orden;
}

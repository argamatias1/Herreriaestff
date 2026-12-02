package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Foto que sube el cliente con su pedido (máx. 3 de 2 MB; se valida en la Fase 2). */
@Entity
@Table(name = "foto_pedido")
@Getter
@Setter
public class FotoPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Column(name = "nombre_archivo")
    private String nombreArchivo;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(nullable = false)
    private byte[] datos;
}

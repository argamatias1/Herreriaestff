package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Mensaje del chat de un pedido (Fase 4). */
@Entity
@Table(name = "mensaje")
@Getter
@Setter
public class Mensaje {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AutorMensaje autor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMensaje tipo = TipoMensaje.TEXTO;

    private String texto;

    private byte[] foto;

    @Column(name = "tiene_foto", nullable = false)
    private boolean tieneFoto;

    /** Solo en mensajes de tipo PRESUPUESTO: el total que se presupuestó. */
    private BigDecimal monto;

    @Column(name = "foto_content_type")
    private String fotoContentType;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    @Column(nullable = false)
    private boolean leido;
}

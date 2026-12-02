package com.herreria.presupuestos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pedido de presupuesto de un cliente. Guarda una copia de los datos y precios usados
 * (nombre del producto, desglose) para que un aumento posterior no altere presupuestos viejos.
 */
@Entity
@Table(name = "pedido")
@Getter
@Setter
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código difícil de adivinar: es la "llave" con la que el cliente entra a su seguimiento y chat. */
    @Column(name = "codigo_seguimiento", nullable = false, unique = true, updatable = false)
    private UUID codigoSeguimiento = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(name = "producto_nombre", nullable = false)
    private String productoNombre;

    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_medida", nullable = false)
    private UnidadMedida unidadMedida;

    private BigDecimal ancho;
    private BigDecimal alto;

    @Column(nullable = false)
    private BigDecimal cantidad = BigDecimal.ONE;

    @Column(name = "terminacion_nombre")
    private String terminacionNombre;

    private String zona;

    @Column(name = "cliente_nombre", nullable = false)
    private String clienteNombre;

    @Column(name = "cliente_telefono", nullable = false)
    private String clienteTelefono;

    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPedido estado = EstadoPedido.NUEVO;

    @Column(name = "precio_estimado")
    private BigDecimal precioEstimado;

    @Column(name = "precio_final")
    private BigDecimal precioFinal;

    @Column(name = "snapshot_desglose")
    private String snapshotDesglose;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion = LocalDateTime.now();

    @Column(name = "fecha_presupuesto")
    private LocalDateTime fechaPresupuesto;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FotoPedido> fotos = new ArrayList<>();

    @PreUpdate
    void alActualizar() {
        this.fechaActualizacion = LocalDateTime.now();
    }

    /**
     * El cliente puede descargar el presupuesto recién cuando el herrero lo envió (hay precio final y fecha
     * de envío) y el pedido sigue vigente. Un precio cargado pero no enviado no se le muestra.
     */
    public boolean presupuestoEnviado() {
        return precioFinal != null && fechaPresupuesto != null
                && (estado == EstadoPedido.PRESUPUESTADO || estado == EstadoPedido.ACEPTADO || estado == EstadoPedido.TERMINADO);
    }
}

package com.herreria.presupuestos.model;

import lombok.Getter;

/**
 * Estados de un pedido. El "paso" es la posición en la barra de progreso del cliente
 * (Pedido → Visita → Presupuesto → Trabajo → Listo); 0 = fuera del circuito (rechazado).
 */
@Getter
public enum EstadoPedido {
    NUEVO("Nuevo", "nuevo", 1),
    POR_VISITAR("Por visitar", "por-visitar", 2),
    PRESUPUESTADO("Presupuestado", "presupuestado", 3),
    ACEPTADO("Aceptado", "aceptado", 4),
    TERMINADO("Terminado", "terminado", 5),
    RECHAZADO("Rechazado", "rechazado", 0);

    private final String etiqueta;
    private final String cssClass;
    private final int paso;

    EstadoPedido(String etiqueta, String cssClass, int paso) {
        this.etiqueta = etiqueta;
        this.cssClass = cssClass;
        this.paso = paso;
    }
}

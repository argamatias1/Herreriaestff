package com.herreria.presupuestos.model;

import lombok.Getter;

/** Estados de un pedido. La clave CSS corresponde a las clases .estado-* del CSS. */
@Getter
public enum EstadoPedido {
    NUEVO("Nuevo", "nuevo"),
    POR_VISITAR("Por visitar", "por-visitar"),
    PRESUPUESTADO("Presupuestado", "presupuestado"),
    ACEPTADO("Aceptado", "aceptado"),
    TERMINADO("Terminado", "terminado"),
    RECHAZADO("Rechazado", "rechazado");

    private final String etiqueta;
    private final String cssClass;

    EstadoPedido(String etiqueta, String cssClass) {
        this.etiqueta = etiqueta;
        this.cssClass = cssClass;
    }
}

package com.herreria.presupuestos.model;

public enum TipoMensaje {
    TEXTO,
    /** Tarjeta especial con el presupuesto final (total + Aceptar / Consultar). */
    PRESUPUESTO,
    /** Aviso automático: cambio de estado, presupuesto aceptado... */
    SISTEMA
}

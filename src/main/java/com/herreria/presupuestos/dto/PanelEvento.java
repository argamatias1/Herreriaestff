package com.herreria.presupuestos.dto;

/** Aviso en tiempo real para el panel del herrero: cambió la cantidad de mensajes sin leer. */
public record PanelEvento(Long pedidoId, long noLeidosPedido, long noLeidosTotal) {
}

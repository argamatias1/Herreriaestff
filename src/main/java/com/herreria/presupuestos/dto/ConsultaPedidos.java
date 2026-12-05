package com.herreria.presupuestos.dto;

import java.util.List;

/** Códigos de seguimiento que el dispositivo del comprador tiene guardados. */
public record ConsultaPedidos(List<String> codigos) {
}

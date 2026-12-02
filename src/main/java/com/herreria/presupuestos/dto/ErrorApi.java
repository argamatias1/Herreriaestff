package com.herreria.presupuestos.dto;

import java.util.List;

public record ErrorApi(String mensaje, List<ErrorCampo> errores) {
}

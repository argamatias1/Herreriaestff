package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.ErrorCampo;
import lombok.Getter;

import java.util.List;

/** Datos de entrada inválidos (medidas, terminación, fotos...). Los mensajes están pensados para el cliente. */
@Getter
public class ValidacionException extends RuntimeException {

    private final List<ErrorCampo> errores;

    public ValidacionException(List<ErrorCampo> errores) {
        super(errores.isEmpty() ? "Datos inválidos" : errores.get(0).mensaje());
        this.errores = List.copyOf(errores);
    }

    public ValidacionException(String campo, String mensaje) {
        this(List.of(new ErrorCampo(campo, mensaje)));
    }
}

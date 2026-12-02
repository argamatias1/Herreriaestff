package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.service.ValidacionException;
import org.springframework.beans.NotReadablePropertyException;
import org.springframework.validation.BindingResult;

/** Pasa los errores de negocio (ValidacionException) al BindingResult para mostrarlos junto al campo. */
public final class ErroresForm {

    private ErroresForm() {
    }

    public static void aplicar(BindingResult result, ValidacionException e) {
        for (ErrorCampo error : e.getErrores()) {
            if (error.campo() == null || error.campo().isBlank()) {
                result.reject("invalido", error.mensaje());
                continue;
            }
            try {
                result.rejectValue(error.campo(), "invalido", error.mensaje());
            } catch (NotReadablePropertyException ex) {
                result.reject("invalido", error.mensaje());     // el campo no existe en el formulario
            }
        }
    }
}

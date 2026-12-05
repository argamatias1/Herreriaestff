package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.ErrorApi;
import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.service.ValidacionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/** Errores de las APIs JSON, en español. */
@RestControllerAdvice(assignableTypes = {EstimadoRestController.class, ChatClienteRestController.class, MisPedidosApiController.class,
        com.herreria.presupuestos.controller.panel.ProductoPreviewController.class,
        com.herreria.presupuestos.controller.panel.ChatPanelRestController.class})
public class ApiExceptionHandler {

    @ExceptionHandler(ValidacionException.class)
    public ResponseEntity<ErrorApi> validacion(ValidacionException e) {
        return ResponseEntity.badRequest().body(new ErrorApi(e.getMessage(), e.getErrores()));
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErrorApi> binding(BindException e) {
        List<ErrorCampo> errores = e.getFieldErrors().stream()
                .map(f -> new ErrorCampo(f.getField(), f.isBindingFailure() ? "Ingresá un número válido" : f.getDefaultMessage()))
                .toList();
        String mensaje = errores.isEmpty() ? "Revisá los datos ingresados" : errores.get(0).mensaje();
        return ResponseEntity.badRequest().body(new ErrorApi(mensaje, errores));
    }

    @ExceptionHandler(com.herreria.presupuestos.service.RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorApi> noEncontrado(com.herreria.presupuestos.service.RecursoNoEncontradoException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorApi("No encontrado", List.of()));
    }

    /** Producto mal configurado por el herrero (por ejemplo, sin precio): no es culpa del cliente. */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorApi> configuracion(IllegalStateException e) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new ErrorApi("Este trabajo todavía no se puede cotizar online. Consultanos por WhatsApp.", List.of()));
    }
}

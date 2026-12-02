package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.ErrorApi;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@ControllerAdvice
public class ErroresWebAdvice {

    /**
     * Si las fotos superan el límite del servidor: el chat (que usa fetch) recibe un JSON 413 y el
     * formulario de pedido vuelve a mostrarse con un aviso claro.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Object archivoDemasiadoGrande(HttpServletRequest request, RedirectAttributes redirect) {
        String mensaje = "Las fotos son demasiado pesadas. Cada una puede pesar hasta 2 MB.";
        if (request.getRequestURI().contains("/chat/")) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(new ErrorApi(mensaje, List.of()));
        }
        redirect.addFlashAttribute("avisoError", mensaje);
        return "redirect:/pedir";
    }
}

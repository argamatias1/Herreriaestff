package com.herreria.presupuestos.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class ErroresWebAdvice {

    /** Si las fotos superan el límite del servidor, se vuelve al formulario con un aviso claro. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String archivoDemasiadoGrande(RedirectAttributes redirect) {
        redirect.addFlashAttribute("avisoError", "Las fotos son demasiado pesadas. Cada una puede pesar hasta 2 MB.");
        return "redirect:/pedir";
    }
}

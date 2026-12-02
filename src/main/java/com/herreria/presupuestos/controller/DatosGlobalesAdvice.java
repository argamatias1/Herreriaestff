package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.HerreriaPublicaDto;
import com.herreria.presupuestos.service.HerreriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Agrega los datos del negocio a todas las vistas (para el encabezado y el pie). */
@ControllerAdvice
@RequiredArgsConstructor
public class DatosGlobalesAdvice {

    private final HerreriaService herreriaService;

    @ModelAttribute("herreria")
    public HerreriaPublicaDto herreria() {
        return herreriaService.publica().orElse(null);
    }
}

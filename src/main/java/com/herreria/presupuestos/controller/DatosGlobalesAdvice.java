package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.HerreriaPublicaDto;
import com.herreria.presupuestos.service.HerreriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Agrega los datos del negocio a todas las vistas (para el encabezado y el pie). */
@ControllerAdvice
@RequiredArgsConstructor
public class DatosGlobalesAdvice {

    private final HerreriaService herreriaService;

    /** True si quien navega ya inició sesión como herrero: el menú le ofrece pasar al modo vendedor directo. */
    @ModelAttribute("esHerrero")
    public boolean esHerrero() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.isAuthenticated()
                && a.getAuthorities().stream().anyMatch(g -> "ROLE_HERRERO".equals(g.getAuthority()));
    }

    @ModelAttribute("herreria")
    public HerreriaPublicaDto herreria() {
        return herreriaService.publica().orElse(null);
    }
}

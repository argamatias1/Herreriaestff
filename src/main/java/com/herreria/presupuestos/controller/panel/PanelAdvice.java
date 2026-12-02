package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.service.SetupService;
import lombok.RequiredArgsConstructor;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Datos comunes de las pantallas del panel: menú y, si falta configuración inicial, la barra de pasos. */
@ControllerAdvice(basePackages = "com.herreria.presupuestos.controller.panel")
@RequiredArgsConstructor
public class PanelAdvice {

    private final SetupService setupService;

    @ModelAttribute
    public void comunes(Model model) {
        model.addAttribute("esPanel", true);
        var pasos = setupService.pasos();
        if (pasos.stream().anyMatch(p -> !p.completo())) {
            model.addAttribute("pasosSetup", pasos);
            model.addAttribute("pasoActual", pasos.stream().filter(p -> !p.completo()).findFirst().orElse(null));
        }
    }
}

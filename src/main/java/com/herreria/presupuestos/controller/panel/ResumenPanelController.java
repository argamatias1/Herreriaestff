package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.service.ResumenPanelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/panel/resumen")
@RequiredArgsConstructor
public class ResumenPanelController {

    private final ResumenPanelService resumen;

    @ModelAttribute("seccion")
    String seccion() {
        return "resumen";
    }

    @GetMapping
    public String resumen(Model model) {
        model.addAttribute("r", resumen.resumen());
        model.addAttribute("estados", EstadoPedido.values());
        return "panel/resumen";
    }
}

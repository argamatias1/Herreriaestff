package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.service.CatalogoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class InicioController {

    private final CatalogoService catalogoService;

    @GetMapping("/")
    public String inicio(Model model) {
        model.addAttribute("productos", catalogoService.productosActivos());
        return "inicio";
    }
}

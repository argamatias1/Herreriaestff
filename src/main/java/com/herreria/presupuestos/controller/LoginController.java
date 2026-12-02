package com.herreria.presupuestos.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    @GetMapping("/panel/login")
    public String login(Authentication autenticado, @RequestParam(name = "bloqueado", required = false) String bloqueado,
                        Model model) {
        if (autenticado != null && autenticado.isAuthenticated()) {
            return "redirect:/panel";
        }
        model.addAttribute("minutosBloqueo", minutos(bloqueado));
        return "login";
    }

    /** El parámetro viene de la URL: se acepta solo si es un número razonable (nunca se muestra texto ajeno). */
    private Integer minutos(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            int m = Integer.parseInt(texto.trim());
            return m >= 1 && m <= 1440 ? m : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

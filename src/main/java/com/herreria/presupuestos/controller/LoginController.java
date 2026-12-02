package com.herreria.presupuestos.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    @GetMapping("/panel/login")
    public String login(Authentication autenticado) {
        if (autenticado != null && autenticado.isAuthenticated()) {
            return "redirect:/panel";
        }
        return "login";
    }
}

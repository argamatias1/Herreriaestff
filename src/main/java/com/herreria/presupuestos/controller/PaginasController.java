package com.herreria.presupuestos.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Pantallas informativas del comprador. Los datos del negocio (zona, WhatsApp, validez...) llegan por DatosGlobalesAdvice. */
@Controller
public class PaginasController {

    @GetMapping("/mis-pedidos")
    public String misPedidos() {
        return "mis-pedidos";
    }

    @GetMapping("/como-funciona")
    public String comoFunciona() {
        return "como-funciona";
    }

    @GetMapping("/preguntas")
    public String preguntas() {
        return "preguntas";
    }

    @GetMapping("/contacto")
    public String contacto() {
        return "contacto";
    }
}

package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.PedidoForm;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.service.CatalogoService;
import com.herreria.presupuestos.service.PedidoService;
import com.herreria.presupuestos.service.ValidacionException;
import com.herreria.presupuestos.config.IpCliente;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

/** Formulario público para pedir un presupuesto. */
@Slf4j
@Controller
@RequiredArgsConstructor
public class PedidoController {

    private final CatalogoService catalogoService;
    private final PedidoService pedidoService;

    @GetMapping("/pedir")
    public String formulario(@RequestParam(name = "producto", required = false) Long productoId, Model model) {
        var productos = catalogoService.productosActivos();
        if (productos.isEmpty()) {
            return "redirect:/";
        }
        PedidoForm form = new PedidoForm();
        form.setProductoId(productoId);
        model.addAttribute("pedidoForm", form);
        model.addAttribute("productos", productos);
        return "pedir";
    }

    @PostMapping("/pedir")
    public String enviar(@Valid @ModelAttribute("pedidoForm") PedidoForm form, BindingResult result, Model model,
                         HttpServletRequest request) {
        if (form.getSitioWeb() != null && !form.getSitioWeb().isBlank()) {
            // Honeypot: lo completó un bot. No se crea nada y no se guarda lo que escribió.
            // Se muestra un error genérico (y no un "éxito" falso) para que una persona con un autocompletado
            // raro pueda reintentar sin perder su pedido.
            log.warn("Pedido descartado por el honeypot (IP {})", IpCliente.de(request));
            result.reject("honeypot", "No pudimos procesar tu pedido. Revisá los datos e intentá de nuevo.");
            form.setSitioWeb(null);
            form.setFotos(new java.util.ArrayList<>());
            model.addAttribute("productos", catalogoService.productosActivos());
            return "pedir";
        }
        if (!result.hasErrors()) {
            try {
                Pedido pedido = pedidoService.crear(form);
                return "redirect:/pedido/enviado/" + pedido.getCodigoSeguimiento();   // PRG: evita reenvíos al recargar
            } catch (ValidacionException e) {
                ErroresForm.aplicar(result, e);
            }
        }
        model.addAttribute("productos", catalogoService.productosActivos());
        return "pedir";
    }
}

package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.dto.PedidoForm;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.service.CatalogoService;
import com.herreria.presupuestos.service.PedidoService;
import com.herreria.presupuestos.service.ValidacionException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/** Formulario público para pedir un presupuesto. */
@Controller
@RequiredArgsConstructor
public class PedidoController {

    /** Campos del formulario a los que se les puede asociar un error. El resto va como error general. */
    private static final Set<String> CAMPOS = Set.of("productoId", "terminacionId", "ancho", "alto", "cantidad");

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
    public String enviar(@Valid @ModelAttribute("pedidoForm") PedidoForm form, BindingResult result, Model model) {
        if (!result.hasErrors()) {
            try {
                Pedido pedido = pedidoService.crear(form);
                return "redirect:/pedido/enviado/" + pedido.getCodigoSeguimiento();   // PRG: evita reenvíos al recargar
            } catch (ValidacionException e) {
                for (ErrorCampo error : e.getErrores()) {
                    if (error.campo() != null && CAMPOS.contains(error.campo())) {
                        result.rejectValue(error.campo(), "invalido", error.mensaje());
                    } else {
                        result.reject("invalido", error.mensaje());
                    }
                }
            }
        }
        model.addAttribute("productos", catalogoService.productosActivos());
        return "pedir";
    }
}

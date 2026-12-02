package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.dto.AumentoForm;
import com.herreria.presupuestos.model.Material;
import com.herreria.presupuestos.service.HistorialPrecioService;
import com.herreria.presupuestos.service.MaterialService;
import com.herreria.presupuestos.service.PrecioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;

@Controller
@RequestMapping("/panel/precios")
@RequiredArgsConstructor
public class PreciosController {

    private final PrecioService precios;
    private final MaterialService materiales;
    private final HistorialPrecioService historial;

    @ModelAttribute("seccion")
    String seccion() {
        return "precios";
    }

    @GetMapping
    public String aumento(Model model) {
        AumentoForm form = new AumentoForm();
        form.setMaterialIds(new ArrayList<>(materiales.listar().stream().map(Material::getId).toList()));
        form.setIncluirTerminaciones(true);
        form.setIncluirProductos(true);
        model.addAttribute("aumentoForm", form);
        model.addAttribute("materiales", materiales.listar());
        return "panel/precios";
    }

    /** Paso 1: muestra qué cambiaría, sin tocar nada. */
    @PostMapping("/vista-previa")
    public String vistaPrevia(@Valid @ModelAttribute("aumentoForm") AumentoForm form, BindingResult result, Model model) {
        if (result.hasErrors()) {
            model.addAttribute("materiales", materiales.listar());
            return "panel/precios";
        }
        var cambios = precios.vistaPrevia(form);
        model.addAttribute("cambios", cambios);
        return "panel/precios-confirmar";
    }

    /** Paso 2: el herrero confirmó, se aplica. */
    @PostMapping("/aplicar")
    public String aplicar(@Valid @ModelAttribute("aumentoForm") AumentoForm form, BindingResult result,
                          Model model, RedirectAttributes ra) {
        if (result.hasErrors()) {
            model.addAttribute("materiales", materiales.listar());
            return "panel/precios";
        }
        int cantidad = precios.aplicar(form);
        ra.addFlashAttribute("ok", cantidad == 0 ? "No había precios para actualizar"
                : "Listo: se actualizaron " + cantidad + " precios");
        return "redirect:/panel/precios/historial";
    }

    @GetMapping("/historial")
    public String historial(Model model) {
        model.addAttribute("historial", historial.ultimos());
        return "panel/historial";
    }
}

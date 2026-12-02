package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.controller.ErroresForm;
import com.herreria.presupuestos.model.Material;
import com.herreria.presupuestos.model.UnidadCompra;
import com.herreria.presupuestos.service.MaterialService;
import com.herreria.presupuestos.service.ValidacionException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/panel/materiales")
@RequiredArgsConstructor
public class MaterialesController {

    private final MaterialService materiales;

    @ModelAttribute("seccion")
    String seccion() {
        return "materiales";
    }

    /** Solo estos campos se pueden enviar desde el formulario (evita que se pisen otros por error o malicia). */
    @InitBinder("material")
    void campos(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "unidadCompra", "contenidoUnidadCompra", "precio");
    }

    @GetMapping
    public String lista(Model model) {
        model.addAttribute("materiales", materiales.listar());
        return "panel/materiales";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("material", new Material());
        return formulario(model, null);
    }

    @GetMapping("/{id}")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("material", materiales.obtener(id));
        return formulario(model, id);
    }

    @PostMapping({"", "/{id}"})
    public String guardar(@PathVariable(required = false) Long id, @Valid @ModelAttribute("material") Material material,
                          BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                materiales.guardar(id, material);
                ra.addFlashAttribute("ok", "Material guardado");
                return "redirect:/panel/materiales";
            } catch (ValidacionException e) {
                ErroresForm.aplicar(result, e);
            }
        }
        return formulario(model, id);
    }

    @PostMapping("/{id}/confirmar-precio")
    public String confirmarPrecio(@PathVariable Long id, RedirectAttributes ra) {
        materiales.confirmarPrecio(id);
        ra.addFlashAttribute("ok", "Precio confirmado como vigente");
        return "redirect:/panel/materiales";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        try {
            materiales.eliminar(id);
            ra.addFlashAttribute("ok", "Material eliminado");
        } catch (ValidacionException e) {
            ra.addFlashAttribute("aviso", e.getMessage());
        }
        return "redirect:/panel/materiales";
    }

    private String formulario(Model model, Long id) {
        model.addAttribute("id", id);
        model.addAttribute("unidades", UnidadCompra.values());
        return "panel/material-form";
    }
}

package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.controller.ErroresForm;
import com.herreria.presupuestos.model.Terminacion;
import com.herreria.presupuestos.model.TipoPrecioTerminacion;
import com.herreria.presupuestos.service.TerminacionService;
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
@RequestMapping("/panel/terminaciones")
@RequiredArgsConstructor
public class TerminacionesController {

    private final TerminacionService terminaciones;

    @ModelAttribute("seccion")
    String seccion() {
        return "terminaciones";
    }

    @InitBinder("terminacion")
    void campos(WebDataBinder binder) {
        binder.setAllowedFields("nombre", "tipoPrecio", "valor", "activa", "_activa");   // _activa: marcador del checkbox
    }

    @GetMapping
    public String lista(Model model) {
        model.addAttribute("terminaciones", terminaciones.listar());
        return "panel/terminaciones";
    }

    @GetMapping("/nueva")
    public String nueva(Model model) {
        model.addAttribute("terminacion", new Terminacion());
        return formulario(model, null);
    }

    @GetMapping("/{id}")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("terminacion", terminaciones.obtener(id));
        return formulario(model, id);
    }

    @PostMapping({"", "/{id}"})
    public String guardar(@PathVariable(required = false) Long id, @Valid @ModelAttribute("terminacion") Terminacion terminacion,
                          BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                terminaciones.guardar(id, terminacion);
                ra.addFlashAttribute("ok", "Terminación guardada");
                return "redirect:/panel/terminaciones";
            } catch (ValidacionException e) {
                ErroresForm.aplicar(result, e);
            }
        }
        return formulario(model, id);
    }

    @PostMapping("/{id}/activa")
    public String cambiarActiva(@PathVariable Long id) {
        terminaciones.cambiarActiva(id);
        return "redirect:/panel/terminaciones";
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, RedirectAttributes ra) {
        terminaciones.eliminar(id);
        ra.addFlashAttribute("ok", "Terminación eliminada");
        return "redirect:/panel/terminaciones";
    }

    private String formulario(Model model, Long id) {
        model.addAttribute("id", id);
        model.addAttribute("tipos", TipoPrecioTerminacion.values());
        return "panel/terminacion-form";
    }
}

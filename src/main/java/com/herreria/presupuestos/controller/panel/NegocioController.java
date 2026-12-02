package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.dto.NegocioForm;
import com.herreria.presupuestos.service.NegocioService;
import com.herreria.presupuestos.service.ValidacionException;
import com.herreria.presupuestos.controller.ErroresForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/panel/negocio")
@RequiredArgsConstructor
public class NegocioController {

    private final NegocioService negocio;

    @ModelAttribute("seccion")
    String seccion() {
        return "negocio";
    }

    @GetMapping
    public String formulario(Model model) {
        model.addAttribute("negocioForm", negocio.formulario());
        return "panel/negocio";
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("negocioForm") NegocioForm form, BindingResult result,
                          Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                negocio.guardar(form);
                ra.addFlashAttribute("ok", "Datos guardados");
                return "redirect:/panel/negocio";
            } catch (ValidacionException e) {
                ErroresForm.aplicar(result, e);
            }
        }
        form.setTieneLogo(negocio.tieneLogo());
        return "panel/negocio";
    }
}

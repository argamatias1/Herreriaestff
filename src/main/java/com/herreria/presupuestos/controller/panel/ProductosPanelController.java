package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.controller.ErroresForm;
import com.herreria.presupuestos.dto.ProductoForm;
import com.herreria.presupuestos.model.ModoCalculo;
import com.herreria.presupuestos.model.UnidadMedida;
import com.herreria.presupuestos.service.MaterialService;
import com.herreria.presupuestos.service.ProductoPanelService;
import com.herreria.presupuestos.service.TerminacionService;
import com.herreria.presupuestos.service.ValidacionException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/panel/productos")
@RequiredArgsConstructor
public class ProductosPanelController {

    private final ProductoPanelService productos;
    private final MaterialService materiales;
    private final TerminacionService terminaciones;

    @ModelAttribute("seccion")
    String seccion() {
        return "productos";
    }

    @GetMapping
    public String lista(Model model) {
        model.addAttribute("productos", productos.listar());
        return "panel/productos";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("productoForm", new ProductoForm());
        return formulario(model, null);
    }

    @GetMapping("/{id}")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("productoForm", productos.formulario(id));
        return formulario(model, id);
    }

    @PostMapping({"", "/{id}"})
    public String guardar(@PathVariable(required = false) Long id, @Valid @ModelAttribute("productoForm") ProductoForm form,
                          BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                Long guardado = productos.guardar(id, form);
                ra.addFlashAttribute("ok", id == null
                        ? "Producto creado. Ahora podés agregarle fotos de trabajos que hayas hecho."
                        : "Producto guardado");
                return "redirect:/panel/productos/" + guardado;
            } catch (ValidacionException e) {
                ErroresForm.aplicar(result, e);
            }
        }
        return formulario(model, id);
    }

    @PostMapping("/{id}/activo")
    public String cambiarActivo(@PathVariable Long id) {
        productos.cambiarActivo(id);
        return "redirect:/panel/productos";
    }

    @PostMapping("/{id}/subir")
    public String subir(@PathVariable Long id) {
        productos.mover(id, -1);
        return "redirect:/panel/productos";
    }

    @PostMapping("/{id}/bajar")
    public String bajar(@PathVariable Long id) {
        productos.mover(id, 1);
        return "redirect:/panel/productos";
    }

    @PostMapping("/{id}/duplicar")
    public String duplicar(@PathVariable Long id, RedirectAttributes ra) {
        Long copia = productos.duplicar(id);
        ra.addFlashAttribute("ok", "Producto duplicado. La copia está inactiva hasta que la revises y la actives.");
        return "redirect:/panel/productos/" + copia;
    }

    @PostMapping("/{id}/fotos")
    public String agregarFotos(@PathVariable Long id, @RequestParam("fotos") List<MultipartFile> fotos, RedirectAttributes ra) {
        try {
            productos.agregarFotos(id, fotos);
            ra.addFlashAttribute("ok", "Fotos agregadas");
        } catch (ValidacionException e) {
            ra.addFlashAttribute("aviso", e.getErrores().stream().map(x -> x.mensaje()).reduce((a, b) -> a + " " + b).orElse(e.getMessage()));
        }
        return "redirect:/panel/productos/" + id;
    }

    @PostMapping("/{id}/fotos/{fotoId}/eliminar")
    public String eliminarFoto(@PathVariable Long id, @PathVariable Long fotoId, RedirectAttributes ra) {
        productos.eliminarFoto(id, fotoId);
        ra.addFlashAttribute("ok", "Foto eliminada");
        return "redirect:/panel/productos/" + id;
    }

    private String formulario(Model model, Long id) {
        model.addAttribute("id", id);
        model.addAttribute("fotoIds", id == null ? List.of() : productos.fotoIds(id));
        model.addAttribute("materialesDisponibles", materiales.listar());
        model.addAttribute("terminacionesDisponibles", terminaciones.listar());
        model.addAttribute("modos", ModoCalculo.values());
        model.addAttribute("unidades", UnidadMedida.values());
        model.addAttribute("maxFotos", ProductoPanelService.MAXIMO_FOTOS);
        return "panel/producto-form";
    }
}

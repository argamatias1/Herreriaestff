package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.FotoPedido;
import com.herreria.presupuestos.service.ChatService;
import com.herreria.presupuestos.service.PedidoPanelService;
import com.herreria.presupuestos.service.RecursoNoEncontradoException;
import com.herreria.presupuestos.service.SetupService;
import com.herreria.presupuestos.service.ValidacionException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

@Controller
@RequestMapping("/panel")
@RequiredArgsConstructor
public class PedidosPanelController {

    private final PedidoPanelService pedidos;
    private final SetupService setup;
    private final ChatService chat;

    @ModelAttribute("seccion")
    String seccion() {
        return "pedidos";
    }

    /** Entrada al panel: si falta configurar algo, lleva al primer paso pendiente; si no, al resumen del negocio. */
    @GetMapping({"", "/"})
    public String raiz() {
        return setup.primerPendiente().map(p -> "redirect:" + p.url()).orElse("redirect:/panel/resumen");
    }

    @GetMapping("/pedidos")
    public String lista(@RequestParam(required = false) EstadoPedido estado, Model model) {
        model.addAttribute("pedidos", pedidos.listar(estado));
        model.addAttribute("contadores", pedidos.contadores());
        model.addAttribute("noLeidosPorPedido", chat.noLeidosPorPedido());
        model.addAttribute("filtro", estado);
        model.addAttribute("estados", EstadoPedido.values());
        return "panel/pedidos";
    }

    @GetMapping("/pedidos/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("pedido", pedidos.detalle(id));
        model.addAttribute("estados", EstadoPedido.values());
        return "panel/pedido";
    }

    @PostMapping("/pedidos/{id}/estado")
    public String cambiarEstado(@PathVariable Long id, @RequestParam EstadoPedido estado, RedirectAttributes ra) {
        try {
            pedidos.cambiarEstado(id, estado);
            ra.addFlashAttribute("ok", "Estado actualizado: " + estado.getEtiqueta());
        } catch (ValidacionException e) {
            ra.addFlashAttribute("aviso", e.getMessage());
        }
        return "redirect:/panel/pedidos/" + id;
    }

    @PostMapping("/pedidos/{id}/precio")
    public String precioFinal(@PathVariable Long id, @RequestParam(required = false) BigDecimal precioFinal,
                              RedirectAttributes ra) {
        try {
            pedidos.fijarPrecioFinal(id, precioFinal);
            ra.addFlashAttribute("ok", "Precio final guardado");
        } catch (ValidacionException e) {
            ra.addFlashAttribute("aviso", e.getMessage());
        }
        return "redirect:/panel/pedidos/" + id;
    }

    @PostMapping("/pedidos/{id}/presupuesto")
    public String enviarPresupuesto(@PathVariable Long id, @RequestParam(required = false) String nota, RedirectAttributes ra) {
        try {
            pedidos.enviarPresupuesto(id, nota);
            ra.addFlashAttribute("ok", "Presupuesto enviado al chat del cliente");
        } catch (ValidacionException e) {
            ra.addFlashAttribute("aviso", e.getMessage());
        }
        return "redirect:/panel/pedidos/" + id;
    }

    @GetMapping("/pedidos/{id}/foto/{fotoId}")
    public ResponseEntity<byte[]> foto(@PathVariable Long id, @PathVariable Long fotoId) {
        FotoPedido foto = pedidos.foto(id, fotoId).orElseThrow(() -> new RecursoNoEncontradoException("Foto"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.getContentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(foto.getDatos());
    }
}

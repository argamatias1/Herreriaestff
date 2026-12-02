package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.PedidoSeguimientoDto;
import com.herreria.presupuestos.model.FotoPedido;
import com.herreria.presupuestos.service.SeguimientoService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Páginas del cliente a las que se entra con el código de seguimiento (sin cuenta ni contraseña). */
@Controller
@RequiredArgsConstructor
public class SeguimientoController {

    private final SeguimientoService seguimientoService;

    /** Pantalla de confirmación con el link para guardar o compartir. */
    @GetMapping("/pedido/enviado/{codigo}")
    public String enviado(@PathVariable String codigo, Model model, HttpServletResponse response) {
        PedidoSeguimientoDto pedido = buscar(codigo);
        noIndexar(response);

        String link = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/seguimiento/{codigo}").buildAndExpand(pedido.codigo()).toUriString();
        String mensaje = "Mi pedido de presupuesto de " + pedido.productoNombre() + ": " + link;

        model.addAttribute("pedido", pedido);
        model.addAttribute("link", link);
        model.addAttribute("whatsappUrl", "https://wa.me/?text=" + URLEncoder.encode(mensaje, StandardCharsets.UTF_8));
        return "enviado";
    }

    @GetMapping("/seguimiento/{codigo}")
    public String seguimiento(@PathVariable String codigo, Model model, HttpServletResponse response) {
        noIndexar(response);
        model.addAttribute("pedido", buscar(codigo));
        model.addAttribute("conChat", true);       // carga el cliente WebSocket en esta página
        return "seguimiento";
    }

    /** Solo entrega la foto si pertenece al pedido del código indicado. */
    @GetMapping("/seguimiento/{codigo}/foto/{fotoId}")
    public ResponseEntity<byte[]> foto(@PathVariable String codigo, @PathVariable Long fotoId) {
        FotoPedido foto = seguimientoService.foto(codigo, fotoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.getContentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(foto.getDatos());
    }

    private PedidoSeguimientoDto buscar(String codigo) {
        return seguimientoService.buscar(codigo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Las páginas con código personal no deben aparecer en buscadores. */
    private void noIndexar(HttpServletResponse response) {
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
    }
}

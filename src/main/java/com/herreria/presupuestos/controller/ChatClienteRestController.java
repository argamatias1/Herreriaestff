package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.MensajeDto;
import com.herreria.presupuestos.model.AutorMensaje;
import com.herreria.presupuestos.model.Mensaje;
import com.herreria.presupuestos.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Parte HTTP del chat del CLIENTE. Todo se resuelve a partir del código de seguimiento de la URL:
 * con un código solo se llega a ESE pedido. Los textos van por WebSocket; acá van el historial,
 * las fotos y el botón "Aceptar".
 */
@RestController
@RequestMapping("/seguimiento/{codigo}/chat")
@RequiredArgsConstructor
public class ChatClienteRestController {

    private final ChatService chat;

    @GetMapping("/mensajes")
    public List<MensajeDto> mensajes(@PathVariable String codigo, @RequestParam(required = false) Long despues) {
        return chat.historial(chat.pedidoId(codigo), despues);
    }

    @PostMapping("/foto")
    public MensajeDto enviarFoto(@PathVariable String codigo, @RequestParam("foto") MultipartFile foto,
                                 @RequestParam(required = false) String texto) {
        return chat.enviarFoto(codigo, AutorMensaje.CLIENTE, foto, texto);
    }

    @GetMapping("/foto/{mensajeId}")
    public ResponseEntity<byte[]> foto(@PathVariable String codigo, @PathVariable Long mensajeId) {
        Mensaje m = chat.foto(chat.pedidoId(codigo), mensajeId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(m.getFotoContentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(m.getFoto());
    }

    @PostMapping("/aceptar")
    public MensajeDto aceptar(@PathVariable String codigo) {
        return chat.aceptarPresupuesto(codigo);
    }
}

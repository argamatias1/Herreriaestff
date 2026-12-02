package com.herreria.presupuestos.controller.panel;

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

/** Parte HTTP del chat del HERRERO (historial, fotos y marcar como leído). Requiere sesión (/panel/**). */
@RestController
@RequestMapping("/panel/pedidos/{id}/chat")
@RequiredArgsConstructor
public class ChatPanelRestController {

    private final ChatService chat;

    @GetMapping("/mensajes")
    public List<MensajeDto> mensajes(@PathVariable Long id, @RequestParam(required = false) Long despues) {
        return chat.historial(id, despues);
    }

    @PostMapping("/foto")
    public MensajeDto enviarFoto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto,
                                 @RequestParam(required = false) String texto) {
        return chat.enviarFoto(chat.codigoDe(id), AutorMensaje.HERRERO, foto, texto);
    }

    @GetMapping("/foto/{mensajeId}")
    public ResponseEntity<byte[]> foto(@PathVariable Long id, @PathVariable Long mensajeId) {
        Mensaje m = chat.foto(id, mensajeId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(m.getFotoContentType()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(m.getFoto());
    }

    @PostMapping("/leer")
    public void marcarLeidos(@PathVariable Long id) {
        chat.marcarLeidos(id);
    }
}

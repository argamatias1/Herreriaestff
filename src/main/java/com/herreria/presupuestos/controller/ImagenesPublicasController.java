package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.model.Herreria;
import com.herreria.presupuestos.model.ProductoFoto;
import com.herreria.presupuestos.service.NegocioService;
import com.herreria.presupuestos.service.ProductoPanelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

/** Imágenes públicas: el logo de la herrería y las fotos de ejemplo de los productos. */
@RestController
@RequiredArgsConstructor
public class ImagenesPublicasController {

    private final NegocioService negocio;
    private final ProductoPanelService productos;

    @GetMapping("/logo")
    public ResponseEntity<byte[]> logo() {
        Herreria h = negocio.logo().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return imagen(h.getLogoContentType(), h.getLogo());
    }

    @GetMapping("/producto-foto/{id}")
    public ResponseEntity<byte[]> fotoProducto(@PathVariable Long id) {
        ProductoFoto f = productos.foto(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return imagen(f.getContentType(), f.getDatos());
    }

    private ResponseEntity<byte[]> imagen(String contentType, byte[] datos) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(datos);
    }
}

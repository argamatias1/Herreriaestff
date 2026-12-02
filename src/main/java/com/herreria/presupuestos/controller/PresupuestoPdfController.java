package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.service.PresupuestoService;
import com.herreria.presupuestos.service.PresupuestoService.ArchivoPdf;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Descarga del PDF. Del lado del cliente se entra con el código de seguimiento; del lado del herrero,
 * con su sesión (la ruta /panel/** ya está protegida por Spring Security).
 */
@RestController
@RequiredArgsConstructor
public class PresupuestoPdfController {

    private final PresupuestoService presupuestos;

    @GetMapping("/seguimiento/{codigo}/presupuesto.pdf")
    public ResponseEntity<byte[]> delCliente(@PathVariable String codigo) {
        return pdf(presupuestos.paraCliente(codigo));
    }

    @GetMapping("/panel/pedidos/{id}/presupuesto.pdf")
    public ResponseEntity<byte[]> delHerrero(@PathVariable Long id) {
        return pdf(presupuestos.paraHerrero(id));
    }

    private ResponseEntity<byte[]> pdf(ArchivoPdf archivo) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(archivo.nombre()).build().toString())
                .cacheControl(CacheControl.noStore())                 // contiene datos personales: no se guarda en cachés
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Robots-Tag", "noindex, nofollow")
                .body(archivo.contenido());
    }
}

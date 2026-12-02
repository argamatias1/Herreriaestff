package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.EstimadoDto;
import com.herreria.presupuestos.dto.EstimadoRequest;
import com.herreria.presupuestos.service.EstimadoCalculado;
import com.herreria.presupuestos.service.EstimadoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Estimado en vivo. Es un GET sin efectos secundarios: no guarda nada. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class EstimadoRestController {

    private final EstimadoService estimadoService;

    @GetMapping("/estimado")
    public EstimadoDto estimar(@Valid EstimadoRequest req) {
        EstimadoCalculado c = estimadoService.calcular(req.productoId(), req.terminacionId(),
                req.ancho(), req.alto(), req.cantidad());
        return EstimadoDto.desde(c.producto(), c.resultado());
    }
}

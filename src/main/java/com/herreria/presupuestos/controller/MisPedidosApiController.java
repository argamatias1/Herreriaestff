package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.dto.ConsultaPedidos;
import com.herreria.presupuestos.dto.PedidoPublicoDto;
import com.herreria.presupuestos.service.MisPedidosService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Se usa POST (y no GET) para que los códigos secretos no queden en la URL ni en los registros del servidor. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MisPedidosApiController {

    private final MisPedidosService misPedidos;

    @PostMapping("/mis-pedidos")
    public List<PedidoPublicoDto> consultar(@RequestBody ConsultaPedidos consulta) {
        return misPedidos.consultar(consulta == null ? null : consulta.codigos());
    }
}

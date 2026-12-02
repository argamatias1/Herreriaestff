package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.PedidoSeguimientoDto;
import com.herreria.presupuestos.model.FotoPedido;
import com.herreria.presupuestos.repository.FotoPedidoRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Consultas del cliente a su propio pedido, siempre a través del código de seguimiento. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SeguimientoService {

    private final PedidoRepository pedidoRepository;
    private final FotoPedidoRepository fotoRepository;

    public Optional<PedidoSeguimientoDto> buscar(String codigo) {
        return parsear(codigo)
                .flatMap(pedidoRepository::findByCodigoSeguimiento)
                .map(p -> PedidoSeguimientoDto.desde(p, fotoRepository.idsPorPedido(p.getId())));
    }

    public Optional<FotoPedido> foto(String codigo, Long fotoId) {
        return parsear(codigo).flatMap(c -> fotoRepository.findByIdAndPedido_CodigoSeguimiento(fotoId, c));
    }

    /** Un código mal formado equivale a "no existe", sin lanzar errores. */
    private Optional<UUID> parsear(String codigo) {
        try {
            return Optional.of(UUID.fromString(codigo));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}

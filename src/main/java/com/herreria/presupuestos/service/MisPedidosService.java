package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.PedidoPublicoDto;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * "Mis pedidos": el dispositivo del comprador guarda los códigos de seguimiento de sus pedidos y acá se
 * consulta su estado. Solo se responde por los códigos que el dispositivo ya conoce (no hay forma de listar
 * pedidos ajenos), con un máximo por consulta.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MisPedidosService {

    public static final int MAXIMO_CODIGOS = 30;

    private final PedidoRepository pedidoRepository;

    public List<PedidoPublicoDto> consultar(List<String> codigos) {
        Set<UUID> validos = new LinkedHashSet<>();
        if (codigos != null) {
            for (String c : codigos) {
                if (validos.size() >= MAXIMO_CODIGOS) {
                    break;
                }
                try {
                    validos.add(UUID.fromString(c.trim()));
                } catch (IllegalArgumentException | NullPointerException e) {
                    // un código mal formado simplemente no existe
                }
            }
        }
        if (validos.isEmpty()) {
            return List.of();
        }
        return pedidoRepository.findByCodigoSeguimientoIn(validos).stream()
                .sorted(Comparator.comparing(Pedido::getFechaCreacion).reversed())
                .map(PedidoPublicoDto::desde)
                .toList();
    }
}

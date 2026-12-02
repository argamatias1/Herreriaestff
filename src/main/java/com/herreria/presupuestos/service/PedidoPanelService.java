package com.herreria.presupuestos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.herreria.presupuestos.dto.PedidoDetalleDto;
import com.herreria.presupuestos.dto.PedidoResumenDto;
import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.FotoPedido;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.repository.FotoPedidoRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Gestión de pedidos desde el panel del herrero. */
@Service
@RequiredArgsConstructor
public class PedidoPanelService {

    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("1000000000");

    private final PedidoRepository pedidoRepository;
    private final FotoPedidoRepository fotoRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<PedidoResumenDto> listar(EstadoPedido filtro) {
        List<Pedido> pedidos = filtro == null
                ? pedidoRepository.findAllByOrderByFechaCreacionDesc()
                : pedidoRepository.findByEstadoOrderByFechaCreacionDesc(filtro);
        return pedidos.stream().map(PedidoResumenDto::desde).toList();
    }

    /** Cantidad de pedidos por estado (todos los estados, aunque sean 0). */
    @Transactional(readOnly = true)
    public Map<EstadoPedido, Long> contadores() {
        Map<EstadoPedido, Long> mapa = new EnumMap<>(EstadoPedido.class);
        for (EstadoPedido e : EstadoPedido.values()) {
            mapa.put(e, pedidoRepository.countByEstado(e));
        }
        return mapa;
    }

    @Transactional(readOnly = true)
    public PedidoDetalleDto detalle(Long id) {
        Pedido p = buscar(id);
        return PedidoDetalleDto.desde(p, fotoRepository.idsPorPedido(id), leerDesglose(p));
    }

    @Transactional
    public void cambiarEstado(Long id, EstadoPedido nuevo) {
        Pedido p = buscar(id);
        if (nuevo == EstadoPedido.PRESUPUESTADO && p.getPrecioFinal() == null) {
            throw new ValidacionException(null, "Cargá el precio final antes de pasar el pedido a \"Presupuestado\"");
        }
        if (nuevo == EstadoPedido.PRESUPUESTADO && p.getEstado() != EstadoPedido.PRESUPUESTADO) {
            p.setFechaPresupuesto(LocalDateTime.now());
        }
        p.setEstado(nuevo);
    }

    @Transactional
    public void fijarPrecioFinal(Long id, BigDecimal precio) {
        if (precio == null || precio.signum() <= 0 || precio.compareTo(PRECIO_MAXIMO) >= 0) {
            throw new ValidacionException("precioFinal", "Ingresá un precio válido, mayor a 0");
        }
        buscar(id).setPrecioFinal(precio.setScale(2, java.math.RoundingMode.HALF_UP));
    }

    /** La foto solo se entrega si pertenece al pedido indicado. */
    @Transactional(readOnly = true)
    public Optional<FotoPedido> foto(Long pedidoId, Long fotoId) {
        return fotoRepository.findById(fotoId).filter(f -> f.getPedido().getId().equals(pedidoId));
    }

    private Pedido buscar(Long id) {
        return pedidoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Pedido " + id));
    }

    /** Lee la copia del cálculo guardada con el pedido; si no se puede leer, simplemente no se muestra. */
    private ResultadoPresupuesto leerDesglose(Pedido p) {
        if (p.getSnapshotDesglose() == null) {
            return null;
        }
        try {
            return objectMapper.readValue(p.getSnapshotDesglose(), ResultadoPresupuesto.class);
        } catch (Exception e) {
            return null;
        }
    }
}

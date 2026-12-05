package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.PedidoResumenDto;
import com.herreria.presupuestos.dto.ResumenDto;
import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Material;
import com.herreria.presupuestos.repository.MaterialRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Cuentas simples del negocio: cuántos pedidos, cuánto se vendió, qué se pide más, qué hay que atender. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ResumenPanelService {

    private static final List<EstadoPedido> VENDIDOS = List.of(EstadoPedido.ACEPTADO, EstadoPedido.TERMINADO);
    private static final List<EstadoPedido> EN_NEGOCIACION = List.of(EstadoPedido.PRESUPUESTADO);

    private final PedidoRepository pedidoRepository;
    private final MaterialRepository materialRepository;
    private final ProductoRepository productoRepository;
    private final ChatService chatService;

    public ResumenDto resumen() {
        Map<EstadoPedido, Long> porEstado = new EnumMap<>(EstadoPedido.class);
        long total = 0;
        for (EstadoPedido e : EstadoPedido.values()) {
            long n = pedidoRepository.countByEstado(e);
            porEstado.put(e, n);
            total += n;
        }

        // Tasa de aceptación: de los presupuestos que el cliente ya respondió o tiene en mano, cuántos aceptó
        long aceptados = porEstado.get(EstadoPedido.ACEPTADO) + porEstado.get(EstadoPedido.TERMINADO);
        long conPresupuesto = aceptados + porEstado.get(EstadoPedido.PRESUPUESTADO) + porEstado.get(EstadoPedido.RECHAZADO);
        Integer tasa = conPresupuesto == 0 ? null : (int) Math.round(aceptados * 100.0 / conPresupuesto);

        BigDecimal confirmados = pedidoRepository.sumaPrecios(VENDIDOS);
        BigDecimal delMes = pedidoRepository.sumaPreciosDesde(VENDIDOS, LocalDate.now().withDayOfMonth(1).atStartOfDay());
        BigDecimal enNegociacion = pedidoRepository.sumaPrecios(EN_NEGOCIACION);

        long desactualizados = materialRepository.findAll().stream().filter(Material::isDesactualizado).count();
        List<ResumenDto.TopProducto> top = pedidoRepository.masPedidos(PageRequest.of(0, 5)).stream()
                .map(f -> new ResumenDto.TopProducto((String) f[0], (Long) f[1])).toList();
        List<PedidoResumenDto> ultimos = pedidoRepository.findTop5ByOrderByFechaCreacionDesc().stream()
                .map(PedidoResumenDto::desde).toList();

        return new ResumenDto(total, porEstado, confirmados, delMes, enNegociacion, tasa, chatService.noLeidosTotal(),
                desactualizados, productoRepository.countByActivoTrue(), top, ultimos);
    }
}

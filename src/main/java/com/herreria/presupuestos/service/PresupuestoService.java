package com.herreria.presupuestos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.herreria.presupuestos.dto.DatosPresupuesto;
import com.herreria.presupuestos.dto.LineaDesglose;
import com.herreria.presupuestos.dto.PedidoSeguimientoDto;
import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.model.Herreria;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.repository.HerreriaRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Arma el PDF del presupuesto de un pedido, con las reglas de quién puede descargarlo. */
@Service
@RequiredArgsConstructor
public class PresupuestoService {

    public record ArchivoPdf(String nombre, byte[] contenido) {
    }

    private final PedidoRepository pedidoRepository;
    private final HerreriaRepository herreriaRepository;
    private final PresupuestoPdfGenerador generador;
    private final ObjectMapper objectMapper;

    /** El herrero puede bajar el PDF en cuanto el pedido tiene precio final. */
    @Transactional(readOnly = true)
    public ArchivoPdf paraHerrero(Long pedidoId) {
        Pedido p = pedidoRepository.findById(pedidoId).orElseThrow(() -> new RecursoNoEncontradoException("Pedido " + pedidoId));
        if (p.getPrecioFinal() == null) {
            throw new RecursoNoEncontradoException("El pedido todavía no tiene precio final");
        }
        return generar(p);
    }

    /** El cliente solo lo baja con su código y después de que el herrero le envió el presupuesto. */
    @Transactional(readOnly = true)
    public ArchivoPdf paraCliente(String codigo) {
        Pedido p = parsear(codigo)
                .flatMap(pedidoRepository::findByCodigoSeguimiento)
                .filter(Pedido::presupuestoEnviado)
                .orElseThrow(() -> new RecursoNoEncontradoException("Presupuesto"));
        return generar(p);
    }

    private ArchivoPdf generar(Pedido p) {
        DatosPresupuesto datos = datos(p, herreriaRepository.findById(Herreria.ID_UNICO).orElse(null));
        return new ArchivoPdf("presupuesto-" + datos.numero() + ".pdf", generador.generar(datos));
    }

    /** Junta los datos del pedido y del negocio. Visible para poder probarlo sin generar el PDF. */
    DatosPresupuesto datos(Pedido p, Herreria h) {
        int dias = h == null ? 15 : h.getDiasValidezPresupuesto();
        LocalDate emision = p.getFechaPresupuesto() != null ? p.getFechaPresupuesto().toLocalDate() : LocalDate.now();
        return new DatosPresupuesto(
                String.format("%06d", p.getId()), emision, emision.plusDays(dias), dias,
                h == null || h.getNombre() == null ? "Herrería" : h.getNombre(),
                h == null ? null : h.getTelefonoWhatsapp(), h == null ? null : h.getZonaTrabajo(),
                h == null ? null : h.getLogo(), h == null ? null : h.getCondicionesPago(),
                p.getClienteNombre(), p.getClienteTelefono(), p.getZona(),
                p.getProductoNombre(), PedidoSeguimientoDto.medidas(p), p.getTerminacionNombre(), p.getDescripcion(),
                lineas(p), p.getPrecioFinal());
    }

    /**
     * Renglones del desglose tomados de la copia guardada con el pedido (sin margen visible). Si el herrero
     * ajustó el precio final después de ver el trabajo, se agrega un renglón de ajuste para que
     * los renglones sigan sumando exactamente el total.
     */
    List<LineaDesglose> lineas(Pedido p) {
        List<LineaDesglose> lineas = new ArrayList<>(leerLineas(p));
        if (lineas.isEmpty()) {
            return List.of(new LineaDesglose("Trabajo: " + p.getProductoNombre(), p.getPrecioFinal()));
        }
        BigDecimal suma = lineas.stream().map(LineaDesglose::monto).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal ajuste = p.getPrecioFinal().subtract(suma);
        if (ajuste.signum() != 0) {
            lineas.add(new LineaDesglose("Ajuste según relevamiento del trabajo", ajuste));
        }
        return lineas;
    }

    private List<LineaDesglose> leerLineas(Pedido p) {
        if (p.getSnapshotDesglose() == null) {
            return List.of();
        }
        try {
            ResultadoPresupuesto r = objectMapper.readValue(p.getSnapshotDesglose(), ResultadoPresupuesto.class);
            return r.lineas() == null ? List.of() : r.lineas();
        } catch (Exception e) {
            return List.of();
        }
    }

    private java.util.Optional<UUID> parsear(String codigo) {
        try {
            return java.util.Optional.of(UUID.fromString(codigo));
        } catch (IllegalArgumentException e) {
            return java.util.Optional.empty();
        }
    }
}

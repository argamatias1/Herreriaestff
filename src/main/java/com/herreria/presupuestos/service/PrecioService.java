package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.AumentoForm;
import com.herreria.presupuestos.dto.CambioPrecio;
import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.MaterialRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import com.herreria.presupuestos.repository.TerminacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Aumento masivo de precios en dos pasos: primero se calcula una vista previa (no cambia nada),
 * y recién al confirmar se aplica. Cada cambio queda en el historial.
 * Los pedidos ya enviados no se ven afectados: guardan una copia de los precios que usaron.
 */
@Service
@RequiredArgsConstructor
public class PrecioService {

    private final MaterialRepository materialRepository;
    private final TerminacionRepository terminacionRepository;
    private final ProductoRepository productoRepository;
    private final HistorialPrecioService historial;

    @Transactional(readOnly = true)
    public List<CambioPrecio> vistaPrevia(AumentoForm form) {
        return calcular(form, false);
    }

    /** @return cuántos precios se actualizaron */
    @Transactional
    public int aplicar(AumentoForm form) {
        return calcular(form, true).size();
    }

    private List<CambioPrecio> calcular(AumentoForm form, boolean aplicar) {
        BigDecimal factor = BigDecimal.ONE.add(form.getPorcentaje().movePointLeft(2));
        String motivo = "Aumento masivo " + form.getPorcentaje().stripTrailingZeros().toPlainString() + " %";
        List<CambioPrecio> cambios = new ArrayList<>();
        LocalDateTime ahora = LocalDateTime.now();

        if (form.getMaterialIds() != null && !form.getMaterialIds().isEmpty()) {
            for (Material m : materialRepository.findAllById(form.getMaterialIds())) {
                registrar(cambios, aplicar, motivo, TipoEntidadPrecio.MATERIAL, m.getId(), m.getNombre(),
                        m.getPrecio(), factor, nuevo -> {
                            m.setPrecio(nuevo);
                            m.setFechaActualizacion(ahora);
                        });
            }
        }
        if (form.isIncluirTerminaciones()) {
            for (Terminacion t : terminacionRepository.findAllByOrderByNombreAsc()) {
                if (t.getTipoPrecio() == TipoPrecioTerminacion.POR_M2) {   // un porcentaje no es un precio
                    registrar(cambios, aplicar, motivo, TipoEntidadPrecio.TERMINACION, t.getId(),
                            t.getNombre() + " (por m²)", t.getValor(), factor, t::setValor);
                }
            }
        }
        if (form.isIncluirProductos()) {
            for (Producto p : productoRepository.findAllByOrderByOrdenAscNombreAsc()) {
                registrar(cambios, aplicar, motivo, TipoEntidadPrecio.PRODUCTO, p.getId(),
                        p.getNombre() + " (precio " + p.getUnidadMedida().getPrecioPor() + ")",
                        p.getPrecioUnitario(), factor, p::setPrecioUnitario);
                registrar(cambios, aplicar, motivo, TipoEntidadPrecio.PRODUCTO, p.getId(),
                        p.getNombre() + " (mano de obra)", p.getManoObraUnitaria(), factor, p::setManoObraUnitaria);
                registrar(cambios, aplicar, motivo, TipoEntidadPrecio.PRODUCTO, p.getId(),
                        p.getNombre() + " (cargo fijo)", p.getCargoFijo(), factor, p::setCargoFijo);
            }
        }
        return cambios;
    }

    /** Calcula el precio nuevo (redondeado al peso) y, si corresponde, lo aplica y lo anota en el historial. */
    private void registrar(List<CambioPrecio> cambios, boolean aplicar, String motivo, TipoEntidadPrecio tipo,
                           Long id, String nombre, BigDecimal anterior, BigDecimal factor, Consumer<BigDecimal> setter) {
        if (anterior == null || anterior.signum() <= 0) {
            return;     // precio no cargado o en cero: no hay nada que aumentar
        }
        BigDecimal nuevo = anterior.multiply(factor).setScale(0, RoundingMode.HALF_UP);
        cambios.add(new CambioPrecio(tipo, id, nombre, anterior, nuevo));
        if (aplicar) {
            setter.accept(nuevo);
            historial.registrar(tipo, id, nombre, anterior, nuevo, motivo);
        }
    }
}

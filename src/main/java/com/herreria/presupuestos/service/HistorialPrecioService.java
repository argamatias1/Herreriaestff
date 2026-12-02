package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.HistorialPrecio;
import com.herreria.presupuestos.model.TipoEntidadPrecio;
import com.herreria.presupuestos.repository.HistorialPrecioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HistorialPrecioService {

    private final HistorialPrecioRepository repository;

    /** Registra un cambio de precio. Si el valor no cambió, no hace nada. */
    @Transactional
    public void registrar(TipoEntidadPrecio tipo, Long entidadId, String nombre,
                          BigDecimal anterior, BigDecimal nuevo, String motivo) {
        if (anterior == null || nuevo == null || anterior.compareTo(nuevo) == 0) {
            return;
        }
        HistorialPrecio h = new HistorialPrecio();
        h.setTipoEntidad(tipo);
        h.setEntidadId(entidadId);
        h.setEntidadNombre(nombre);
        h.setPrecioAnterior(anterior);
        h.setPrecioNuevo(nuevo);
        h.setMotivo(motivo);
        repository.save(h);
    }

    @Transactional(readOnly = true)
    public List<HistorialPrecio> ultimos() {
        return repository.findTop200ByOrderByFechaDescIdDesc();
    }
}

package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.TipoEntidadPrecio;
import com.herreria.presupuestos.model.TipoPrecioTerminacion;
import com.herreria.presupuestos.model.Terminacion;
import com.herreria.presupuestos.repository.TerminacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TerminacionService {

    private final TerminacionRepository repository;
    private final HistorialPrecioService historial;

    @Transactional(readOnly = true)
    public List<Terminacion> listar() {
        return repository.findAllByOrderByNombreAsc();
    }

    @Transactional(readOnly = true)
    public Terminacion obtener(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Terminación " + id));
    }

    @Transactional
    public Terminacion guardar(Long id, Terminacion datos) {
        if (datos.getTipoPrecio() == TipoPrecioTerminacion.PORCENTAJE && datos.getValor().doubleValue() > 1000) {
            throw new ValidacionException("valor", "Un porcentaje no puede superar 1000 %");
        }
        Terminacion t = id == null ? new Terminacion() : obtener(id);
        var valorAnterior = t.getValor();
        var tipoAnterior = t.getTipoPrecio();

        t.setNombre(datos.getNombre().trim());
        t.setTipoPrecio(datos.getTipoPrecio());
        t.setValor(datos.getValor());
        t.setActiva(datos.isActiva());

        if (id == null) {
            return repository.save(t);
        }
        // solo tiene sentido comparar si sigue siendo del mismo tipo ($ por m² vs. %)
        if (tipoAnterior == t.getTipoPrecio()) {
            historial.registrar(TipoEntidadPrecio.TERMINACION, t.getId(), t.getNombre(), valorAnterior, t.getValor(), "Edición manual");
        }
        return t;
    }

    @Transactional
    public void cambiarActiva(Long id) {
        Terminacion t = obtener(id);
        t.setActiva(!t.isActiva());
    }

    @Transactional
    public void eliminar(Long id) {
        repository.delete(obtener(id));    // se desvincula sola de los productos (ON DELETE CASCADE)
    }
}

package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.Material;
import com.herreria.presupuestos.model.TipoEntidadPrecio;
import com.herreria.presupuestos.repository.MaterialRepository;
import com.herreria.presupuestos.repository.ProductoMaterialRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MaterialService {

    private final MaterialRepository repository;
    private final ProductoMaterialRepository productoMaterialRepository;
    private final HistorialPrecioService historial;

    @Transactional(readOnly = true)
    public List<Material> listar() {
        return repository.findAllByOrderByNombreAsc();
    }

    @Transactional(readOnly = true)
    public Material obtener(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Material " + id));
    }

    /** Crea o edita. Si cambia el precio, actualiza la fecha y deja registro en el historial. */
    @Transactional
    public Material guardar(Long id, Material datos) {
        Material m = id == null ? new Material() : obtener(id);
        var precioAnterior = m.getPrecio();

        m.setNombre(datos.getNombre().trim());
        m.setUnidadCompra(datos.getUnidadCompra());
        m.setContenidoUnidadCompra(datos.getContenidoUnidadCompra());
        m.setPrecio(datos.getPrecio());

        if (id == null) {
            m.setFechaActualizacion(LocalDateTime.now());
            return repository.save(m);
        }
        if (precioAnterior.compareTo(m.getPrecio()) != 0) {
            m.setFechaActualizacion(LocalDateTime.now());
            historial.registrar(TipoEntidadPrecio.MATERIAL, m.getId(), m.getNombre(), precioAnterior, m.getPrecio(), "Edición manual");
        }
        return m;
    }

    /** Marca el precio como revisado hoy sin cambiarlo (para sacarlo del aviso amarillo). */
    @Transactional
    public void confirmarPrecio(Long id) {
        obtener(id).setFechaActualizacion(LocalDateTime.now());
    }

    @Transactional
    public void eliminar(Long id) {
        Material m = obtener(id);
        List<String> usos = productoMaterialRepository.productosQueUsan(id);
        if (!usos.isEmpty()) {
            throw new ValidacionException(null, "No se puede borrar \"" + m.getNombre()
                    + "\": lo usan estos productos: " + String.join(", ", usos));
        }
        repository.delete(m);
    }
}

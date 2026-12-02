package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.dto.LineaMaterialForm;
import com.herreria.presupuestos.dto.ProductoForm;
import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Alta, edición, duplicado, orden y fotos de los productos (los carga el herrero). */
@Service
@RequiredArgsConstructor
public class ProductoPanelService {

    public static final int MAXIMO_FOTOS = 6;
    private static final long MAXIMO_BYTES = 2L * 1024 * 1024;

    private final ProductoRepository productoRepository;
    private final MaterialRepository materialRepository;
    private final TerminacionRepository terminacionRepository;
    private final ProductoFotoRepository fotoRepository;
    private final ConfiguracionService configuracionService;
    private final CalculadoraPresupuestoService calculadora;
    private final HistorialPrecioService historial;
    private final ValidadorFotos validadorImagenes;

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public List<Producto> listar() {
        return productoRepository.findAllByOrderByOrdenAscNombreAsc();
    }

    @Transactional(readOnly = true)
    public ProductoForm formulario(Long id) {
        Producto p = buscar(id);
        ProductoForm f = new ProductoForm();
        f.setNombre(p.getNombre());
        f.setCategoria(p.getCategoria());
        f.setDescripcion(p.getDescripcion());
        f.setActivo(p.isActivo());
        f.setModoCalculo(p.getModoCalculo());
        f.setUnidadMedida(p.getUnidadMedida());
        f.setPrecioUnitario(p.getPrecioUnitario());
        f.setManoObraUnitaria(p.getManoObraUnitaria());
        f.setMedidaMinima(p.getMedidaMinima());
        f.setCargoFijo(p.getCargoFijo());
        f.setTerminacionIds(p.getTerminaciones().stream().map(Terminacion::getId).collect(Collectors.toCollection(ArrayList::new)));
        f.setMateriales(p.getMateriales().stream().map(pm -> {
            LineaMaterialForm l = new LineaMaterialForm();
            l.setMaterialId(pm.getMaterial().getId());
            l.setCantidad(pm.getCantidad());
            return l;
        }).collect(Collectors.toCollection(ArrayList::new)));
        return f;
    }

    @Transactional(readOnly = true)
    public List<Long> fotoIds(Long productoId) {
        return fotoRepository.idsPorProducto(productoId);
    }

    @Transactional(readOnly = true)
    public Optional<ProductoFoto> foto(Long fotoId) {
        return fotoRepository.findById(fotoId);
    }

    // ------------------------------------------------------------------ alta y edición

    /** Crea (id = null) o edita un producto. @return el id del producto guardado */
    @Transactional
    public Long guardar(Long id, ProductoForm f) {
        validar(f);
        Producto p;
        if (id == null) {
            p = new Producto();
            p.setOrden(productoRepository.maxOrden() + 1);
        } else {
            p = buscar(id);
        }
        BigDecimal precioAntes = p.getPrecioUnitario();
        BigDecimal manoObraAntes = p.getManoObraUnitaria();
        BigDecimal cargoAntes = p.getCargoFijo();

        aplicar(p, f);
        p = productoRepository.save(p);

        if (id != null) {
            String motivo = "Edición manual";
            historial.registrar(TipoEntidadPrecio.PRODUCTO, p.getId(), p.getNombre() + " (precio " + p.getUnidadMedida().getPrecioPor() + ")", precioAntes, p.getPrecioUnitario(), motivo);
            historial.registrar(TipoEntidadPrecio.PRODUCTO, p.getId(), p.getNombre() + " (mano de obra)", manoObraAntes, p.getManoObraUnitaria(), motivo);
            historial.registrar(TipoEntidadPrecio.PRODUCTO, p.getId(), p.getNombre() + " (cargo fijo)", cargoAntes, p.getCargoFijo(), motivo);
        }
        return p.getId();
    }

    /** Copia los datos del formulario a la entidad. Solo queda lo que corresponde al modo elegido. */
    private void aplicar(Producto p, ProductoForm f) {
        p.setNombre(f.getNombre().trim());
        p.setCategoria(vacioANulo(f.getCategoria()));
        p.setDescripcion(vacioANulo(f.getDescripcion()));
        p.setActivo(f.isActivo());
        p.setModoCalculo(f.getModoCalculo());
        p.setUnidadMedida(f.getUnidadMedida());
        p.setMedidaMinima(f.getMedidaMinima());
        p.setCargoFijo(f.getCargoFijo());

        p.getMateriales().clear();
        if (f.getModoCalculo() == ModoCalculo.SIMPLE) {
            p.setPrecioUnitario(f.getPrecioUnitario());
            p.setManoObraUnitaria(null);
        } else {
            p.setPrecioUnitario(null);
            p.setManoObraUnitaria(f.getManoObraUnitaria());
            Map<Long, Material> porId = materialRepository.findAllById(idsDeMateriales(f)).stream()
                    .collect(Collectors.toMap(Material::getId, Function.identity()));
            for (LineaMaterialForm l : lineasCompletas(f)) {
                ProductoMaterial pm = new ProductoMaterial();
                pm.setProducto(p);
                pm.setMaterial(porId.get(l.getMaterialId()));
                pm.setCantidad(l.getCantidad());
                p.getMateriales().add(pm);
            }
        }
        p.getTerminaciones().clear();
        if (f.getTerminacionIds() != null && !f.getTerminacionIds().isEmpty()) {
            p.getTerminaciones().addAll(terminacionRepository.findAllById(f.getTerminacionIds()));
        }
    }

    /** Reglas que dependen del modo de cálculo y de las terminaciones elegidas. */
    public void validar(ProductoForm f) {
        List<ErrorCampo> errores = new ArrayList<>();

        if (f.getModoCalculo() == ModoCalculo.SIMPLE) {
            if (f.getPrecioUnitario() == null || f.getPrecioUnitario().signum() <= 0) {
                errores.add(new ErrorCampo("precioUnitario", "Ingresá el precio " + f.getUnidadMedida().getPrecioPor() + " (mayor a 0)"));
            }
        } else {
            if (f.getManoObraUnitaria() == null) {
                errores.add(new ErrorCampo("manoObraUnitaria", "Ingresá la mano de obra " + f.getUnidadMedida().getPrecioPor() + " (puede ser 0)"));
            }
            validarMateriales(f, errores);
        }

        if (f.getTerminacionIds() != null) {
            for (Terminacion t : terminacionRepository.findAllById(f.getTerminacionIds())) {
                if (!t.aplicaA(f.getUnidadMedida())) {
                    errores.add(new ErrorCampo("terminacionIds", "La terminación \"" + t.getNombre()
                            + "\" se cobra por m² y no se puede usar en trabajos medidos en " + f.getUnidadMedida().getEtiqueta()
                            + ". Usá una terminación por porcentaje."));
                }
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
    }

    private void validarMateriales(ProductoForm f, List<ErrorCampo> errores) {
        List<LineaMaterialForm> lineas = f.getMateriales();
        Set<Long> vistos = new HashSet<>();
        boolean hayAlguna = false;
        for (int i = 0; i < lineas.size(); i++) {
            LineaMaterialForm l = lineas.get(i);
            if (l == null || l.estaVacia()) {
                continue;
            }
            if (l.getMaterialId() == null) {
                errores.add(new ErrorCampo("materiales[" + i + "].materialId", "Elegí el material"));
            } else if (!vistos.add(l.getMaterialId())) {
                errores.add(new ErrorCampo("materiales[" + i + "].materialId", "Ese material ya está en la lista"));
            } else {
                hayAlguna = true;
            }
            if (l.getCantidad() == null || l.getCantidad().signum() <= 0) {
                errores.add(new ErrorCampo("materiales[" + i + "].cantidad", "Ingresá la cantidad (mayor a 0)"));
            }
        }
        if (!hayAlguna && errores.stream().noneMatch(e -> e.campo() != null && e.campo().startsWith("materiales["))) {
            errores.add(new ErrorCampo("materiales", "Agregá al menos un material a la lista"));
        }
        if (!vistos.isEmpty() && materialRepository.findAllById(vistos).size() != vistos.size()) {
            errores.add(new ErrorCampo("materiales", "Algún material elegido ya no existe"));
        }
    }

    private List<LineaMaterialForm> lineasCompletas(ProductoForm f) {
        return f.getMateriales().stream().filter(l -> l != null && !l.estaVacia()).toList();
    }

    private Set<Long> idsDeMateriales(ProductoForm f) {
        return lineasCompletas(f).stream().map(LineaMaterialForm::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    // ------------------------------------------------------------------ vista previa

    /**
     * Calcula cuánto saldría un trabajo de ejemplo con lo que hay CARGADO EN EL FORMULARIO (sin guardar),
     * para que el herrero controle que los números le cierran antes de confirmar.
     */
    @Transactional(readOnly = true)
    public ResultadoPresupuesto vistaPrevia(ProductoForm f, BigDecimal ancho, BigDecimal alto, Integer cantidad,
                                            Long terminacionId) {
        validar(f);
        Producto temporal = new Producto();
        temporal.setNombre(f.getNombre() == null || f.getNombre().isBlank() ? "Producto" : f.getNombre());
        aplicar(temporal, f);
        Terminacion terminacion = terminacionId == null ? null
                : temporal.getTerminaciones().stream().filter(t -> t.getId().equals(terminacionId)).findFirst().orElse(null);
        return calculadora.calcular(temporal, terminacion, ancho, alto, cantidad == null ? 1 : cantidad,
                configuracionService.obtener());
    }

    // ------------------------------------------------------------------ acciones de la lista

    @Transactional
    public void cambiarActivo(Long id) {
        Producto p = buscar(id);
        p.setActivo(!p.isActivo());
    }

    /** Sube o baja un producto en el orden en que lo ve el cliente (delta = -1 sube, +1 baja). */
    @Transactional
    public void mover(Long id, int delta) {
        List<Producto> lista = productoRepository.findAllByOrderByOrdenAscNombreAsc();
        for (int i = 0; i < lista.size(); i++) {
            lista.get(i).setOrden(i + 1);       // normaliza por si había órdenes repetidos
        }
        int pos = -1;
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).getId().equals(id)) {
                pos = i;
            }
        }
        if (pos < 0) {
            throw new RecursoNoEncontradoException("Producto " + id);
        }
        int destino = pos + delta;
        if (destino >= 0 && destino < lista.size()) {
            int ordenOrigen = lista.get(pos).getOrden();
            lista.get(pos).setOrden(lista.get(destino).getOrden());
            lista.get(destino).setOrden(ordenOrigen);
        }
    }

    /** Copia un producto (sin fotos) como inactivo, para que lo revise antes de publicarlo. */
    @Transactional
    public Long duplicar(Long id) {
        Producto o = buscar(id);
        Producto c = new Producto();
        String nombre = o.getNombre() + " (copia)";
        c.setNombre(nombre.length() > 120 ? nombre.substring(0, 120) : nombre);
        c.setCategoria(o.getCategoria());
        c.setDescripcion(o.getDescripcion());
        c.setActivo(false);
        c.setOrden(productoRepository.maxOrden() + 1);
        c.setModoCalculo(o.getModoCalculo());
        c.setUnidadMedida(o.getUnidadMedida());
        c.setPrecioUnitario(o.getPrecioUnitario());
        c.setManoObraUnitaria(o.getManoObraUnitaria());
        c.setMedidaMinima(o.getMedidaMinima());
        c.setCargoFijo(o.getCargoFijo());
        for (ProductoMaterial pm : o.getMateriales()) {
            ProductoMaterial nuevo = new ProductoMaterial();
            nuevo.setProducto(c);
            nuevo.setMaterial(pm.getMaterial());
            nuevo.setCantidad(pm.getCantidad());
            c.getMateriales().add(nuevo);
        }
        c.getTerminaciones().addAll(o.getTerminaciones());
        return productoRepository.save(c).getId();
    }

    // ------------------------------------------------------------------ fotos de ejemplo

    @Transactional
    public void agregarFotos(Long productoId, List<MultipartFile> archivos) {
        Producto p = buscar(productoId);
        List<MultipartFile> subidos = archivos == null ? List.of()
                : archivos.stream().filter(a -> a != null && !a.isEmpty()).toList();
        if (subidos.isEmpty()) {
            throw new ValidacionException("fotos", "Elegí al menos una foto");
        }
        long existentes = fotoRepository.countByProducto_Id(productoId);
        if (existentes + subidos.size() > MAXIMO_FOTOS) {
            throw new ValidacionException("fotos", "Cada producto puede tener hasta " + MAXIMO_FOTOS + " fotos (ya tiene " + existentes + ")");
        }
        int orden = (int) existentes;
        for (MultipartFile archivo : subidos) {
            var imagen = validadorImagenes.validarUna(archivo, MAXIMO_BYTES, "fotos");
            ProductoFoto foto = new ProductoFoto();
            foto.setProducto(p);
            foto.setContentType(imagen.contentType());
            foto.setDatos(imagen.datos());
            foto.setOrden(orden++);
            fotoRepository.save(foto);
        }
    }

    @Transactional
    public void eliminarFoto(Long productoId, Long fotoId) {
        ProductoFoto f = fotoRepository.findByIdAndProducto_Id(fotoId, productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Foto " + fotoId));
        fotoRepository.delete(f);
    }

    // ------------------------------------------------------------------ helpers

    private Producto buscar(Long id) {
        return productoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Producto " + id));
    }

    private String vacioANulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

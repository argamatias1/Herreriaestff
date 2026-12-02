package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.Producto;
import com.herreria.presupuestos.model.Terminacion;
import com.herreria.presupuestos.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** Une la base de datos con la calculadora: busca el producto y la terminación y calcula. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstimadoService {

    private final ProductoRepository productoRepository;
    private final ConfiguracionService configuracionService;
    private final CalculadoraPresupuestoService calculadora;

    public EstimadoCalculado calcular(Long productoId, Long terminacionId, BigDecimal ancho, BigDecimal alto,
                                      Integer cantidad) {
        Producto producto = productoRepository.findById(productoId)
                .filter(Producto::isActivo)
                .orElseThrow(() -> new ValidacionException("productoId", "Ese tipo de trabajo ya no está disponible"));

        Terminacion terminacion = null;
        if (terminacionId != null) {
            terminacion = producto.getTerminaciones().stream()
                    .filter(t -> t.isActiva() && t.getId().equals(terminacionId))
                    .findFirst()
                    .orElseThrow(() -> new ValidacionException("terminacionId",
                            "Esa terminación no está disponible para este trabajo"));
        }

        var resultado = calculadora.calcular(producto, terminacion, ancho, alto,
                cantidad == null ? 1 : cantidad, configuracionService.obtener());
        return new EstimadoCalculado(producto, terminacion, resultado);
    }
}

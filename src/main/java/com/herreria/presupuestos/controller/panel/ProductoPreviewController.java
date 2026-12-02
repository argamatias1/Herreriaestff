package com.herreria.presupuestos.controller.panel;

import com.herreria.presupuestos.dto.ProductoForm;
import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.service.ProductoPanelService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * Vista previa del precio de un producto con los datos del formulario SIN guardar.
 * Devuelve el cálculo completo (con costo y margen): es solo para el herrero.
 */
@RestController
@RequestMapping("/panel/api/productos")
@RequiredArgsConstructor
public class ProductoPreviewController {

    private final ProductoPanelService productos;

    @PostMapping("/vista-previa")
    public ResultadoPresupuesto vistaPrevia(ProductoForm form,
                                            @RequestParam(required = false) BigDecimal pvAncho,
                                            @RequestParam(required = false) BigDecimal pvAlto,
                                            @RequestParam(required = false) Integer pvCantidad,
                                            @RequestParam(required = false) Long pvTerminacionId) {
        return productos.vistaPrevia(form, pvAncho, pvAlto, pvCantidad, pvTerminacionId);
    }
}

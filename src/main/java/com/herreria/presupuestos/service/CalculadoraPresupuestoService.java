package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.DetalleMaterial;
import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.dto.LineaDesglose;
import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.model.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import static java.math.BigDecimal.ZERO;
import static java.math.RoundingMode.HALF_UP;

/**
 * Calcula el precio de un trabajo. Es una clase "pura": no toca la base de datos, recibe todo
 * por parámetro. Eso la hace fácil de testear y de explicar.
 *
 * <pre>
 * medida cobrada = max(medida real, medida mínima del producto)
 * SIMPLE:      base = precio por unidad × medida cobrada
 * MATERIALES:  base = Σ(material × cantidad por unidad × medida) + mano de obra × medida
 * terminación: POR_M2 → valor × medida | PORCENTAJE → % de la base
 * subtotal = base + terminación + cargo fijo
 * total    = (subtotal + margen %) redondeado al múltiplo configurado
 * </pre>
 */
@Service
public class CalculadoraPresupuestoService {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal MEDIDA_MAXIMA = BigDecimal.valueOf(100);
    private static final int CANTIDAD_MAXIMA = 999;

    /**
     * @param terminacion terminación elegida, o null si no eligió ninguna
     * @param ancho       ancho (m²) o largo (metro lineal); no se usa en escalones ni unidades
     * @param alto        alto, solo para m²
     * @param cantidad    piezas (m² / metro lineal) o cantidad de escalones / unidades
     */
    public ResultadoPresupuesto calcular(Producto producto, Terminacion terminacion,
                                         BigDecimal ancho, BigDecimal alto, int cantidad,
                                         ConfiguracionGeneral config) {
        validar(producto, terminacion, ancho, alto, cantidad);

        UnidadMedida unidad = producto.getUnidadMedida();
        BigDecimal porPieza = switch (unidad) {
            case M2 -> ancho.multiply(alto);
            case METRO_LINEAL -> ancho;
            case ESCALON, UNIDAD -> BigDecimal.ONE;
        };
        BigDecimal medidaReal = porPieza.multiply(BigDecimal.valueOf(cantidad));
        BigDecimal minima = valorONulo(producto.getMedidaMinima());
        boolean aplicoMinima = medidaReal.compareTo(minima) < 0;
        BigDecimal medida = aplicoMinima ? minima : medidaReal;

        BigDecimal precioBase = ZERO;
        BigDecimal materiales = ZERO;
        BigDecimal manoObra = ZERO;
        List<DetalleMaterial> detalle = new ArrayList<>();

        if (producto.getModoCalculo() == ModoCalculo.SIMPLE) {
            if (producto.getPrecioUnitario() == null) {
                throw new IllegalStateException("El producto '" + producto.getNombre() + "' no tiene precio cargado");
            }
            precioBase = dinero(producto.getPrecioUnitario().multiply(medida));
        } else {
            BigDecimal costoPorUnidad = ZERO;
            for (ProductoMaterial pm : producto.getMateriales()) {
                Material m = pm.getMaterial();
                // precio de compra → precio por unidad de uso → × cantidad que lleva el producto
                costoPorUnidad = costoPorUnidad.add(
                        m.getPrecio().multiply(pm.getCantidad()).divide(m.getContenidoUnidadCompra(), 6, HALF_UP));
                detalle.add(new DetalleMaterial(m.getNombre(), pm.getCantidad(), m.getPrecio(), m.getContenidoUnidadCompra()));
            }
            materiales = dinero(costoPorUnidad.multiply(medida));
            manoObra = dinero(valorONulo(producto.getManoObraUnitaria()).multiply(medida));
        }

        BigDecimal base = precioBase.add(materiales).add(manoObra);

        BigDecimal costoTerminacion = ZERO;
        if (terminacion != null) {
            costoTerminacion = terminacion.getTipoPrecio() == TipoPrecioTerminacion.POR_M2
                    ? dinero(terminacion.getValor().multiply(medida))
                    : dinero(base.multiply(terminacion.getValor()).divide(CIEN, 6, HALF_UP));
        }
        BigDecimal cargoFijo = dinero(valorONulo(producto.getCargoFijo()));

        BigDecimal subtotal = base.add(costoTerminacion).add(cargoFijo);
        BigDecimal margenPct = valorONulo(config.getMargenGananciaPct());
        BigDecimal margen = dinero(subtotal.multiply(margenPct).divide(CIEN, 6, HALF_UP));
        BigDecimal sinRedondeo = subtotal.add(margen);
        BigDecimal total = redondear(sinRedondeo, config.getRedondeo());

        List<LineaDesglose> lineas = armarLineas(producto, terminacion, precioBase, materiales, manoObra,
                costoTerminacion, cargoFijo, subtotal, total);

        return new ResultadoPresupuesto(unidad, medidaReal, medida, aplicoMinima, precioBase, materiales, manoObra,
                costoTerminacion, cargoFijo, subtotal, margenPct, margen, sinRedondeo, total, detalle, lineas);
    }

    /** Valida las medidas según la unidad del producto y que la terminación se pueda aplicar. */
    private void validar(Producto producto, Terminacion terminacion, BigDecimal ancho, BigDecimal alto, int cantidad) {
        List<ErrorCampo> errores = new ArrayList<>();
        UnidadMedida unidad = producto.getUnidadMedida();

        if (unidad == UnidadMedida.M2) {
            validarMedida(errores, "ancho", "El ancho", ancho);
            validarMedida(errores, "alto", "El alto", alto);
        } else if (unidad == UnidadMedida.METRO_LINEAL) {
            validarMedida(errores, "ancho", "El largo", ancho);
        }
        if (cantidad < 1 || cantidad > CANTIDAD_MAXIMA) {
            errores.add(new ErrorCampo("cantidad", "La cantidad debe estar entre 1 y " + CANTIDAD_MAXIMA));
        }
        if (terminacion != null && !terminacion.aplicaA(unidad)) {
            errores.add(new ErrorCampo("terminacionId", "Esa terminación no se puede cotizar para este trabajo"));
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
    }

    private void validarMedida(List<ErrorCampo> errores, String campo, String nombre, BigDecimal valor) {
        if (valor == null) {
            errores.add(new ErrorCampo(campo, nombre + " es obligatorio"));
        } else if (valor.signum() <= 0 || valor.compareTo(MEDIDA_MAXIMA) > 0) {
            errores.add(new ErrorCampo(campo, nombre + " tiene que ser mayor a 0 y hasta " + MEDIDA_MAXIMA + " metros"));
        }
    }

    /**
     * Arma los renglones que ve el cliente. El margen se reparte proporcionalmente entre ellos para
     * no mostrar la ganancia, y la diferencia de redondeo se suma al renglón más grande, así los
     * renglones siempre suman exactamente el total.
     */
    private List<LineaDesglose> armarLineas(Producto producto, Terminacion terminacion, BigDecimal precioBase,
                                            BigDecimal materiales, BigDecimal manoObra, BigDecimal costoTerminacion,
                                            BigDecimal cargoFijo, BigDecimal subtotal, BigDecimal total) {
        if (subtotal.signum() <= 0) {
            return List.of();
        }
        List<String> conceptos = new ArrayList<>();
        List<BigDecimal> montos = new ArrayList<>();
        agregar(conceptos, montos, "Trabajo (materiales y mano de obra)", precioBase);
        agregar(conceptos, montos, "Materiales", materiales);
        agregar(conceptos, montos, "Mano de obra", manoObra);
        agregar(conceptos, montos, terminacion == null ? "Terminación" : "Terminación: " + terminacion.getNombre(), costoTerminacion);
        agregar(conceptos, montos, "Cargo fijo", cargoFijo);

        BigDecimal factor = total.divide(subtotal, 10, HALF_UP);
        BigDecimal suma = ZERO;
        int indiceMayor = 0;
        for (int i = 0; i < montos.size(); i++) {
            BigDecimal conMargen = montos.get(i).multiply(factor).setScale(0, HALF_UP);
            montos.set(i, conMargen);
            suma = suma.add(conMargen);
            if (conMargen.compareTo(montos.get(indiceMayor)) > 0) {
                indiceMayor = i;
            }
        }
        montos.set(indiceMayor, montos.get(indiceMayor).add(total.subtract(suma)));

        List<LineaDesglose> lineas = new ArrayList<>();
        for (int i = 0; i < conceptos.size(); i++) {
            lineas.add(new LineaDesglose(conceptos.get(i), montos.get(i)));
        }
        return lineas;
    }

    private void agregar(List<String> conceptos, List<BigDecimal> montos, String concepto, BigDecimal monto) {
        if (monto.signum() > 0) {
            conceptos.add(concepto);
            montos.add(monto);
        }
    }

    /** Redondea al múltiplo indicado (100 = a la centena más cercana). 0 o menos = sin redondeo. */
    private BigDecimal redondear(BigDecimal valor, int multiplo) {
        if (multiplo <= 0) {
            return valor.setScale(2, HALF_UP);
        }
        BigDecimal m = BigDecimal.valueOf(multiplo);
        return valor.divide(m, 0, RoundingMode.HALF_UP).multiply(m);
    }

    private BigDecimal dinero(BigDecimal valor) {
        return valor.setScale(2, HALF_UP);
    }

    private BigDecimal valorONulo(BigDecimal valor) {
        return valor == null ? ZERO : valor;
    }
}

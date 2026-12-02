package com.herreria.presupuestos.dto;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** Lo que ve el cliente de su pedido. No incluye el snapshot interno (margen, costos). */
public record PedidoSeguimientoDto(String codigo, String productoNombre, String medidas, String terminacion,
                                   String zona, String descripcion, String clienteNombre, EstadoPedido estado,
                                   BigDecimal precioEstimado, BigDecimal precioFinal, LocalDateTime fechaCreacion,
                                   List<Long> fotoIds, boolean pdfDisponible) {

    public static PedidoSeguimientoDto desde(Pedido p, List<Long> fotoIds) {
        return new PedidoSeguimientoDto(p.getCodigoSeguimiento().toString(), p.getProductoNombre(), medidas(p),
                p.getTerminacionNombre(), p.getZona(), p.getDescripcion(), p.getClienteNombre(), p.getEstado(),
                p.getPrecioEstimado(), p.getPrecioFinal(), p.getFechaCreacion(), fotoIds, p.presupuestoEnviado());
    }

    /** Texto legible de las medidas: "2 × 1,5 m", "8 escalones"... */
    public static String medidas(Pedido p) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-AR"));
        nf.setMaximumFractionDigits(2);
        int cant = p.getCantidad().intValue();
        String texto = switch (p.getUnidadMedida()) {
            case M2 -> nf.format(p.getAncho()) + " × " + nf.format(p.getAlto()) + " m";
            case METRO_LINEAL -> nf.format(p.getAncho()) + " m";
            case ESCALON -> cant + (cant == 1 ? " escalón" : " escalones");
            case UNIDAD -> cant + (cant == 1 ? " unidad" : " unidades");
        };
        boolean porPieza = p.getUnidadMedida() == com.herreria.presupuestos.model.UnidadMedida.M2
                || p.getUnidadMedida() == com.herreria.presupuestos.model.UnidadMedida.METRO_LINEAL;
        return porPieza && cant > 1 ? texto + " (" + cant + " piezas)" : texto;
    }
}

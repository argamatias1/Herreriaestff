package com.herreria.presupuestos.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.dto.PedidoForm;
import com.herreria.presupuestos.model.FotoPedido;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.model.UnidadMedida;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private final EstimadoService estimadoService;
    private final ValidadorFotos validadorFotos;
    private final PedidoRepository pedidoRepository;
    private final ObjectMapper objectMapper;

    /**
     * Crea el pedido. El precio se RECALCULA en el servidor: nunca se confía en el estimado que
     * mostró el navegador. Se guarda una copia del cálculo (snapshot) para que un aumento de
     * precios posterior no cambie este presupuesto.
     */
    @Transactional
    public Pedido crear(PedidoForm form) {
        List<ErrorCampo> errores = new ArrayList<>();

        EstimadoCalculado calculo = null;
        try {
            calculo = estimadoService.calcular(form.getProductoId(), form.getTerminacionId(),
                    form.getAncho(), form.getAlto(), form.getCantidad());
        } catch (ValidacionException e) {
            errores.addAll(e.getErrores());
        }

        List<FotoPedido> fotos = List.of();
        try {
            fotos = validadorFotos.validarYConvertir(form.getFotos());
        } catch (ValidacionException e) {
            errores.addAll(e.getErrores());
        }

        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }

        var producto = calculo.producto();
        var resultado = calculo.resultado();
        UnidadMedida unidad = producto.getUnidadMedida();

        Pedido pedido = new Pedido();
        pedido.setProducto(producto);
        pedido.setProductoNombre(producto.getNombre());
        pedido.setUnidadMedida(unidad);
        pedido.setAncho(unidad == UnidadMedida.M2 || unidad == UnidadMedida.METRO_LINEAL ? form.getAncho() : null);
        pedido.setAlto(unidad == UnidadMedida.M2 ? form.getAlto() : null);
        pedido.setCantidad(BigDecimal.valueOf(form.getCantidad()));
        pedido.setTerminacionNombre(calculo.terminacion() == null ? null : calculo.terminacion().getNombre());
        pedido.setZona(vacioANulo(form.getZona()));
        pedido.setClienteNombre(form.getClienteNombre().trim());
        pedido.setClienteTelefono(form.getClienteTelefono().trim());
        pedido.setDescripcion(vacioANulo(form.getDescripcion()));
        pedido.setPrecioEstimado(resultado.total());
        pedido.setSnapshotDesglose(aJson(resultado));
        for (FotoPedido foto : fotos) {
            foto.setPedido(pedido);
            pedido.getFotos().add(foto);
        }
        return pedidoRepository.save(pedido);
    }

    private String aJson(Object valor) {
        try {
            return objectMapper.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el detalle del cálculo", e);
        }
    }

    private String vacioANulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}

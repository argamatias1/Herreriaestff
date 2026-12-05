package com.herreria.presupuestos.navegacion;

import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.PedidoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** "Mis pedidos": el dispositivo manda los códigos que guardó y recibe el estado actual, sin exponer nada interno. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MisPedidosApiTest {

    @Autowired MockMvc mvc;
    @Autowired PedidoRepository pedidos;

    Pedido viejo, nuevo;

    private Pedido crear(String producto, LocalDateTime fecha) {
        Pedido p = new Pedido();
        p.setProductoNombre(producto);
        p.setUnidadMedida(UnidadMedida.M2);
        p.setAncho(new BigDecimal("2"));
        p.setAlto(new BigDecimal("1.5"));
        p.setClienteNombre("Ana");
        p.setClienteTelefono("1155550000");
        p.setPrecioEstimado(new BigDecimal("100000"));
        p.setSnapshotDesglose("{\"margen\":20000,\"subtotal\":80000}");     // dato interno: no debe salir
        p.setFechaCreacion(fecha);
        return pedidos.save(p);
    }

    @BeforeEach
    void preparar() {
        viejo = crear("Portón corredizo", LocalDateTime.now().minusDays(3));
        nuevo = crear("Reja de ventana", LocalDateTime.now());
    }

    private String body(String... codigos) {
        return "{\"codigos\":[" + String.join(",", java.util.Arrays.stream(codigos).map(c -> "\"" + c + "\"").toList()) + "]}";
    }

    private String codigo(Pedido p) {
        return p.getCodigoSeguimiento().toString();
    }

    @Test
    void devuelveSoloLosPedidosExistentesLosMasNuevosPrimero() throws Exception {
        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body(codigo(viejo), java.util.UUID.randomUUID().toString(), "basura", codigo(nuevo))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].productoNombre").value("Reja de ventana"))
                .andExpect(jsonPath("$[1].productoNombre").value("Portón corredizo"))
                .andExpect(jsonPath("$[0].estado").value("NUEVO"))
                .andExpect(jsonPath("$[0].medidas").value("2 × 1,5 m"))
                .andExpect(jsonPath("$[0].precio").value(100000));
    }

    @Test
    void noExponeDatosInternosNiDelCliente() throws Exception {
        String json = mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body(codigo(nuevo)))).andReturn().getResponse().getContentAsString();

        assertThat(json).doesNotContain("margen").doesNotContain("subtotal").doesNotContain("snapshot")
                .doesNotContain("1155550000").doesNotContain("clienteTelefono").doesNotContain("Ana");
    }

    @Test
    void elPrecioFinalSoloSeMuestraCuandoElPresupuestoYaSeEnvio() throws Exception {
        nuevo.setPrecioFinal(new BigDecimal("150000"));        // cargado pero NO enviado
        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(codigo(nuevo))))
                .andExpect(jsonPath("$[0].precio").value(100000))
                .andExpect(jsonPath("$[0].esPrecioFinal").value(false))
                .andExpect(jsonPath("$[0].presupuestoListo").value(false));

        nuevo.setEstado(EstadoPedido.PRESUPUESTADO);           // ahora sí se lo enviaron
        nuevo.setFechaPresupuesto(LocalDateTime.now());
        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(codigo(nuevo))))
                .andExpect(jsonPath("$[0].precio").value(150000))
                .andExpect(jsonPath("$[0].esPrecioFinal").value(true))
                .andExpect(jsonPath("$[0].presupuestoListo").value(true));
    }

    @Test
    void sinCodigosOConUnCuerpoVacioDevuelveListaVacia() throws Exception {
        for (String cuerpo : new String[]{"{\"codigos\":[]}", "{}", "{\"codigos\":null}"}) {
            mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        }
    }

    @Test
    void limitaLaCantidadDeCodigosPorConsulta() throws Exception {
        String[] muchos = new String[200];
        for (int i = 0; i < muchos.length; i++) muchos[i] = java.util.UUID.randomUUID().toString();
        muchos[0] = codigo(nuevo);

        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(muchos)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void elIdNumericoDelPedidoNoSirveComoCodigo() throws Exception {
        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(String.valueOf(nuevo.getId()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void exigeElTokenCsrfYNoNecesitaSesion() throws Exception {
        mvc.perform(post("/api/mis-pedidos").contentType(MediaType.APPLICATION_JSON).content(body(codigo(nuevo))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body(codigo(nuevo))))
                .andExpect(status().isOk());       // el comprador no inicia sesión
    }

    @Test
    void unJsonRotoDaErrorDeCliente() throws Exception {
        mvc.perform(post("/api/mis-pedidos").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().is4xxClientError());
    }
}

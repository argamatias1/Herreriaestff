package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Recorre el flujo completo del cliente: pedir → confirmación → seguimiento. */
@SpringBootTest
@AutoConfigureMockMvc
class PedidoFlujoTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @Autowired MockMvc mvc;
    @Autowired PedidoRepository pedidos;
    @Autowired ProductoRepository productos;

    private Long idProducto(String nombre) {
        return productos.findAll().stream().filter(p -> p.getNombre().equals(nombre)).findFirst().orElseThrow().getId();
    }

    private MockMultipartHttpServletRequestBuilder pedidoValido() {
        return (MockMultipartHttpServletRequestBuilder) multipart("/pedir").with(csrf())
                .param("productoId", idProducto("Portón corredizo").toString())
                .param("ancho", "2").param("alto", "3").param("cantidad", "1")
                .param("clienteNombre", "Juan Pérez").param("clienteTelefono", "11 5555-1234")
                .param("zona", "Morón").param("descripcion", "Portón para el garaje");
    }

    @Test
    void formularioMuestraLosTrabajosDelCatalogo() throws Exception {
        mvc.perform(get("/pedir?producto=" + idProducto("Reja de ventana")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reja de ventana")))
                .andExpect(content().string(containsString("Pintura epoxi")))   // terminaciones llegan al JS
                .andExpect(content().string(containsString("Estimado")));
    }

    @Test
    @Transactional
    void creaElPedidoRecalculaElPrecioYGuardaElSnapshot() throws Exception {
        MvcResult res = mvc.perform(pedidoValido().file(new MockMultipartFile("fotos", "garaje.png", "image/png", PNG)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/pedido/enviado/*"))
                .andReturn();

        String codigo = res.getResponse().getRedirectedUrl().substring("/pedido/enviado/".length());
        Pedido p = pedidos.findByCodigoSeguimiento(UUID.fromString(codigo)).orElseThrow();

        assertThat(p.getEstado()).isEqualTo(EstadoPedido.NUEVO);
        assertThat(p.getPrecioEstimado()).isEqualByComparingTo("1476000");
        assertThat(p.getProductoNombre()).isEqualTo("Portón corredizo");
        assertThat(p.getSnapshotDesglose()).contains("\"total\"").contains("\"margenPct\"");
        assertThat(p.getFotos()).hasSize(1);
        assertThat(p.getFotos().get(0).getContentType()).isEqualTo("image/png");

        mvc.perform(get("/pedido/enviado/" + codigo))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/seguimiento/" + codigo)))
                .andExpect(content().string(containsString("wa.me")))
                .andExpect(header().string("X-Robots-Tag", containsString("noindex")));

        mvc.perform(get("/seguimiento/" + codigo))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Portón corredizo")))
                .andExpect(content().string(containsString("1.476.000")))
                .andExpect(content().string(containsString("2 × 3 m")));
    }

    @Test
    @Transactional
    void laFotoSoloSeEntregaConSuPropioCodigo() throws Exception {
        mvc.perform(pedidoValido().file(new MockMultipartFile("fotos", "a.png", "image/png", PNG)));
        mvc.perform(pedidoValido().file(new MockMultipartFile("fotos", "b.png", "image/png", PNG)));
        var ordenados = pedidos.findAllByOrderByFechaCreacionDesc();
        Pedido a = ordenados.get(1), b = ordenados.get(0);
        Long fotoDeA = a.getFotos().get(0).getId();

        mvc.perform(get("/seguimiento/" + a.getCodigoSeguimiento() + "/foto/" + fotoDeA))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
        // el código de otro cliente NO sirve para ver la foto
        mvc.perform(get("/seguimiento/" + b.getCodigoSeguimiento() + "/foto/" + fotoDeA))
                .andExpect(status().isNotFound());
    }

    @Test
    void sinNombreNiTelefonoVuelveAlFormularioConErroresEnEspanol() throws Exception {
        long antes = pedidos.count();
        mvc.perform(multipart("/pedir").with(csrf()).param("productoId", idProducto("Portón corredizo").toString())
                        .param("ancho", "2").param("alto", "3").param("cantidad", "1"))
                .andExpect(status().isOk())
                .andExpect(view().name("pedir"))
                .andExpect(content().string(containsString("Ingresá tu nombre")))
                .andExpect(content().string(containsString("Ingresá tu teléfono")));
        assertThat(pedidos.count()).isEqualTo(antes);
    }

    @Test
    void medidasInvalidasSeMuestranEnElCampoCorrespondiente() throws Exception {
        long antes = pedidos.count();
        mvc.perform(multipart("/pedir").with(csrf()).param("productoId", idProducto("Portón corredizo").toString())
                        .param("ancho", "0").param("alto", "3").param("cantidad", "1")
                        .param("clienteNombre", "Ana").param("clienteTelefono", "1155551234"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("El ancho tiene que ser mayor a 0")));
        assertThat(pedidos.count()).isEqualTo(antes);
    }

    @Test
    void unArchivoQueNoEsImagenNoCreaElPedido() throws Exception {
        long antes = pedidos.count();
        mvc.perform(pedidoValido().file(new MockMultipartFile("fotos", "x.png", "image/png", "no soy una imagen".getBytes())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("no es una imagen válida")));
        assertThat(pedidos.count()).isEqualTo(antes);
    }

    @Test
    void numeroInvalidoNoRompeElFormulario() throws Exception {
        mvc.perform(multipart("/pedir").with(csrf()).param("productoId", idProducto("Portón corredizo").toString())
                        .param("ancho", "abc").param("alto", "3")
                        .param("clienteNombre", "Ana").param("clienteTelefono", "1155551234"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ingresá un número válido")));
    }

    @Test
    void codigoInexistenteOMalFormadoDevuelve404() throws Exception {
        mvc.perform(get("/seguimiento/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/seguimiento/no-es-un-uuid")).andExpect(status().isNotFound());
        mvc.perform(get("/pedido/enviado/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }
}

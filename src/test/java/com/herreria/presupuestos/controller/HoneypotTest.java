package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Trampa para bots en el formulario de pedido. */
@SpringBootTest
@AutoConfigureMockMvc
class HoneypotTest {

    @Autowired MockMvc mvc;
    @Autowired PedidoRepository pedidos;
    @Autowired ProductoRepository productos;

    private MockHttpServletRequestBuilder pedidoValido() {
        Long producto = productos.findAll().stream().filter(p -> p.getNombre().equals("Portón corredizo")).findFirst().orElseThrow().getId();
        return multipart("/pedir").with(csrf())
                .param("productoId", producto.toString()).param("ancho", "2").param("alto", "3").param("cantidad", "1")
                .param("clienteNombre", "Juan Pérez").param("clienteTelefono", "11 5555-1234");
    }

    @Test
    void elFormularioTraeElCampoTrampaEscondidoYFueraDelTabulador() throws Exception {
        mvc.perform(get("/pedir"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"sitioWeb\"")))
                .andExpect(content().string(containsString("tabindex=\"-1\"")))
                .andExpect(content().string(containsString("autocomplete=\"off\"")))
                .andExpect(content().string(containsString("class=\"trampa\" aria-hidden=\"true\"")));
    }

    @Test
    void unPedidoNormalSinCompletarLaTrampaSeGuarda() throws Exception {
        long antes = pedidos.count();

        mvc.perform(pedidoValido().param("sitioWeb", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/pedido/enviado/*"));

        assertThat(pedidos.count()).isEqualTo(antes + 1);
    }

    @Test
    void siSeCompletaLaTrampaNoSeCreaElPedido() throws Exception {
        long antes = pedidos.count();

        mvc.perform(pedidoValido().param("sitioWeb", "http://spam.example.com"))
                .andExpect(status().isOk())
                .andExpect(view().name("pedir"))
                .andExpect(content().string(containsString("No pudimos procesar tu pedido")));

        assertThat(pedidos.count()).isEqualTo(antes);
    }

    @Test
    void unaPersonaQueSeEquivocoPuedeReintentarSinPerderLosDatosYElCampoVuelveVacio() throws Exception {
        String html = mvc.perform(pedidoValido().param("sitioWeb", "autocompletado raro"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("value=\"Juan P").contains("11 5555-1234");               // sus datos siguen en el formulario
        assertThat(html).doesNotContain("autocompletado raro");                          // y la trampa no se vuelve a rellenar
        assertThat(html).contains("id=\"sitioWeb\" name=\"sitioWeb\" tabindex=\"-1\" autocomplete=\"off\" value=\"\"");
    }

    @Test
    void laTrampaTieneQueGanarAunqueElRestoDelFormularioTengaErrores() throws Exception {
        long antes = pedidos.count();

        mvc.perform(multipart("/pedir").with(csrf()).param("sitioWeb", "spam"))      // sin ningún dato válido
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No pudimos procesar tu pedido")));

        assertThat(pedidos.count()).isEqualTo(antes);
    }

    @Test
    void elCampoTrampaNoApareceEnElMensajeDeExitoNiEnLaConfirmacion() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(not(containsString("sitioWeb"))));
    }
}

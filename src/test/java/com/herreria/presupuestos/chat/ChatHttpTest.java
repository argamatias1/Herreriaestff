package com.herreria.presupuestos.chat;

import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.service.ChatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChatHttpTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @Autowired MockMvc mvc;
    @Autowired PedidoRepository pedidos;
    @Autowired ChatService chat;

    Pedido mio, ajeno;

    private Pedido crear(String nombre) {
        Pedido p = new Pedido();
        p.setProductoNombre("Reja de ventana");
        p.setUnidadMedida(UnidadMedida.M2);
        p.setAncho(new BigDecimal("2"));
        p.setAlto(new BigDecimal("1"));
        p.setClienteNombre(nombre);
        p.setClienteTelefono("1155550000");
        p.setPrecioEstimado(new BigDecimal("100000"));
        return pedidos.save(p);
    }

    @BeforeEach
    void preparar() {
        mio = crear("Ana");
        ajeno = crear("Beto");
    }

    private String codigo(Pedido p) {
        return p.getCodigoSeguimiento().toString();
    }

    // ---------------------------------------------------------------- página del cliente

    @Test
    void laPaginaDeSeguimientoTraeElChatConLasRespuestasRapidasYElWebSocket() throws Exception {
        mvc.perform(get("/seguimiento/" + codigo(mio)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"chat\"")))
                .andExpect(content().string(containsString("data-modo=\"cliente\"")))
                .andExpect(content().string(containsString("data-codigo=\"" + codigo(mio) + "\"")))
                .andExpect(content().string(containsString("¿Cuánto tarda?")))
                .andExpect(content().string(containsString("¿Se puede pagar en cuotas?")))
                .andExpect(content().string(containsString("Pedido")))
                .andExpect(content().string(containsString("Presupuesto")))
                .andExpect(content().string(containsString("name=\"ws-path\"")))
                .andExpect(content().string(containsString("/js/vendor/stomp.umd.min.js")))
                .andExpect(content().string(containsString("name=\"csrf-token\"")))
                .andExpect(content().string(containsString("wa.me/5491155550000")));     // botón de WhatsApp al herrero
    }

    @Test
    void lasPaginasPublicasNoCarganElCienteWebSocket() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(not(containsString("stomp.umd.min.js"))));
    }

    // ---------------------------------------------------------------- historial

    @Test
    void elClienteLeeSoloElHistorialDeSuCodigo() throws Exception {
        chat.enviarTexto(codigo(mio), AutorMensaje.CLIENTE, "Hola");
        chat.enviarTexto(codigo(ajeno), AutorMensaje.CLIENTE, "Secreto del otro");

        mvc.perform(get("/seguimiento/" + codigo(mio) + "/chat/mensajes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].texto").value("Hola"))
                .andExpect(jsonPath("$[0].autor").value("CLIENTE"))
                .andExpect(jsonPath("$[0].estadoPedido").value("NUEVO"));
    }

    @Test
    void conUnCodigoInexistenteNoSeVeNada() throws Exception {
        mvc.perform(get("/seguimiento/" + java.util.UUID.randomUUID() + "/chat/mensajes")).andExpect(status().isNotFound());
        mvc.perform(get("/seguimiento/basura/chat/mensajes")).andExpect(status().isNotFound());
        // el id numérico del pedido NO sirve como llave
        mvc.perform(get("/seguimiento/" + mio.getId() + "/chat/mensajes")).andExpect(status().isNotFound());
    }

    @Test
    void elParametroDespuesDevuelveSoloLoNuevo() throws Exception {
        var primero = chat.enviarTexto(codigo(mio), AutorMensaje.CLIENTE, "uno");
        chat.enviarTexto(codigo(mio), AutorMensaje.HERRERO, "dos");

        mvc.perform(get("/seguimiento/" + codigo(mio) + "/chat/mensajes").param("despues", primero.id().toString()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].texto").value("dos"));
    }

    // ---------------------------------------------------------------- fotos

    @Test
    void elClienteEnviaUnaFotoYSoloEseChatPuedeVerla() throws Exception {
        String json = mvc.perform(multipart("/seguimiento/" + codigo(mio) + "/chat/foto")
                        .file(new MockMultipartFile("foto", "reja.png", "image/png", PNG)).param("texto", "Así está").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tieneFoto").value(true))
                .andExpect(jsonPath("$.autor").value("CLIENTE"))
                .andReturn().getResponse().getContentAsString();
        String id = json.replaceAll(".*\"id\":(\\d+).*", "$1");

        mvc.perform(get("/seguimiento/" + codigo(mio) + "/chat/foto/" + id))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        // con el código de OTRO pedido no se puede pedir esa foto
        mvc.perform(get("/seguimiento/" + codigo(ajeno) + "/chat/foto/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void rechazaFotosInvalidasYExigeCsrf() throws Exception {
        mvc.perform(multipart("/seguimiento/" + codigo(mio) + "/chat/foto")
                        .file(new MockMultipartFile("foto", "x.png", "image/png", "texto".getBytes())).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("no es una imagen válida")));
        mvc.perform(multipart("/seguimiento/" + codigo(mio) + "/chat/foto")
                        .file(new MockMultipartFile("foto", "a.png", "image/png", PNG)))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- aceptar presupuesto

    @Test
    void elClienteAceptaElPresupuestoDesdeElChat() throws Exception {
        mio.setPrecioFinal(new BigDecimal("190000"));
        chat.enviarPresupuesto(mio.getId(), "Incluye colocación");

        mvc.perform(post("/seguimiento/" + codigo(mio) + "/chat/aceptar").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("SISTEMA"))
                .andExpect(jsonPath("$.estadoPedido").value("ACEPTADO"));
        assertThat(pedidos.findById(mio.getId()).orElseThrow().getEstado()).isEqualTo(EstadoPedido.ACEPTADO);

        // la tarjeta del chat trae el monto y se ve en el historial
        mvc.perform(get("/seguimiento/" + codigo(mio) + "/chat/mensajes"))
                .andExpect(jsonPath("$[0].tipo").value("PRESUPUESTO"))
                .andExpect(jsonPath("$[0].monto").value(190000.0));
    }

    @Test
    void noSePuedeAceptarSinPresupuestoNiConElCodigoDeOtro() throws Exception {
        mvc.perform(post("/seguimiento/" + codigo(mio) + "/chat/aceptar").with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("ya no está disponible")));

        ajeno.setPrecioFinal(new BigDecimal("1"));
        chat.enviarPresupuesto(ajeno.getId(), null);
        mvc.perform(post("/seguimiento/" + codigo(mio) + "/chat/aceptar").with(csrf())).andExpect(status().isBadRequest());
        assertThat(pedidos.findById(ajeno.getId()).orElseThrow().getEstado()).isEqualTo(EstadoPedido.PRESUPUESTADO);   // el otro no se tocó
    }

    // ---------------------------------------------------------------- panel

    @Test
    void elChatDelPanelExigeSesionDeHerrero() throws Exception {
        mvc.perform(get("/panel/pedidos/" + mio.getId() + "/chat/mensajes")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/panel/pedidos/" + mio.getId() + "/chat/leer").with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(multipart("/panel/pedidos/" + mio.getId() + "/chat/foto")
                .file(new MockMultipartFile("foto", "a.png", "image/png", PNG)).with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elHerreroVeElChatEnElDetalleYMarcaLosMensajesComoLeidos() throws Exception {
        chat.enviarTexto(codigo(mio), AutorMensaje.CLIENTE, "¿Cuándo vienen?");

        // indicador en la lista y en el menú
        mvc.perform(get("/panel/pedidos"))
                .andExpect(content().string(containsString("1 sin leer")))
                .andExpect(content().string(containsString("data-badge-pedidos")));
        mvc.perform(get("/panel/pedidos/" + mio.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-modo=\"herrero\"")))
                .andExpect(content().string(not(containsString("data-rapida"))));    // las respuestas rápidas son del cliente

        mvc.perform(get("/panel/pedidos/" + mio.getId() + "/chat/mensajes")).andExpect(jsonPath("$[0].texto").value("¿Cuándo vienen?"));
        mvc.perform(post("/panel/pedidos/" + mio.getId() + "/chat/leer").with(csrf())).andExpect(status().isOk());

        assertThat(chat.noLeidosPorPedido()).doesNotContainKey(mio.getId());
        mvc.perform(get("/panel/pedidos")).andExpect(content().string(not(containsString("1 sin leer"))));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elHerreroEnviaUnaFotoAlCliente() throws Exception {
        mvc.perform(multipart("/panel/pedidos/" + mio.getId() + "/chat/foto")
                        .file(new MockMultipartFile("foto", "modelo.png", "image/png", PNG)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autor").value("HERRERO"))
                .andExpect(jsonPath("$.tieneFoto").value(true));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elHerreroEnviaElPresupuestoDesdeElDetalle() throws Exception {
        mvc.perform(post("/panel/pedidos/" + mio.getId() + "/presupuesto").with(csrf()))
                .andExpect(flash().attribute("aviso", containsString("precio final")));

        mvc.perform(post("/panel/pedidos/" + mio.getId() + "/precio").with(csrf()).param("precioFinal", "190000"));
        mvc.perform(post("/panel/pedidos/" + mio.getId() + "/presupuesto").with(csrf()).param("nota", "Válido 15 días"))
                .andExpect(flash().attribute("ok", containsString("Presupuesto enviado")));

        mvc.perform(get("/seguimiento/" + codigo(mio) + "/chat/mensajes"))
                .andExpect(jsonPath("$[0].tipo").value("PRESUPUESTO"))
                .andExpect(jsonPath("$[0].texto").value("Válido 15 días"))
                .andExpect(jsonPath("$[0].estadoPedido").value("PRESUPUESTADO"));
        mvc.perform(get("/panel/pedidos/" + mio.getId()))
                .andExpect(content().string(containsString("Reenviar presupuesto al chat")));
    }
}

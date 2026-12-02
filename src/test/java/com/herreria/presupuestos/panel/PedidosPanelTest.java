package com.herreria.presupuestos.panel;

import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "HERRERO")
@Transactional
class PedidosPanelTest {

    @Autowired MockMvc mvc;
    @Autowired PedidoRepository pedidos;
    @Autowired ProductoRepository productos;

    Pedido pedido;

    @BeforeEach
    void crearPedido() {
        pedido = new Pedido();
        pedido.setProducto(productos.findAll().get(0));
        pedido.setProductoNombre("Reja de ventana");
        pedido.setUnidadMedida(UnidadMedida.M2);
        pedido.setAncho(new BigDecimal("2"));
        pedido.setAlto(new BigDecimal("1.5"));
        pedido.setClienteNombre("María Gómez");
        pedido.setClienteTelefono("11 5555-4321");
        pedido.setZona("Ituzaingó");
        pedido.setPrecioEstimado(new BigDecimal("188200"));
        pedido.setSnapshotDesglose("{\"unidad\":\"M2\",\"medidaCobrada\":3,\"aplicoMedidaMinima\":false,\"precioBase\":0,\"materiales\":24825.00,"
                + "\"manoObra\":114000.00,\"terminacion\":18000.00,\"cargoFijo\":0,\"subtotal\":156825.00,\"margenPct\":20,"
                + "\"margen\":31365.00,\"totalSinRedondeo\":188190.00,\"total\":188200,\"detalleMateriales\":[],\"lineas\":[]}");
        pedido = pedidos.save(pedido);
    }

    @Test
    void laListaMuestraElPedidoConSusContadores() throws Exception {
        mvc.perform(get("/panel/pedidos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("María Gómez")))
                .andExpect(content().string(containsString("Ituzaingó")))
                .andExpect(content().string(containsString("$ 188.200")))
                .andExpect(content().string(containsString("Nuevos")));
    }

    @Test
    void filtraPorEstado() throws Exception {
        mvc.perform(get("/panel/pedidos").param("estado", "ACEPTADO"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("María Gómez"))));
        mvc.perform(get("/panel/pedidos").param("estado", "NUEVO"))
                .andExpect(content().string(containsString("María Gómez")));
    }

    @Test
    void elDetalleMuestraDatosYElDesgloseInterno() throws Exception {
        mvc.perform(get("/panel/pedidos/" + pedido.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("11 5555-4321")))
                .andExpect(content().string(containsString("wa.me/1155554321")))
                .andExpect(content().string(containsString("Margen (20 %)")))
                .andExpect(content().string(containsString("$ 31.365")));
    }

    @Test
    void noSePuedePresupuestarSinPrecioFinal() throws Exception {
        mvc.perform(post("/panel/pedidos/" + pedido.getId() + "/estado").with(csrf()).param("estado", "PRESUPUESTADO"))
                .andExpect(flash().attribute("aviso", containsString("precio final")));
        assertThat(pedidos.findById(pedido.getId()).orElseThrow().getEstado()).isEqualTo(EstadoPedido.NUEVO);
    }

    @Test
    void conPrecioFinalSePuedePresupuestarYQuedaLaFecha() throws Exception {
        mvc.perform(post("/panel/pedidos/" + pedido.getId() + "/precio").with(csrf()).param("precioFinal", "190000"))
                .andExpect(flash().attribute("ok", "Precio final guardado"));
        mvc.perform(post("/panel/pedidos/" + pedido.getId() + "/estado").with(csrf()).param("estado", "PRESUPUESTADO"))
                .andExpect(flash().attribute("ok", containsString("Presupuestado")));

        Pedido p = pedidos.findById(pedido.getId()).orElseThrow();
        assertThat(p.getEstado()).isEqualTo(EstadoPedido.PRESUPUESTADO);
        assertThat(p.getPrecioFinal()).isEqualByComparingTo("190000");
        assertThat(p.getFechaPresupuesto()).isNotNull();
    }

    @Test
    void rechazaPreciosInvalidos() throws Exception {
        mvc.perform(post("/panel/pedidos/" + pedido.getId() + "/precio").with(csrf()).param("precioFinal", "-5"))
                .andExpect(flash().attribute("aviso", containsString("precio válido")));
        mvc.perform(post("/panel/pedidos/" + pedido.getId() + "/precio").with(csrf()))
                .andExpect(flash().attribute("aviso", containsString("precio válido")));
        assertThat(pedidos.findById(pedido.getId()).orElseThrow().getPrecioFinal()).isNull();
    }

    @Test
    void pedidoInexistenteDa404() throws Exception {
        mvc.perform(get("/panel/pedidos/999999")).andExpect(status().isNotFound());
    }
}

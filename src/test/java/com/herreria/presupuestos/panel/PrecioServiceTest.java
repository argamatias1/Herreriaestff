package com.herreria.presupuestos.panel;

import com.herreria.presupuestos.dto.AumentoForm;
import com.herreria.presupuestos.dto.CambioPrecio;
import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.*;
import com.herreria.presupuestos.service.PrecioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PrecioServiceTest {

    @Autowired PrecioService precios;
    @Autowired MaterialRepository materiales;
    @Autowired TerminacionRepository terminaciones;
    @Autowired ProductoRepository productos;
    @Autowired HistorialPrecioRepository historial;
    @Autowired PedidoRepository pedidos;
    @Autowired MockMvc mvc;

    private Material material(String n) {
        return materiales.findAll().stream().filter(m -> m.getNombre().equals(n)).findFirst().orElseThrow();
    }

    private AumentoForm form(String pct, List<Long> ids, boolean term, boolean prod) {
        AumentoForm f = new AumentoForm();
        f.setPorcentaje(new BigDecimal(pct));
        f.setMaterialIds(ids);
        f.setIncluirTerminaciones(term);
        f.setIncluirProductos(prod);
        return f;
    }

    @Test
    void laVistaPreviaCalculaPeroNoCambiaNada() {
        Material cano = material("Caño 20x20");
        long hist = historial.count();

        List<CambioPrecio> cambios = precios.vistaPrevia(form("10", List.of(cano.getId()), false, false));

        assertThat(cambios).hasSize(1);
        assertThat(cambios.get(0).anterior()).isEqualByComparingTo("9500");
        assertThat(cambios.get(0).nuevo()).isEqualByComparingTo("10450");
        assertThat(materiales.findById(cano.getId()).orElseThrow().getPrecio()).isEqualByComparingTo("9500");
        assertThat(historial.count()).isEqualTo(hist);
    }

    @Test
    void aplicaElAumentoSoloALosMaterialesElegidos() {
        Material elegido = material("Caño 20x20");
        Material noElegido = material("Caño 40x40");

        int cantidad = precios.aplicar(form("10", List.of(elegido.getId()), false, false));

        assertThat(cantidad).isEqualTo(1);
        assertThat(materiales.findById(elegido.getId()).orElseThrow().getPrecio()).isEqualByComparingTo("10450");
        assertThat(materiales.findById(noElegido.getId()).orElseThrow().getPrecio()).isEqualByComparingTo("21000");
        assertThat(materiales.findById(elegido.getId()).orElseThrow().isDesactualizado()).isFalse();
    }

    @Test
    void aumentaMaterialesTerminacionesPorM2YProductosYRegistraCadaCambio() {
        List<Long> todos = materiales.findAll().stream().map(Material::getId).toList();
        Producto porton = productos.findAll().stream().filter(p -> p.getNombre().equals("Portón corredizo")).findFirst().orElseThrow();
        Terminacion pintura = terminaciones.findAll().stream().filter(t -> t.getNombre().equals("Pintura sintética")).findFirst().orElseThrow();
        Terminacion galvanizado = terminaciones.findAll().stream().filter(t -> t.getNombre().equals("Galvanizado")).findFirst().orElseThrow();
        long hist = historial.count();

        int cantidad = precios.aplicar(form("20", todos, true, true));

        assertThat(historial.count()).isEqualTo(hist + cantidad);
        // portón: 185.000 → 222.000; cargo fijo 120.000 → 144.000
        assertThat(productos.findById(porton.getId()).orElseThrow().getPrecioUnitario()).isEqualByComparingTo("222000");
        assertThat(productos.findById(porton.getId()).orElseThrow().getCargoFijo()).isEqualByComparingTo("144000");
        assertThat(terminaciones.findById(pintura.getId()).orElseThrow().getValor()).isEqualByComparingTo("7200");
        // un porcentaje NO es un precio: no se toca
        assertThat(terminaciones.findById(galvanizado.getId()).orElseThrow().getValor()).isEqualByComparingTo("25");
        assertThat(historial.findTop200ByOrderByFechaDescIdDesc()).allMatch(h -> h.getMotivo().equals("Aumento masivo 20 %"));
    }

    @Test
    void losPedidosViejosConservanSuPrecio() {
        Pedido p = new Pedido();
        p.setProductoNombre("Portón corredizo");
        p.setUnidadMedida(UnidadMedida.M2);
        p.setClienteNombre("Cliente");
        p.setClienteTelefono("1155550000");
        p.setPrecioEstimado(new BigDecimal("1476000"));
        p.setSnapshotDesglose("{\"total\":1476000}");
        p = pedidos.save(p);

        precios.aplicar(form("50", materiales.findAll().stream().map(Material::getId).toList(), true, true));

        assertThat(pedidos.findById(p.getId()).orElseThrow().getPrecioEstimado()).isEqualByComparingTo("1476000");
        assertThat(pedidos.findById(p.getId()).orElseThrow().getSnapshotDesglose()).isEqualTo("{\"total\":1476000}");
    }

    @Test
    void noAumentaPreciosEnCeroOSinCargar() {
        // la reja es "por materiales": no tiene precio unitario cargado, y su cargo fijo es 0
        Producto reja = productos.findAll().stream().filter(p -> p.getNombre().equals("Reja de ventana")).findFirst().orElseThrow();

        precios.aplicar(form("10", List.of(), false, true));

        Producto despues = productos.findById(reja.getId()).orElseThrow();
        assertThat(despues.getPrecioUnitario()).isNull();
        assertThat(despues.getCargoFijo()).isEqualByComparingTo("0");
        assertThat(despues.getManoObraUnitaria()).isEqualByComparingTo("41800");   // 38.000 + 10 %
    }

    // --------- flujo web: vista previa → confirmación → aplicar

    @Test
    @WithMockUser(roles = "HERRERO")
    void elFlujoWebPideConfirmacionAntesDeAplicar() throws Exception {
        Material cano = material("Caño 20x20");

        mvc.perform(post("/panel/precios/vista-previa").with(csrf())
                        .param("porcentaje", "10").param("materialIds", cano.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Confirmar aumento de 10,0 %")))
                .andExpect(content().string(containsString("$ 9.500")))
                .andExpect(content().string(containsString("$ 10.450")));
        assertThat(materiales.findById(cano.getId()).orElseThrow().getPrecio()).isEqualByComparingTo("9500");   // todavía no cambió

        mvc.perform(post("/panel/precios/aplicar").with(csrf())
                        .param("porcentaje", "10").param("materialIds", cano.getId().toString()))
                .andExpect(redirectedUrl("/panel/precios/historial"))
                .andExpect(flash().attribute("ok", containsString("1 precios")));
        assertThat(materiales.findById(cano.getId()).orElseThrow().getPrecio()).isEqualByComparingTo("10450");

        mvc.perform(get("/panel/precios/historial")).andExpect(content().string(containsString("Aumento masivo 10 %")));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void validaElPorcentaje() throws Exception {
        mvc.perform(post("/panel/precios/vista-previa").with(csrf()).param("porcentaje", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("al menos 0,1 %")));
        mvc.perform(post("/panel/precios/vista-previa").with(csrf()).param("porcentaje", "500"))
                .andExpect(content().string(containsString("no puede superar 100 %")));
        mvc.perform(post("/panel/precios/aplicar").with(csrf()).param("porcentaje", ""))
                .andExpect(content().string(containsString("Ingresá el porcentaje")));
    }
}

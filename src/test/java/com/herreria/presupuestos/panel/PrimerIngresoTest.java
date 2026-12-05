package com.herreria.presupuestos.panel;

import com.herreria.presupuestos.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Simula producción: base vacía (perfil "vacio", sin datos de ejemplo) y un herrero que entra por primera vez.
 * Usa su propia base en memoria para no mezclarse con los otros tests.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:vacio;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles({"dev", "vacio"})
@AutoConfigureMockMvc
@WithMockUser(roles = "HERRERO")
@Transactional   // cada test deja la base como la encontró
class PrimerIngresoTest {

    @Autowired MockMvc mvc;
    @Autowired ProductoRepository productos;
    @Autowired MaterialRepository materiales;
    @Autowired TerminacionRepository terminaciones;
    @Autowired HerreriaRepository herreria;

    @Test
    void laBaseArrancaVaciaYElClienteVeElMensajeDeCatalogoEnPreparacion() throws Exception {
        assertThat(productos.count()).isZero();
        assertThat(herreria.count()).isZero();

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Estamos preparando el catálogo")));
        mvc.perform(get("/pedir")).andExpect(redirectedUrl("/"));
    }

    @Test
    void elPanelGuiaPasoAPasoHastaCompletarLaConfiguracion() throws Exception {
        // Paso 1: negocio
        mvc.perform(get("/panel")).andExpect(redirectedUrl("/panel/negocio"));
        mvc.perform(get("/panel/negocio")).andExpect(status().isOk())
                .andExpect(content().string(containsString("paso 1 de 4")));
        mvc.perform(post("/panel/negocio").with(csrf())
                        .param("nombre", "Herrería Test").param("telefonoWhatsapp", "54 9 11 5555-0000")
                        .param("diasValidezPresupuesto", "10").param("margenGananciaPct", "25").param("redondeo", "100"))
                .andExpect(redirectedUrl("/panel/negocio"));

        // Paso 2: materiales
        mvc.perform(get("/panel")).andExpect(redirectedUrl("/panel/materiales"));
        mvc.perform(post("/panel/materiales").with(csrf())
                        .param("nombre", "Caño 20x20").param("unidadCompra", "BARRA")
                        .param("contenidoUnidadCompra", "6").param("precio", "9500"))
                .andExpect(redirectedUrl("/panel/materiales"));

        // Paso 3: terminaciones
        mvc.perform(get("/panel")).andExpect(redirectedUrl("/panel/terminaciones"));
        mvc.perform(post("/panel/terminaciones").with(csrf())
                        .param("nombre", "Antióxido").param("tipoPrecio", "POR_M2").param("valor", "2500").param("activa", "true"))
                .andExpect(redirectedUrl("/panel/terminaciones"));

        // Paso 4: productos
        mvc.perform(get("/panel")).andExpect(redirectedUrl("/panel/productos"));
        mvc.perform(post("/panel/productos").with(csrf())
                        .param("nombre", "Reja simple").param("modoCalculo", "SIMPLE").param("unidadMedida", "M2")
                        .param("precioUnitario", "50000").param("medidaMinima", "1").param("cargoFijo", "0")
                        .param("activo", "true"))
                .andExpect(status().is3xxRedirection());

        // Completo: ya no redirige a configuración y la barra de pasos desaparece
        mvc.perform(get("/panel")).andExpect(redirectedUrl("/panel/resumen"));
        mvc.perform(get("/panel/pedidos")).andExpect(content().string(org.hamcrest.Matchers.not(containsString("Primer ingreso"))));

        // El catálogo del cliente ahora se arma solo con lo que cargó el herrero
        mvc.perform(get("/")).andExpect(content().string(containsString("Reja simple")))
                .andExpect(content().string(containsString("Herrería Test")));
        assertThat(materiales.count()).isEqualTo(1);
        assertThat(terminaciones.count()).isEqualTo(1);
    }
}

package com.herreria.presupuestos.controller;

import com.herreria.presupuestos.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba de integración con el perfil dev: levanta toda la app, aplica las migraciones Flyway
 * (esquema + datos de ejemplo) en H2 y valida que las entidades coincidan con el esquema.
 */
@SpringBootTest
@AutoConfigureMockMvc
class InicioControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ProductoRepository productoRepository;

    @Test
    void laPaginaDeInicioMuestraSoloLosProductosActivos() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Portón corredizo")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Herrería Don Ramón")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Pérgola"))));
    }

    @Test
    @Transactional   // las colecciones son LAZY: necesitan sesión abierta
    void losDatosDeEjemploCargaronProductosYSusMateriales() {
        assertThat(productoRepository.countByActivoTrue()).isEqualTo(4);
        var reja = productoRepository.findAll().stream()
                .filter(p -> p.getNombre().equals("Reja de ventana")).findFirst().orElseThrow();
        assertThat(reja.getMateriales()).hasSize(2);
        assertThat(reja.getTerminaciones()).hasSize(4);
    }

    @Test
    void elEndpointDeSaludResponde() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("UP")));
    }
}

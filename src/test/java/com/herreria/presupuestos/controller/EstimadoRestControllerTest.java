package com.herreria.presupuestos.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Usa los datos de ejemplo de dev: margen 20 %, redondeo a 100. */
@SpringBootTest
@AutoConfigureMockMvc
class EstimadoRestControllerTest {

    @Autowired MockMvc mvc;
    @Autowired com.herreria.presupuestos.repository.ProductoRepository productos;
    @Autowired com.herreria.presupuestos.repository.TerminacionRepository terminaciones;

    private Long idProducto(String nombre) {
        return productos.findAll().stream().filter(p -> p.getNombre().equals(nombre)).findFirst().orElseThrow().getId();
    }

    @Test
    void calculaElEstimadoDelPortonCorredizo() throws Exception {
        // 2 × 3 = 6 m² × 185.000 = 1.110.000 + 120.000 = 1.230.000 → +20 % = 1.476.000
        mvc.perform(get("/api/estimado")
                        .param("productoId", idProducto("Portón corredizo").toString())
                        .param("ancho", "2").param("alto", "3").param("cantidad", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1476000))
                .andExpect(jsonPath("$.lineas", hasSize(2)))
                .andExpect(jsonPath("$.aplicoMedidaMinima").value(false));
    }

    @Test
    void laRespuestaNoExponeElMargenDeGanancia() throws Exception {
        String json = mvc.perform(get("/api/estimado")
                        .param("productoId", idProducto("Portón corredizo").toString())
                        .param("ancho", "2").param("alto", "3"))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(json)
                .doesNotContain("margen").doesNotContain("subtotal").doesNotContain("precioBase");
    }

    @Test
    void avisaCuandoSeAplicaLaMedidaMinima() throws Exception {
        mvc.perform(get("/api/estimado")
                        .param("productoId", idProducto("Portón corredizo").toString())
                        .param("ancho", "1").param("alto", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aplicoMedidaMinima").value(true));
    }

    @Test
    void calculaUnaRejaPorMaterialesConTerminacion() throws Exception {
        Long pintura = terminaciones.findAll().stream().filter(t -> t.getNombre().equals("Pintura sintética")).findFirst().orElseThrow().getId();
        // 3 m²: materiales 24.825 + mano de obra 114.000 + pintura 18.000 = 156.825 → ×1,2 = 188.190 → 188.200
        mvc.perform(get("/api/estimado")
                        .param("productoId", idProducto("Reja de ventana").toString())
                        .param("terminacionId", pintura.toString())
                        .param("ancho", "2").param("alto", "1.5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(188200));
    }

    @Test
    void rechazaMedidasFaltantesConMensajeEnEspanol() throws Exception {
        mvc.perform(get("/api/estimado").param("productoId", idProducto("Portón corredizo").toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El ancho es obligatorio"))
                .andExpect(jsonPath("$.errores[*].campo", containsInAnyOrder("ancho", "alto")));
    }

    @Test
    void rechazaUnProductoInactivo() throws Exception {
        mvc.perform(get("/api/estimado").param("productoId", idProducto("Pérgola").toString())
                        .param("ancho", "3").param("alto", "3"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", containsString("ya no está disponible")));
    }

    @Test
    void rechazaTextoEnLugarDeUnNumero() throws Exception {
        mvc.perform(get("/api/estimado").param("productoId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje", not(emptyString())));
    }
}

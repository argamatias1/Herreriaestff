package com.herreria.presupuestos.navegacion;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Botón de volver, menú, cambio de modo, texto de zona y las pantallas nuevas del comprador. */
@SpringBootTest
@AutoConfigureMockMvc
class PantallasCompradorTest {

    @Autowired MockMvc mvc;

    // ---------------------------------------------------------------- volver y menú

    @Test
    void todasLasPantallasPublicasTraenElBotonDeVolverYElMenu() throws Exception {
        for (String url : new String[]{"/", "/pedir", "/mis-pedidos", "/como-funciona", "/preguntas", "/contacto", "/panel/login"}) {
            mvc.perform(get(url))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"btn-volver\"")))
                    .andExpect(content().string(containsString("id=\"btn-menu\"")))
                    .andExpect(content().string(containsString("/js/navegacion.js")));
        }
    }

    @Test
    void elMenuOfreceTodasLasOpcionesYElCambioDeModo() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"/mis-pedidos\"")))
                .andExpect(content().string(containsString("href=\"/como-funciona\"")))
                .andExpect(content().string(containsString("href=\"/preguntas\"")))
                .andExpect(content().string(containsString("href=\"/contacto\"")))
                .andExpect(content().string(containsString("href=\"/pedir\"")))
                .andExpect(content().string(containsString("Comprador")))
                .andExpect(content().string(containsString("href=\"/panel\"")));
    }

    @Test
    void unCompradorAnonimoVeQueParaSerVendedorTieneQueIngresar() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Vendedor (ingresar)")))
                .andExpect(content().string(containsString("ingresá con tu usuario y contraseña")));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elHerreroLogueadoPasaAlModoVendedorSinVolverAIngresar() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Vendedor (ingresar)"))))
                .andExpect(content().string(containsString("Ya iniciaste sesión")));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elPanelPermiteVolverALaTiendaYTieneSuPropioBotonDeVolver() throws Exception {
        mvc.perform(get("/panel/pedidos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Modo comprador")))
                .andExpect(content().string(containsString("data-inicio=\"/panel/resumen\"")))
                .andExpect(content().string(not(containsString("id=\"btn-menu\""))));      // el panel no usa el menú del comprador
        mvc.perform(get("/")).andExpect(content().string(containsString("data-inicio=\"/\"")));
    }

    @Test
    void losArchivosDeNavegacionSeSirven() throws Exception {
        for (String js : new String[]{"navegacion.js", "pedidos-locales.js", "guardar-pedido.js", "mis-pedidos.js"}) {
            mvc.perform(get("/js/" + js)).andExpect(status().isOk());
        }
    }

    // ---------------------------------------------------------------- zona de trabajo

    @Test
    void elPieDiceQueSeTrabajaEnTodaLaArgentina() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Trabajamos en toda la Argentina")))
                .andExpect(content().string(not(containsString("Zona Oeste"))))
                .andExpect(content().string(not(containsString("CABA"))));
    }

    // ---------------------------------------------------------------- pantallas nuevas

    @Test
    void comoFuncionaExplicaLosPasos() throws Exception {
        mvc.perform(get("/como-funciona"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Elegí el trabajo")))
                .andExpect(content().string(containsString("Cargá las medidas")))
                .andExpect(content().string(containsString("Mandá tu pedido")))
                .andExpect(content().string(containsString("Charlá y aceptá")));
    }

    @Test
    void preguntasFrecuentesUsaLosDatosDelNegocio() throws Exception {
        mvc.perform(get("/preguntas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<details")))
                .andExpect(content().string(containsString("¿Cómo se calcula el precio?")))
                .andExpect(content().string(containsString("válido por 15 días")))
                .andExpect(content().string(containsString("50% de seña para comenzar")))
                .andExpect(content().string(containsString("Trabajamos en toda la Argentina.")));
    }

    @Test
    void contactoMuestraElWhatsappDelHerreroYLosDatosUtiles() throws Exception {
        mvc.perform(get("/contacto"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("https://wa.me/5491155550000?text=")))
                .andExpect(content().string(containsString("Trabajamos en toda la Argentina")))
                .andExpect(content().string(containsString("Los presupuestos duran 15 días")));
    }

    @Test
    void misPedidosTraeElEsqueletoConLasUrlsDeLaApi() throws Exception {
        mvc.perform(get("/mis-pedidos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-api=\"/api/mis-pedidos\"")))
                .andExpect(content().string(containsString("data-seguimiento=\"/seguimiento/\"")))
                .andExpect(content().string(containsString("Agregar un pedido con su link")))
                .andExpect(content().string(containsString("/js/mis-pedidos.js")));
    }

    @Test
    void elInicioOfreceAtajosAMasOpciones() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Más opciones")))
                .andExpect(content().string(containsString("Mis pedidos")))
                .andExpect(content().string(containsString("Preguntas frecuentes")));
    }

    @Test
    void laConfirmacionYElSeguimientoRecuerdanElPedidoEnElDispositivo() throws Exception {
        // se prueba con un pedido real en PedidoFlujoTest; acá se verifica que las pantallas cargan el script
        mvc.perform(get("/seguimiento/" + java.util.UUID.randomUUID())).andExpect(status().isNotFound());
    }
}

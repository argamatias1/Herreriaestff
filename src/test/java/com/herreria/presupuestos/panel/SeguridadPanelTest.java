package com.herreria.presupuestos.panel;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SeguridadPanelTest {

    @Autowired MockMvc mvc;

    @Test
    void sinSesionTodoElPanelRedirigeAlLogin() throws Exception {
        for (String url : new String[]{"/panel", "/panel/pedidos", "/panel/productos", "/panel/materiales",
                "/panel/precios", "/panel/negocio", "/panel/precios/historial"}) {
            mvc.perform(get(url))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/panel/login"));
        }
    }

    @Test
    void lasAccionesDelPanelSinSesionTambienEstanBloqueadas() throws Exception {
        mvc.perform(post("/panel/productos/1/activo").with(csrf())).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/panel/login"));
        mvc.perform(get("/panel/pedidos/1/foto/1")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/panel/api/productos/vista-previa")).andExpect(status().is3xxRedirection());
    }

    @Test
    void laPaginaDeLoginEsPublica() throws Exception {
        mvc.perform(get("/panel/login")).andExpect(status().isOk());
    }

    @Test
    void ingresaConLasCredencialesCorrectas() throws Exception {
        mvc.perform(formLogin("/panel/login").user("herrero").password("herrero1234"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/panel"))
                .andExpect(authenticated().withRoles("HERRERO"));
    }

    @Test
    void rechazaContrasenaIncorrecta() throws Exception {
        mvc.perform(formLogin("/panel/login").user("herrero").password("incorrecta"))
                .andExpect(redirectedUrl("/panel/login?error"))
                .andExpect(unauthenticated());
        mvc.perform(get("/panel/login").param("error", ""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Usuario o contraseña incorrectos")));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void conSesionEntraAlPanel() throws Exception {
        mvc.perform(get("/panel/pedidos")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    void otroRolNoPuedeEntrar() throws Exception {
        mvc.perform(get("/panel/pedidos")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void sinTokenCsrfLosPostSeRechazan() throws Exception {
        mvc.perform(post("/panel/productos/1/activo")).andExpect(status().isForbidden());
    }

    @Test
    void laTiendaPublicaSigueSinLogin() throws Exception {
        for (String url : new String[]{"/", "/pedir", "/api/estimado?productoId=1&ancho=1&alto=1", "/actuator/health"}) {
            mvc.perform(get(url)).andExpect(status().is(org.hamcrest.Matchers.not(403)));
        }
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/pedir")).andExpect(status().isOk());
    }
}

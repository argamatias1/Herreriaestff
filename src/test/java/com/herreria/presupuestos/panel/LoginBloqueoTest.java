package com.herreria.presupuestos.panel;

import com.herreria.presupuestos.config.LoginLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** El bloqueo de intentos probado a través del login real (con las IPs llegando como detrás de Render). */
@SpringBootTest
@AutoConfigureMockMvc
class LoginBloqueoTest {

    @Autowired MockMvc mvc;
    @Autowired LoginLimiter limitador;

    @BeforeEach
    @AfterEach
    void limpiar() {
        limitador.reiniciar();      // el limitador es de toda la aplicación: cada test arranca y deja todo limpio
    }

    /** La conexión directa es del proxy (red privada) y la IP del visitante va en X-Forwarded-For. */
    private RequestPostProcessor visitante(String ip) {
        return request -> {
            request.setRemoteAddr("10.0.0.7");
            request.addHeader("X-Forwarded-For", ip);
            return request;
        };
    }

    /** Comprueba el destino del redirect sin importar si es relativo o absoluto (depende de los headers del proxy). */
    private static ResultMatcher redirigeA(String ruta) {
        return result -> assertThat(result.getResponse().getRedirectedUrl()).endsWith(ruta);
    }

    /** POST de login como lo manda el navegador (con CSRF), llegando desde la IP indicada. */
    private MockHttpServletRequestBuilder login(String clave, String ip) {
        return post("/panel/login").param("username", "herrero").param("password", clave).with(csrf()).with(visitante(ip));
    }

    private void intentarMal(String ip, int veces) throws Exception {
        for (int i = 0; i < veces; i++) {
            mvc.perform(login("incorrecta" + i, ip))
                    .andExpect(redirigeA("/panel/login?error"));
        }
    }

    @Test
    void tras5FallosDesdeUnaIpElSextoIntentoSeBloqueaAunqueLaContrasenaSeaCorrecta() throws Exception {
        intentarMal("203.0.113.10", 5);

        mvc.perform(login("herrero1234", "203.0.113.10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirigeA("/panel/login?bloqueado=15"))
                .andExpect(unauthenticated());      // ni con la contraseña correcta: así no se sabe si se acertó
    }

    @Test
    void laPaginaDeLoginExplicaElBloqueoEnEspanol() throws Exception {
        mvc.perform(get("/panel/login").param("bloqueado", "12"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Demasiados intentos fallidos")))
                .andExpect(content().string(containsString("esperá 12 minutos")));
        mvc.perform(get("/panel/login").param("bloqueado", "1"))
                .andExpect(content().string(containsString("esperá 1 minuto y")));
    }

    @Test
    void elParametroDelMensajeNoPermiteMostrarTextoAjeno() throws Exception {
        mvc.perform(get("/panel/login").param("bloqueado", "<script>alert(1)</script>"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Demasiados intentos"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("<script>alert"))));
        mvc.perform(get("/panel/login").param("bloqueado", "99999"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Demasiados intentos"))));
    }

    @Test
    void otraIpNoSeVeAfectadaPorElBloqueo() throws Exception {
        intentarMal("203.0.113.10", 5);

        mvc.perform(login("herrero1234", "203.0.113.20"))
                .andExpect(redirigeA("/panel"))
                .andExpect(authenticated().withRoles("HERRERO"));
    }

    @Test
    void cambiarElHeaderParaEsquivarElBloqueoNoFunciona() throws Exception {
        intentarMal("203.0.113.10", 5);

        // el atacante escribe una IP falsa a la izquierda; la real (agregada por el proxy) sigue a la derecha
        mvc.perform(post("/panel/login").param("username", "herrero").param("password", "herrero1234").with(csrf())
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.7");
                            request.addHeader("X-Forwarded-For", "9.9.9.9, 203.0.113.10");
                            return request;
                        }))
                .andExpect(redirigeA("/panel/login?bloqueado=15"));
    }

    @Test
    void conMenosDeCincoFallosYElIngresoCorrectoLaCuentaSeBorra() throws Exception {
        intentarMal("203.0.113.10", 4);
        mvc.perform(login("herrero1234", "203.0.113.10"))
                .andExpect(redirigeA("/panel"));

        intentarMal("203.0.113.10", 4);       // otros 4 fallos: sigue sin bloquearse porque el éxito reinició la cuenta
        mvc.perform(login("herrero1234", "203.0.113.10"))
                .andExpect(redirigeA("/panel"));
    }

    @Test
    void elBloqueoSoloAfectaAlPostDeLoginNoALaPaginaNiAlResto() throws Exception {
        intentarMal("203.0.113.10", 5);

        mvc.perform(get("/panel/login").with(visitante("203.0.113.10"))).andExpect(status().isOk());
        mvc.perform(get("/").with(visitante("203.0.113.10"))).andExpect(status().isOk());
    }
}

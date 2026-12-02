package com.herreria.presupuestos.panel;

import com.herreria.presupuestos.config.LoginLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * El bloqueo de login contra un servidor Tomcat REAL, con headers de proxy reales. MockMvc no ejecuta la válvula
 * de Tomcat que interpreta X-Forwarded-For, así que esto prueba lo que de verdad pasa en Render.
 * (La conexión viene de 127.0.0.1, que Tomcat considera un proxy interno confiable, como el balanceador de Render.)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LoginBloqueoServidorRealTest {

    @LocalServerPort int puerto;
    @Autowired LoginLimiter limitador;

    HttpClient http;
    String csrf;

    @BeforeEach
    void preparar() throws Exception {
        limitador.reiniciar();
        http = HttpClient.newBuilder().cookieHandler(new CookieManager()).followRedirects(HttpClient.Redirect.NEVER).build();
        String html = http.send(HttpRequest.newBuilder(URI.create(base() + "/panel/login")).build(), HttpResponse.BodyHandlers.ofString()).body();
        Matcher m = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
        assertThat(m.find()).isTrue();
        csrf = m.group(1);
    }

    @AfterEach
    void limpiar() {
        limitador.reiniciar();
    }

    private String base() {
        return "http://localhost:" + puerto;
    }

    /** Intenta iniciar sesión mandando el X-Forwarded-For indicado; devuelve el header Location de la respuesta. */
    private String login(String clave, String xForwardedFor, String... extras) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base() + "/panel/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("X-Forwarded-For", xForwardedFor)
                .POST(HttpRequest.BodyPublishers.ofString("username=herrero&password=" + clave + "&_csrf=" + csrf));
        for (int i = 0; i + 1 < extras.length; i += 2) b.header(extras[i], extras[i + 1]);
        HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(r.statusCode()).isEqualTo(302);
        return r.headers().firstValue("Location").orElseThrow();
    }

    @Test
    void falsificarEntradasAlaIzquierdaDelHeaderNoPermiteEsquivarElBloqueo() throws Exception {
        // el atacante prueba 5 contraseñas, cambiando cada vez la IP falsa que escribe a la izquierda
        for (int i = 1; i <= 5; i++) {
            assertThat(login("mala" + i, "9.9.9." + i + ", 203.0.113.77")).endsWith("/panel/login?error");
        }

        // sexto intento, con la contraseña CORRECTA y otra IP inventada a la izquierda: sigue bloqueado
        assertThat(login("herrero1234", "1.2.3.4, 203.0.113.77")).endsWith("/panel/login?bloqueado=15");
    }

    @Test
    void otraIpRealNoSeVeAfectada() throws Exception {
        for (int i = 1; i <= 5; i++) login("mala" + i, "203.0.113.77");

        assertThat(login("herrero1234", "203.0.113.77")).endsWith("/panel/login?bloqueado=15");   // la bloqueada, no entra
        // (el ingreso correcto va al final: al entrar Spring rota la sesión y el token CSRF anterior deja de servir)
        assertThat(login("herrero1234", "203.0.113.78")).endsWith("/panel");        // otra persona: entra
    }

    @Test
    void conDirectaSinHeaderUsaLaIpDeLaConexion() throws Exception {
        // sin X-Forwarded-For todo cuenta contra 127.0.0.1
        HttpRequest.Builder mala = HttpRequest.newBuilder(URI.create(base() + "/panel/login"))
                .header("Content-Type", "application/x-www-form-urlencoded");
        for (int i = 0; i < 5; i++) {
            http.send(mala.POST(HttpRequest.BodyPublishers.ofString("username=herrero&password=x" + i + "&_csrf=" + csrf)).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<String> r = http.send(mala.POST(HttpRequest.BodyPublishers.ofString("username=herrero&password=herrero1234&_csrf=" + csrf)).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(r.headers().firstValue("Location").orElseThrow()).endsWith("/panel/login?bloqueado=15");
    }

    @Test
    void sigueRespetandoElHostYElProtocoloQueManandaElProxy() throws Exception {
        // lo que reenvía Render: https y el dominio público. Los redirects tienen que salir con eso.
        String ubicacion = login("mala", "203.0.113.90",
                "X-Forwarded-Proto", "https", "X-Forwarded-Host", "herreria.example.com");

        assertThat(ubicacion).isEqualTo("https://herreria.example.com/panel/login?error");
    }
}

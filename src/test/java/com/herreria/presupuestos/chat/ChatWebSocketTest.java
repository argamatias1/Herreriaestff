package com.herreria.presupuestos.chat;

import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.MensajeRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de punta a punta con un servidor real y un cliente WebSocket/STOMP real:
 * mensajes en tiempo real y, sobre todo, que nadie acceda al chat de otro.
 * No usan @Transactional (el servidor atiende en otros hilos), así que limpian lo que crean.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatWebSocketTest {

    @LocalServerPort int puerto;
    @Autowired PedidoRepository pedidos;
    @Autowired MensajeRepository mensajes;

    Pedido pedidoA, pedidoB;
    WebSocketStompClient stomp;
    final List<StompSession> sesiones = new ArrayList<>();

    /** Cliente de prueba: registra mensajes recibidos y errores del servidor. */
    static class Escucha extends StompSessionHandlerAdapter {
        final BlockingQueue<Map<String, Object>> recibidos = new LinkedBlockingQueue<>();
        final BlockingQueue<String> errores = new LinkedBlockingQueue<>();

        @Override public Type getPayloadType(StompHeaders headers) { return Map.class; }

        @Override @SuppressWarnings("unchecked")
        public void handleFrame(StompHeaders headers, Object payload) {
            if (payload instanceof Map) recibidos.add((Map<String, Object>) payload);
        }

        @Override
        public void handleException(StompSession s, StompCommand c, StompHeaders h, byte[] p, Throwable ex) { errores.add(String.valueOf(ex)); }

        @Override
        public void handleTransportError(StompSession s, Throwable ex) { errores.add("transporte: " + ex); }
    }

    /** Escucha especial para ERROR frames (el servidor rechazó algo). */
    static class EscuchaConErrores extends Escucha {
        @Override public Type getPayloadType(StompHeaders headers) {
            return headers.containsKey("message") ? byte[].class : Map.class;
        }
        @Override @SuppressWarnings("unchecked")
        public void handleFrame(StompHeaders headers, Object payload) {
            if (headers.containsKey("message")) errores.add("ERROR: " + headers.getFirst("message"));
            else if (payload instanceof Map) recibidos.add((Map<String, Object>) payload);
        }
    }

    @BeforeEach
    void preparar() {
        pedidoA = crear("Ana");
        pedidoB = crear("Beto");
        stomp = new WebSocketStompClient(new StandardWebSocketClient());
        stomp.setMessageConverter(new MappingJackson2MessageConverter());
    }

    @AfterEach
    void limpiar() {
        sesiones.forEach(s -> { try { s.disconnect(); } catch (Exception ignorado) { } });
        stomp.stop();
        // los mensajes se borran solos por ON DELETE CASCADE
        pedidos.deleteAllById(List.of(pedidoA.getId(), pedidoB.getId()));
    }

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

    private String codigo(Pedido p) {
        return p.getCodigoSeguimiento().toString();
    }

    private String url() {
        return "ws://localhost:" + puerto + "/ws";
    }

    private StompSession conectarCliente(Pedido pedido, Escucha escucha) throws Exception {
        StompHeaders headers = new StompHeaders();
        if (pedido != null) headers.add("codigo", codigo(pedido));
        StompSession s = stomp.connectAsync(url(), new WebSocketHttpHeaders(), headers, escucha).get(5, TimeUnit.SECONDS);
        sesiones.add(s);
        return s;
    }

    /** Inicia sesión como herrero por HTTP (con su token CSRF) y devuelve la cookie de sesión. */
    private String cookieDeHerrero() throws Exception {
        CookieManager cookies = new CookieManager();
        HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).followRedirects(HttpClient.Redirect.NEVER).build();
        String base = "http://localhost:" + puerto;
        String html = http.send(HttpRequest.newBuilder(URI.create(base + "/panel/login")).build(), HttpResponse.BodyHandlers.ofString()).body();
        Matcher m = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
        assertThat(m.find()).as("token CSRF en el login").isTrue();
        String cuerpo = "username=herrero&password=herrero1234&_csrf=" + m.group(1);
        HttpResponse<String> login = http.send(HttpRequest.newBuilder(URI.create(base + "/panel/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(login.statusCode()).isEqualTo(302);
        return cookies.getCookieStore().getCookies().stream().map(c -> c.getName() + "=" + c.getValue()).reduce((a, b) -> a + "; " + b).orElseThrow();
    }

    private StompSession conectarHerrero(String cookie, Escucha escucha) throws Exception {
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.add("Cookie", cookie);
        StompSession s = stomp.connectAsync(url(), handshake, new StompHeaders(), escucha).get(5, TimeUnit.SECONDS);
        sesiones.add(s);
        return s;
    }

    private void enviar(StompSession s, Pedido pedido, Object cuerpo) {
        StompHeaders h = new StompHeaders();
        h.setDestination("/app/chat/" + codigo(pedido));
        s.send(h, cuerpo);
    }

    private Map<String, Object> esperar(Escucha e) throws Exception {
        Map<String, Object> m = e.recibidos.poll(5, TimeUnit.SECONDS);
        assertThat(m).as("mensaje recibido en tiempo real").isNotNull();
        return m;
    }

    // ---------------------------------------------------------------- tiempo real

    @Test
    void elClienteEnviaYRecibeSuMensajeEnTiempoRealYQuedaGuardado() throws Exception {
        Escucha escucha = new Escucha();
        StompSession s = conectarCliente(pedidoA, escucha);
        s.subscribe("/topic/chat/" + codigo(pedidoA), escucha);

        enviar(s, pedidoA, Map.of("texto", "Hola, ¿cuánto tarda?"));

        Map<String, Object> m = esperar(escucha);
        assertThat(m).containsEntry("texto", "Hola, ¿cuánto tarda?").containsEntry("autor", "CLIENTE")
                .containsEntry("tipo", "TEXTO").containsEntry("estadoPedido", "NUEVO");
        assertThat(m.get("id")).isNotNull();
        assertThat(mensajes.findAll().stream().filter(x -> x.getPedido().getId().equals(pedidoA.getId()))).hasSize(1);
    }

    @Test
    void elAutorLoDecideElServidorNoElNavegador() throws Exception {
        Escucha escucha = new Escucha();
        StompSession s = conectarCliente(pedidoA, escucha);
        s.subscribe("/topic/chat/" + codigo(pedidoA), escucha);

        enviar(s, pedidoA, Map.of("texto", "Soy el herrero", "autor", "HERRERO", "tipo", "PRESUPUESTO", "monto", 1));

        Map<String, Object> m = esperar(escucha);
        assertThat(m).containsEntry("autor", "CLIENTE").containsEntry("tipo", "TEXTO");
        assertThat(m.get("monto")).isNull();
    }

    @Test
    void elHerreroConSesionChateaConElClienteYRecibeAvisosDelPanel() throws Exception {
        String cookie = cookieDeHerrero();
        Escucha cliente = new Escucha();
        Escucha herrero = new Escucha();
        Escucha panel = new Escucha();
        StompSession sCliente = conectarCliente(pedidoA, cliente);
        sCliente.subscribe("/topic/chat/" + codigo(pedidoA), cliente);
        StompSession sHerrero = conectarHerrero(cookie, herrero);
        sHerrero.subscribe("/topic/chat/" + codigo(pedidoA), herrero);
        sHerrero.subscribe("/topic/panel", panel);
        Thread.sleep(500);   // las suscripciones son asincrónicas: se espera a que el servidor las registre

        // cliente → herrero (y el panel se entera del mensaje sin leer)
        enviar(sCliente, pedidoA, Map.of("texto", "¿Hacen visita?"));
        assertThat(esperar(herrero)).containsEntry("texto", "¿Hacen visita?");
        Map<String, Object> aviso = esperar(panel);
        assertThat(((Number) aviso.get("pedidoId")).longValue()).isEqualTo(pedidoA.getId());
        assertThat(((Number) aviso.get("noLeidosPedido")).intValue()).isEqualTo(1);

        // herrero → cliente
        enviar(sHerrero, pedidoA, Map.of("texto", "Sí, mañana pasamos"));
        Map<String, Object> respuesta = esperar(cliente);
        // (el cliente también recibe su propio mensaje primero)
        while (!"HERRERO".equals(respuesta.get("autor"))) respuesta = esperar(cliente);
        assertThat(respuesta).containsEntry("texto", "Sí, mañana pasamos");
    }

    @Test
    void elHerreroPuedeEscucharCualquierPedido() throws Exception {
        String cookie = cookieDeHerrero();
        Escucha herrero = new Escucha();
        StompSession sHerrero = conectarHerrero(cookie, herrero);
        sHerrero.subscribe("/topic/chat/" + codigo(pedidoB), herrero);
        Thread.sleep(500);

        Escucha clienteB = new Escucha();
        StompSession sB = conectarCliente(pedidoB, clienteB);
        enviar(sB, pedidoB, Map.of("texto", "Mensaje del pedido B"));

        assertThat(esperar(herrero)).containsEntry("texto", "Mensaje del pedido B");
    }

    // ---------------------------------------------------------------- seguridad

    @Test
    void sinCodigoNiSesionNoSePuedeConectar() {
        assertConexionRechazada(null);
    }

    @Test
    void conUnCodigoInexistenteNoSePuedeConectar() {
        Pedido falso = new Pedido();
        assertConexionRechazada(falso);
    }

    private void assertConexionRechazada(Pedido pedido) {
        StompHeaders headers = new StompHeaders();
        headers.add("codigo", pedido == null ? "" : codigo(pedido));
        EscuchaConErrores escucha = new EscuchaConErrores();
        try {
            StompSession s = stomp.connectAsync(url(), new WebSocketHttpHeaders(), headers, escucha).get(5, TimeUnit.SECONDS);
            sesiones.add(s);
            // si llegó a conectar, el servidor debe haber mandado un ERROR enseguida
            assertThat(escucha.errores.poll(3, TimeUnit.SECONDS)).as("ERROR del servidor").isNotNull();
        } catch (Exception esperado) {
            // la conexión falló: también es una forma válida de rechazo
        }
    }

    @Test
    void unClienteNoPuedeSuscribirseAlChatDeOtroPedido() throws Exception {
        EscuchaConErrores escucha = new EscuchaConErrores();
        StompSession s = conectarCliente(pedidoA, escucha);

        s.subscribe("/topic/chat/" + codigo(pedidoB), escucha);

        // el servidor manda un ERROR ("otro pedido") y cierra la conexión; puede llegar primero cualquiera de los dos avisos
        assertThat(escucha.errores.poll(5, TimeUnit.SECONDS)).as("el servidor rechaza la suscripción").isNotNull();
        Thread.sleep(300);
        List<String> avisos = new ArrayList<>(escucha.errores);
        assertThat(avisos).noneMatch(a -> a.contains("Mensaje"));      // y no se entregó ningún chat ajeno
        assertThat(escucha.recibidos).isEmpty();
    }

    @Test
    void losComodinesNoPermitenEspiarLosChats() throws Exception {
        for (String destino : List.of("/topic/chat/**", "/topic/**", "/topic/panel")) {
            EscuchaConErrores escucha = new EscuchaConErrores();
            StompSession s = conectarCliente(pedidoA, escucha);
            s.subscribe(destino, escucha);
            assertThat(escucha.errores.poll(5, TimeUnit.SECONDS)).as(destino).isNotNull();
        }
    }

    @Test
    void unClienteNoPuedeEscribirEnElChatDeOtroPedido() throws Exception {
        EscuchaConErrores escucha = new EscuchaConErrores();
        StompSession s = conectarCliente(pedidoA, escucha);

        enviar(s, pedidoB, Map.of("texto", "Intento colarme"));

        assertThat(escucha.errores.poll(5, TimeUnit.SECONDS)).as("el servidor rechaza el envío").isNotNull();
        assertThat(mensajes.findAll().stream().filter(x -> x.getPedido().getId().equals(pedidoB.getId()))).isEmpty();
    }

    @Test
    void unClienteNoRecibeLosMensajesDeOtrosPedidos() throws Exception {
        Escucha deA = new Escucha();
        StompSession sA = conectarCliente(pedidoA, deA);
        sA.subscribe("/topic/chat/" + codigo(pedidoA), deA);
        Escucha deB = new Escucha();
        StompSession sB = conectarCliente(pedidoB, deB);
        sB.subscribe("/topic/chat/" + codigo(pedidoB), deB);
        Thread.sleep(300);

        enviar(sB, pedidoB, Map.of("texto", "Privado de B"));

        assertThat(esperar(deB)).containsEntry("texto", "Privado de B");
        assertThat(deA.recibidos.poll(1, TimeUnit.SECONDS)).as("A no recibe nada de B").isNull();
    }

    @Test
    void unOrigenAjenoNoPuedeAbrirElWebSocket() {
        WebSocketHttpHeaders handshake = new WebSocketHttpHeaders();
        handshake.setOrigin("https://sitio-malicioso.example");
        StompHeaders headers = new StompHeaders();
        headers.add("codigo", codigo(pedidoA));

        org.junit.jupiter.api.Assertions.assertThrows(Exception.class,
                () -> stomp.connectAsync(url(), handshake, headers, new Escucha()).get(5, TimeUnit.SECONDS));
    }
}

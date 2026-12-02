package com.herreria.presupuestos.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/** De dónde sale la IP del visitante, y por qué un header falso no sirve para esquivar el límite. */
class IpClienteTest {

    private MockHttpServletRequest pedido(String conexion, String xForwardedFor) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setRemoteAddr(conexion);
        if (xForwardedFor != null) r.addHeader("X-Forwarded-For", xForwardedFor);
        return r;
    }

    @Test
    void sinProxyUsaLaIpDeLaConexion() {
        assertThat(IpCliente.de(pedido("203.0.113.9", null))).isEqualTo("203.0.113.9");
    }

    @Test
    void siLaConexionVieneDirectoDeInternetIgnoraElHeaderFalsificado() {
        assertThat(IpCliente.de(pedido("203.0.113.9", "8.8.8.8"))).isEqualTo("203.0.113.9");
    }

    @Test
    void detrasDeUnProxyPrivadoUsaLaIpReenviada() {
        assertThat(IpCliente.de(pedido("10.0.0.5", "203.0.113.9"))).isEqualTo("203.0.113.9");
        assertThat(IpCliente.de(pedido("127.0.0.1", "203.0.113.9"))).isEqualTo("203.0.113.9");
        assertThat(IpCliente.de(pedido("172.17.0.2", "203.0.113.9"))).isEqualTo("203.0.113.9");
        assertThat(IpCliente.de(pedido("192.168.1.1", "203.0.113.9"))).isEqualTo("203.0.113.9");
        assertThat(IpCliente.de(pedido("100.64.3.2", "203.0.113.9"))).as("CGNAT").isEqualTo("203.0.113.9");
    }

    @Test
    void conVariosProxiesTomaLaEntradaDeLaDerechaQueNoEsPrivada() {
        // el atacante escribió "1.2.3.4" a la izquierda; el proxy agregó la IP real a la derecha
        assertThat(IpCliente.de(pedido("10.0.0.5", "1.2.3.4, 203.0.113.9"))).isEqualTo("203.0.113.9");
        // proxies internos a la derecha de la IP real se saltean
        assertThat(IpCliente.de(pedido("10.0.0.5", "1.2.3.4, 203.0.113.9, 10.1.1.1, 10.2.2.2"))).isEqualTo("203.0.113.9");
    }

    @Test
    void unAtacanteNoPuedeCambiarSuIpAgregandoEntradasALaIzquierda() {
        String a = IpCliente.de(pedido("10.0.0.5", "7.7.7.7, 203.0.113.9"));
        String b = IpCliente.de(pedido("10.0.0.5", "8.8.8.8, 9.9.9.9, 203.0.113.9"));

        assertThat(a).isEqualTo(b).isEqualTo("203.0.113.9");
    }

    @Test
    void unHeaderMalFormadoNoSeUsaNiConsultaDns() {
        assertThat(IpCliente.de(pedido("10.0.0.5", "no-es-una-ip"))).isEqualTo("10.0.0.5");
        assertThat(IpCliente.de(pedido("10.0.0.5", "ejemplo.com"))).isEqualTo("10.0.0.5");
        assertThat(IpCliente.de(pedido("10.0.0.5", "999.1.1.1"))).isEqualTo("10.0.0.5");
        assertThat(IpCliente.de(pedido("10.0.0.5", "203.0.113.9, <script>"))).isEqualTo("10.0.0.5");
        assertThat(IpCliente.de(pedido("10.0.0.5", " "))).isEqualTo("10.0.0.5");
    }

    @Test
    void siTodasLasIpsReenviadasSonPrivadasQuedaLaDeLaConexion() {
        assertThat(IpCliente.de(pedido("10.0.0.5", "10.1.1.1, 192.168.0.9"))).isEqualTo("10.0.0.5");
    }

    @Test
    void ipv6SeNormalizaParaQueNoSePuedaEsquivarCambiandoLaForma() {
        String a = IpCliente.de(pedido("10.0.0.5", "2001:db8::1"));
        String b = IpCliente.de(pedido("10.0.0.5", "2001:0DB8:0:0:0:0:0:1"));

        assertThat(a).isEqualTo(b);
        assertThat(IpCliente.de(pedido("::1", "2001:db8::1"))).as("loopback IPv6 es un proxy local").isEqualTo(a);
    }
}

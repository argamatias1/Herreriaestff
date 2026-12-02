package com.herreria.presupuestos.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** El limitador se prueba con un reloj que se adelanta a mano: sin esperas reales. */
class LoginLimiterTest {

    /** Reloj de prueba. */
    static class RelojManual extends Clock {
        Instant ahora = Instant.parse("2026-12-02T12:00:00Z");

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    RelojManual reloj;
    LoginLimiter limitador;

    @BeforeEach
    void preparar() {
        reloj = new RelojManual();
        // 5 por IP, 30 globales, ventana de 15 min, bloqueo de 15 min
        limitador = new LoginLimiter(new LoginProperties(5, 30, 15, 15), reloj);
    }

    private void fallar(String ip, int veces) {
        for (int i = 0; i < veces; i++) limitador.registrarFallo(ip);
    }

    @Test
    void conPocosFallosNoSeBloquea() {
        fallar("1.1.1.1", 4);

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isZero();
    }

    @Test
    void alQuintoFalloSeBloqueaPorQuinceMinutos() {
        fallar("1.1.1.1", 5);

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isEqualTo(Duration.ofMinutes(15));
        reloj.avanzar(Duration.ofMinutes(10));
        assertThat(limitador.bloqueoRestante("1.1.1.1")).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void elBloqueoSeLevantaSoloYLaCuentaEmpiezaDeCero() {
        fallar("1.1.1.1", 5);
        reloj.avanzar(Duration.ofMinutes(15));

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isZero();
        fallar("1.1.1.1", 4);                                    // después del bloqueo, vuelve a tener 5 oportunidades
        assertThat(limitador.bloqueoRestante("1.1.1.1")).isZero();
    }

    @Test
    void losFallosViejosFueraDeLaVentanaNoCuentan() {
        fallar("1.1.1.1", 4);
        reloj.avanzar(Duration.ofMinutes(16));
        fallar("1.1.1.1", 1);

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isZero();
    }

    @Test
    void losFallosEspaciadosDentroDeLaVentanaSiSuman() {
        for (int i = 0; i < 5; i++) {
            limitador.registrarFallo("1.1.1.1");
            reloj.avanzar(Duration.ofMinutes(2));
        }

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isPositive();
    }

    @Test
    void cadaIpTieneSuPropiaCuenta() {
        fallar("1.1.1.1", 5);

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isPositive();
        assertThat(limitador.bloqueoRestante("2.2.2.2")).isZero();
    }

    @Test
    void unIngresoCorrectoBorraLosFallosDeEsaIp() {
        fallar("1.1.1.1", 4);
        limitador.registrarExito("1.1.1.1");
        fallar("1.1.1.1", 4);

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isZero();
    }

    @Test
    void elLimiteGlobalFrenaUnAtaqueRepartidoEntreMuchasIps() {
        // 30 IPs distintas, un solo intento cada una: ninguna llega a 5, pero entre todas suman 30
        for (int i = 1; i <= 30; i++) limitador.registrarFallo("10.0.1." + i);

        assertThat(limitador.bloqueoRestante("198.51.100.99")).as("una IP nueva también queda bloqueada").isPositive();
        reloj.avanzar(Duration.ofMinutes(15));
        assertThat(limitador.bloqueoRestante("198.51.100.99")).isZero();
    }

    @Test
    void siFallaElLimiteGlobalPeroNoElDeLaIpRigeElMasLargo() {
        fallar("1.1.1.1", 5);                                    // IP bloqueada 15 min
        reloj.avanzar(Duration.ofMinutes(5));
        for (int i = 1; i <= 30; i++) limitador.registrarFallo("10.0.1." + i);    // global bloqueado 15 min desde ahora

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void laMemoriaNoCreceSinLimiteAunqueAtaquenConMuchasIps() {
        for (int i = 0; i < 25_000; i++) {
            limitador.registrarFallo("172.32." + (i / 250) + "." + (i % 250));
            if (i % 5_000 == 0) reloj.avanzar(Duration.ofMinutes(20));    // los registros viejos quedan vencidos
        }

        assertThat(limitador.registrosActivos()).isLessThanOrEqualTo(20_000);
    }

    @Test
    void reiniciarLimpiaTodo() {
        fallar("1.1.1.1", 5);
        limitador.reiniciar();

        assertThat(limitador.bloqueoRestante("1.1.1.1")).isZero();
        assertThat(limitador.registrosActivos()).isZero();
    }
}

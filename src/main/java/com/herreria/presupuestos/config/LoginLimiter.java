package com.herreria.presupuestos.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Limita los intentos fallidos de login, en memoria (alcanza con una sola instancia).
 *
 * Dos límites a la vez: por IP (frena al que insiste desde un mismo lugar) y global (frena a quien reparte
 * los intentos entre muchas IPs). Un bloqueo es temporal y se levanta solo. Un login correcto borra los
 * fallos de esa IP.
 */
@Slf4j
@Component
public class LoginLimiter {

    private static final int MAX_IPS_REGISTRADAS = 20_000;

    private static final class Registro {
        final ArrayDeque<Instant> fallos = new ArrayDeque<>();
        Instant bloqueadoHasta = Instant.MIN;
    }

    private final LoginProperties propiedades;
    private final Clock reloj;
    private final Map<String, Registro> porIp = new HashMap<>();
    private final Registro global = new Registro();

    public LoginLimiter(LoginProperties propiedades, Clock reloj) {
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** Cuánto falta para poder volver a intentar (Duration.ZERO si no está bloqueado). */
    public synchronized Duration bloqueoRestante(String ip) {
        Instant ahora = reloj.instant();
        Duration deLaIp = restante(porIp.get(ip), ahora);
        Duration general = restante(global, ahora);
        return deLaIp.compareTo(general) >= 0 ? deLaIp : general;
    }

    public synchronized void registrarFallo(String ip) {
        Instant ahora = reloj.instant();
        limpiarSiHaceFalta(ahora);
        if (anotar(porIp.computeIfAbsent(ip, k -> new Registro()), ahora, propiedades.maxIntentosPorIp())) {
            log.warn("Login bloqueado por {} min para la IP {}: {} intentos fallidos", propiedades.bloqueoMinutos(), ip,
                    propiedades.maxIntentosPorIp());
        }
        if (anotar(global, ahora, propiedades.maxIntentosGlobales())) {
            log.warn("Login bloqueado por {} min para TODAS las IPs: {} intentos fallidos en total",
                    propiedades.bloqueoMinutos(), propiedades.maxIntentosGlobales());
        }
    }

    /** Un ingreso correcto limpia los fallos de esa IP y los globales acumulados. */
    public synchronized void registrarExito(String ip) {
        porIp.remove(ip);
        global.fallos.clear();
    }

    /** Cantidad de IPs con registro (para probar que la memoria no crece sin límite). */
    public synchronized int registrosActivos() {
        return porIp.size();
    }

    /** Borra todo el estado. Se usa en los tests para que no se pisen entre sí. */
    public synchronized void reiniciar() {
        porIp.clear();
        global.fallos.clear();
        global.bloqueadoHasta = Instant.MIN;
    }

    private Duration restante(Registro r, Instant ahora) {
        return r == null || !r.bloqueadoHasta.isAfter(ahora) ? Duration.ZERO : Duration.between(ahora, r.bloqueadoHasta);
    }

    /** Suma un fallo (descartando los que quedaron fuera de la ventana). @return true si con este se activó el bloqueo */
    private boolean anotar(Registro r, Instant ahora, int maximo) {
        Instant desde = ahora.minus(Duration.ofMinutes(propiedades.ventanaMinutos()));
        while (!r.fallos.isEmpty() && r.fallos.peekFirst().isBefore(desde)) {
            r.fallos.pollFirst();
        }
        r.fallos.addLast(ahora);
        if (r.fallos.size() >= maximo) {
            r.bloqueadoHasta = ahora.plus(Duration.ofMinutes(propiedades.bloqueoMinutos()));
            r.fallos.clear();
            return true;
        }
        return false;
    }

    /** Evita que un atacante con muchísimas IPs llene la memoria con registros viejos. */
    private void limpiarSiHaceFalta(Instant ahora) {
        if (porIp.size() < MAX_IPS_REGISTRADAS) {
            return;
        }
        Instant desde = ahora.minus(Duration.ofMinutes(propiedades.ventanaMinutos()));
        porIp.values().removeIf(r -> !r.bloqueadoHasta.isAfter(ahora)
                && (r.fallos.isEmpty() || r.fallos.peekLast().isBefore(desde)));
        if (porIp.size() >= MAX_IPS_REGISTRADAS) {
            porIp.clear();       // último recurso: el límite global sigue protegiendo
        }
    }
}

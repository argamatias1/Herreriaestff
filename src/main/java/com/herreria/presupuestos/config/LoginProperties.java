package com.herreria.presupuestos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Límite de intentos fallidos del login (valores por defecto razonables; se pueden cambiar en application.yml
 * o con variables de entorno, por ejemplo HERRERIA_SEGURIDAD_LOGIN_BLOQUEO_MINUTOS).
 *
 * @param maxIntentosPorIp      fallos desde una misma IP, dentro de la ventana, antes de bloquearla
 * @param maxIntentosGlobales   fallos desde CUALQUIER IP antes de bloquear todos los intentos (frena ataques
 *                              distribuidos o con IPs falseadas)
 * @param ventanaMinutos        período en el que se cuentan los fallos
 * @param bloqueoMinutos        cuánto dura el bloqueo
 */
@ConfigurationProperties(prefix = "herreria.seguridad.login")
public record LoginProperties(
        @DefaultValue("5") int maxIntentosPorIp,
        @DefaultValue("30") int maxIntentosGlobales,
        @DefaultValue("15") int ventanaMinutos,
        @DefaultValue("15") int bloqueoMinutos) {
}

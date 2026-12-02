package com.herreria.presupuestos.config;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.util.regex.Pattern;

/**
 * Obtiene la IP real del visitante.
 *
 * Detrás de un proxy (Render) la conexión directa llega desde el proxy, no del visitante: la IP real viene en
 * X-Forwarded-For. Pero ese header lo puede escribir cualquiera, así que:
 * <ul>
 *   <li>solo se lee si la conexión directa viene de una red PRIVADA (el proxy); si alguien se conecta directo
 *       desde internet, el header se ignora;</li>
 *   <li>se toma la entrada más a la DERECHA que no sea privada: es la que agregó nuestro proxy. Lo que un
 *       atacante escriba a la izquierda no cuenta;</li>
 *   <li>si el header está mal formado, no se confía en él.</li>
 * </ul>
 */
public final class IpCliente {

    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:.]+$");

    private IpCliente() {
    }

    public static String de(HttpServletRequest request) {
        String conexion = normalizar(request.getRemoteAddr());
        if (conexion == null) {
            return String.valueOf(request.getRemoteAddr());
        }
        if (!esPrivada(conexion)) {
            return conexion;                         // conexión directa desde internet: no se confía en ningún header
        }
        String reenviado = request.getHeader("X-Forwarded-For");
        if (reenviado == null || reenviado.isBlank()) {
            return conexion;
        }
        String[] partes = reenviado.split(",");
        for (int i = partes.length - 1; i >= 0; i--) {
            String ip = normalizar(partes[i].trim());
            if (ip == null) {
                return conexion;                     // header sospechoso: se ignora
            }
            if (!esPrivada(ip)) {
                return ip;
            }
        }
        return conexion;
    }

    /** Devuelve la IP en formato canónico, o null si el texto no es una IP literal (así nunca se consulta un DNS). */
    static String normalizar(String texto) {
        if (texto == null) {
            return null;
        }
        String t = texto.trim();
        boolean literal = IPV4.matcher(t).matches() || (t.contains(":") && IPV6.matcher(t).matches());
        if (!literal) {
            return null;
        }
        try {
            return InetAddress.getByName(t).getHostAddress();
        } catch (Exception e) {
            return null;
        }
    }

    static boolean esPrivada(String ip) {
        try {
            InetAddress a = InetAddress.getByName(ip);
            byte[] b = a.getAddress();
            boolean ula = b.length == 16 && (b[0] & 0xFE) == 0xFC;                              // fc00::/7
            boolean cgnat = b.length == 4 && (b[0] & 0xFF) == 100 && (b[1] & 0xC0) == 0x40;     // 100.64.0.0/10
            return a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress()
                    || a.isAnyLocalAddress() || ula || cgnat;
        } catch (Exception e) {
            return false;
        }
    }
}

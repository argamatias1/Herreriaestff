package com.herreria.presupuestos.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import java.time.Duration;

/**
 * Verificación de usuario y contraseña con límite de intentos.
 *
 * El control está ADENTRO de la autenticación (y no en un filtro por URL): cualquier intento que llegue a
 * validar credenciales pasa primero por acá, así que no se puede esquivar variando la ruta. Si la IP está
 * bloqueada, ni siquiera se compara la contraseña: no se puede saber si se acertó, ni gastar CPU de BCrypt.
 */
public class ProveedorConLimite extends DaoAuthenticationProvider {

    /** Detalles del intento: además de lo normal, guardan la IP real del visitante (ya resuelta). */
    public static class Detalles extends WebAuthenticationDetails {
        private final String ip;

        public Detalles(HttpServletRequest request) {
            super(request);
            this.ip = IpCliente.de(request);
        }

        public String ip() {
            return ip;
        }
    }

    private final LoginLimiter limitador;

    public ProveedorConLimite(UserDetailsService usuarios, PasswordEncoder encoder, LoginLimiter limitador) {
        super(usuarios);
        setPasswordEncoder(encoder);
        this.limitador = limitador;
    }

    @Override
    public Authentication authenticate(Authentication autenticacion) throws AuthenticationException {
        if (autenticacion.getDetails() instanceof Detalles detalles) {
            Duration restante = limitador.bloqueoRestante(detalles.ip());
            if (!restante.isZero()) {
                throw new LoginBloqueadoException(Math.max(1, (restante.toSeconds() + 59) / 60));   // minutos, hacia arriba
            }
        }
        return super.authenticate(autenticacion);
    }
}

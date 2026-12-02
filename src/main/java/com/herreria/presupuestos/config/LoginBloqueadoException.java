package com.herreria.presupuestos.config;

import lombok.Getter;
import org.springframework.security.authentication.LockedException;

/** Se intentó iniciar sesión desde una IP bloqueada por demasiados fallos. */
@Getter
public class LoginBloqueadoException extends LockedException {

    private final long minutos;

    public LoginBloqueadoException(long minutos) {
        super("Demasiados intentos fallidos. Esperá " + minutos + " min.");
        this.minutos = minutos;
    }
}

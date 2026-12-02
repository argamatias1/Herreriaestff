package com.herreria.presupuestos.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Credenciales del herrero. Vienen de las variables de entorno ADMIN_USER y ADMIN_PASSWORD.
 * Si faltan (o la contraseña es corta) la aplicación NO arranca, para no publicar un panel desprotegido.
 */
@Validated
@ConfigurationProperties(prefix = "herreria.admin")
public record AdminProperties(
        @NotBlank(message = "Falta la variable de entorno ADMIN_USER") String usuario,
        @NotBlank(message = "Falta la variable de entorno ADMIN_PASSWORD")
        @Size(min = 8, message = "ADMIN_PASSWORD debe tener al menos 8 caracteres") String password) {
}

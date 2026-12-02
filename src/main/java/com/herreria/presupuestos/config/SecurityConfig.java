package com.herreria.presupuestos.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.herreria.presupuestos.config.ProveedorConLimite.Detalles;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;

/**
 * Solo el herrero inicia sesión. Todo lo que está bajo /panel exige el rol HERRERO;
 * el resto (catálogo, pedido, seguimiento por código) es público.
 * CSRF queda activado: los formularios Thymeleaf (th:action) incluyen el token solos.
 */
@Configuration
@EnableConfigurationProperties({AdminProperties.class, LoginProperties.class})
public class SecurityConfig {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, LoginLimiter limitador) throws Exception {
        // Después de un login correcto o fallido se avisa al limitador (para contar los fallos por IP)
        var alExito = new SimpleUrlAuthenticationSuccessHandler("/panel");
        var alFallo = new SimpleUrlAuthenticationFailureHandler("/panel/login?error");
        http
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/panel/login").permitAll()
                        .requestMatchers("/panel/**").hasRole("HERRERO")
                        .anyRequest().permitAll())
                .formLogin(f -> f
                        .authenticationDetailsSource(Detalles::new)      // guarda la IP real del visitante en cada intento
                        .loginPage("/panel/login")
                        .loginProcessingUrl("/panel/login")
                        .successHandler((req, res, auth) -> {
                            limitador.registrarExito(IpCliente.de(req));
                            alExito.onAuthenticationSuccess(req, res, auth);
                        })
                        .failureHandler((req, res, error) -> {
                            if (error instanceof LoginBloqueadoException bloqueo) {
                                // IP bloqueada: se avisa cuánto esperar y NO se suma otro fallo
                                res.sendRedirect(req.getContextPath() + "/panel/login?bloqueado=" + bloqueo.getMinutos());
                                return;
                            }
                            limitador.registrarFallo(IpCliente.de(req));
                            alFallo.onAuthenticationFailure(req, res, error);
                        }))
                .logout(l -> l
                        .logoutUrl("/panel/logout")
                        .logoutSuccessUrl("/"));
        return http.build();
    }

    /** Reloj del sistema (en un bean aparte para poder reemplazarlo en los tests del limitador). */
    @Bean
    Clock reloj() {
        return Clock.systemDefaultZone();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Verifica usuario y contraseña aplicando el límite de intentos (ver ProveedorConLimite). */
    @Bean
    AuthenticationProvider proveedor(UserDetailsService usuarios, PasswordEncoder encoder, LoginLimiter limitador) {
        return new ProveedorConLimite(usuarios, encoder, limitador);
    }

    /** Un único usuario, en memoria; la contraseña se guarda hasheada con BCrypt. */
    @Bean
    UserDetailsService usuarios(AdminProperties admin, PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(User.withUsername(admin.usuario())
                .password(encoder.encode(admin.password()))
                .roles("HERRERO")
                .build());
    }
}

package com.herreria.presupuestos.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Solo el herrero inicia sesión. Todo lo que está bajo /panel exige el rol HERRERO;
 * el resto (catálogo, pedido, seguimiento por código) es público.
 * CSRF queda activado: los formularios Thymeleaf (th:action) incluyen el token solos.
 */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/panel/login").permitAll()
                        .requestMatchers("/panel/**").hasRole("HERRERO")
                        .anyRequest().permitAll())
                .formLogin(f -> f
                        .loginPage("/panel/login")
                        .loginProcessingUrl("/panel/login")
                        .defaultSuccessUrl("/panel", true)
                        .failureUrl("/panel/login?error"))
                .logout(l -> l
                        .logoutUrl("/panel/logout")
                        .logoutSuccessUrl("/"));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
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

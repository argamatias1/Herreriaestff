package com.herreria.presupuestos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class HerreriaApplication {
    /** Los horarios de mensajes y pedidos se muestran en hora argentina, aunque el servidor (Render) esté en UTC. */
    static final String ZONA_HORARIA = "America/Argentina/Buenos_Aires";

    public static void main(String[] args) {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(ZONA_HORARIA));
        SpringApplication.run(HerreriaApplication.class, args);
    }
}

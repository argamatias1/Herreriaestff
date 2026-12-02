package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.Mensaje;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensajeRepository extends JpaRepository<Mensaje, Long> {
}

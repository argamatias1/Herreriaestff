package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.Terminacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TerminacionRepository extends JpaRepository<Terminacion, Long> {
    List<Terminacion> findAllByOrderByNombreAsc();
}

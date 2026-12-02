package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.HistorialPrecio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistorialPrecioRepository extends JpaRepository<HistorialPrecio, Long> {
    List<HistorialPrecio> findTop200ByOrderByFechaDescIdDesc();
}

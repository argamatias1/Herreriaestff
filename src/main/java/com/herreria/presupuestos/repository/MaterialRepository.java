package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.Material;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaterialRepository extends JpaRepository<Material, Long> {
}

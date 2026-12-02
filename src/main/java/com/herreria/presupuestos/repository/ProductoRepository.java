package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    /** Productos que ve el cliente, en el orden que definió el herrero. */
    List<Producto> findByActivoTrueOrderByOrdenAscNombreAsc();

    long countByActivoTrue();
}

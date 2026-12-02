package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    /** Productos que ve el cliente, en el orden que definió el herrero. */
    List<Producto> findByActivoTrueOrderByOrdenAscNombreAsc();

    List<Producto> findAllByOrderByOrdenAscNombreAsc();

    long countByActivoTrue();

    @Query("select coalesce(max(p.orden), 0) from Producto p")
    int maxOrden();
}

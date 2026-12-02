package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.ProductoMaterial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProductoMaterialRepository extends JpaRepository<ProductoMaterial, Long> {

    /** Nombres de los productos que usan un material (para avisar antes de borrarlo). */
    @Query("select distinct pm.producto.nombre from ProductoMaterial pm where pm.material.id = :materialId order by pm.producto.nombre")
    List<String> productosQueUsan(Long materialId);
}

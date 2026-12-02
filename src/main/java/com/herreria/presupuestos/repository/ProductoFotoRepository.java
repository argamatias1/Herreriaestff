package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.ProductoFoto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductoFotoRepository extends JpaRepository<ProductoFoto, Long> {

    /** Solo ids, para no cargar los bytes de las imágenes al listar. */
    @Query("select f.id from ProductoFoto f where f.producto.id = :productoId order by f.orden, f.id")
    List<Long> idsPorProducto(Long productoId);

    Optional<ProductoFoto> findByIdAndProducto_Id(Long id, Long productoId);

    long countByProducto_Id(Long productoId);
}

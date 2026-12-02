package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.FotoPedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FotoPedidoRepository extends JpaRepository<FotoPedido, Long> {

    /** Solo los ids, para no traer los bytes de las imágenes al listar. */
    @Query("select f.id from FotoPedido f where f.pedido.id = :pedidoId order by f.id")
    List<Long> idsPorPedido(Long pedidoId);

    /** Una foto solo se entrega si pertenece al pedido del código de seguimiento indicado. */
    Optional<FotoPedido> findByIdAndPedido_CodigoSeguimiento(Long id, UUID codigoSeguimiento);
}

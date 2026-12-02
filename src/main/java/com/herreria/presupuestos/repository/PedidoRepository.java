package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Optional<Pedido> findByCodigoSeguimiento(UUID codigoSeguimiento);

    List<Pedido> findByEstadoOrderByFechaCreacionDesc(EstadoPedido estado);

    List<Pedido> findAllByOrderByFechaCreacionDesc();

    long countByEstado(EstadoPedido estado);

    boolean existsByCodigoSeguimiento(UUID codigoSeguimiento);
}

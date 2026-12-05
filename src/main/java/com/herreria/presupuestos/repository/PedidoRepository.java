package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.model.EstadoPedido;
import com.herreria.presupuestos.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Optional<Pedido> findByCodigoSeguimiento(UUID codigoSeguimiento);

    List<Pedido> findByEstadoOrderByFechaCreacionDesc(EstadoPedido estado);

    List<Pedido> findAllByOrderByFechaCreacionDesc();

    long countByEstado(EstadoPedido estado);

    boolean existsByCodigoSeguimiento(UUID codigoSeguimiento);

    List<Pedido> findByCodigoSeguimientoIn(java.util.Collection<UUID> codigos);

    List<Pedido> findTop5ByOrderByFechaCreacionDesc();

    /** Suma del precio (el final si ya lo hay, si no el estimado) de los pedidos en esos estados. */
    @Query("select coalesce(sum(coalesce(p.precioFinal, p.precioEstimado)), 0) from Pedido p where p.estado in :estados")
    java.math.BigDecimal sumaPrecios(java.util.Collection<EstadoPedido> estados);

    /** Igual que la anterior, pero solo de pedidos creados desde cierta fecha (por ejemplo, el mes actual). */
    @Query("select coalesce(sum(coalesce(p.precioFinal, p.precioEstimado)), 0) from Pedido p where p.estado in :estados and p.fechaCreacion >= :desde")
    java.math.BigDecimal sumaPreciosDesde(java.util.Collection<EstadoPedido> estados, java.time.LocalDateTime desde);

    /** Trabajos más pedidos: [nombre, cantidad], del más al menos pedido. */
    @Query("select p.productoNombre, count(p) from Pedido p group by p.productoNombre order by count(p) desc, p.productoNombre")
    List<Object[]> masPedidos(org.springframework.data.domain.Pageable limite);
}

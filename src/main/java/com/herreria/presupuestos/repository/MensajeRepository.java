package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.dto.MensajeDto;
import com.herreria.presupuestos.model.AutorMensaje;
import com.herreria.presupuestos.model.Mensaje;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MensajeRepository extends JpaRepository<Mensaje, Long> {

    String DTO = """
            select new com.herreria.presupuestos.dto.MensajeDto(
                m.id, m.autor, m.tipo, m.texto, m.tieneFoto, m.monto, m.fecha, m.pedido.estado)
            from Mensaje m""";

    /** Los últimos mensajes del pedido (del más nuevo al más viejo). */
    @Query(DTO + " where m.pedido.id = :pedidoId order by m.id desc")
    List<MensajeDto> ultimos(Long pedidoId, Pageable limite);

    /** Mensajes posteriores a uno dado: sirve para completar lo que se perdió al reconectar. */
    @Query(DTO + " where m.pedido.id = :pedidoId and m.id > :despuesDe order by m.id asc")
    List<MensajeDto> despuesDe(Long pedidoId, Long despuesDe, Pageable limite);

    Optional<Mensaje> findByIdAndPedido_Id(Long id, Long pedidoId);

    long countByAutorAndLeidoFalse(AutorMensaje autor);

    long countByPedido_IdAndAutorAndLeidoFalse(Long pedidoId, AutorMensaje autor);

    @Query("select m.pedido.id, count(m) from Mensaje m where m.autor = :autor and m.leido = false group by m.pedido.id")
    List<Object[]> noLeidosPorPedido(AutorMensaje autor);

    @Modifying
    @Query("update Mensaje m set m.leido = true where m.pedido.id = :pedidoId and m.autor = :autor and m.leido = false")
    int marcarLeidos(Long pedidoId, AutorMensaje autor);

    /** Para frenar el spam: mensajes de un autor en un pedido desde cierto momento. */
    long countByPedido_IdAndAutorAndFechaAfter(Long pedidoId, AutorMensaje autor, LocalDateTime desde);

    long countByPedido_IdAndTieneFotoTrue(Long pedidoId);
}

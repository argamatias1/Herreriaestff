package com.herreria.presupuestos.repository;

import com.herreria.presupuestos.dto.HerreriaPublicaDto;
import com.herreria.presupuestos.model.Herreria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface HerreriaRepository extends JpaRepository<Herreria, Long> {

    /** Proyección liviana: no carga la imagen del logo en cada página. */
    @Query("""
            select new com.herreria.presupuestos.dto.HerreriaPublicaDto(
                h.nombre, h.zonaTrabajo, h.telefonoWhatsapp,
                case when h.logoContentType is null then false else true end,
                h.diasValidezPresupuesto, h.condicionesPago)
            from Herreria h where h.id = :id""")
    Optional<HerreriaPublicaDto> publica(Long id);
}

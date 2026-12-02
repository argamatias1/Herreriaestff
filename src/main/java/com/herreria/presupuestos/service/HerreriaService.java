package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.HerreriaPublicaDto;
import com.herreria.presupuestos.model.Herreria;
import com.herreria.presupuestos.repository.HerreriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HerreriaService {

    private final HerreriaRepository herreriaRepository;

    /** Para el encabezado de las páginas. Vacío mientras el herrero no completó sus datos. */
    public Optional<HerreriaPublicaDto> publica() {
        return herreriaRepository.publica(Herreria.ID_UNICO);
    }

    /** Entidad completa (con logo): solo para el panel y el PDF. */
    public Optional<Herreria> obtener() {
        return herreriaRepository.findById(Herreria.ID_UNICO);
    }
}

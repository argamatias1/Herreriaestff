package com.herreria.presupuestos.service;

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

    /** Vacío mientras el herrero no completó sus datos (primer ingreso en prod). */
    public Optional<Herreria> obtener() {
        return herreriaRepository.findById(Herreria.ID_UNICO);
    }
}

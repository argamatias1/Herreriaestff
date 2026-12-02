package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.ConfiguracionGeneral;
import com.herreria.presupuestos.repository.ConfiguracionGeneralRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConfiguracionService {

    private final ConfiguracionGeneralRepository repository;

    /** Si el herrero todavía no la cargó, se usan los valores por defecto (sin margen, redondeo a 100). */
    public ConfiguracionGeneral obtener() {
        return repository.findById(ConfiguracionGeneral.ID_UNICO).orElseGet(ConfiguracionGeneral::new);
    }
}

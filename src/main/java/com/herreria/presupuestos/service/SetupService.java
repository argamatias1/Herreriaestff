package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.ConfiguracionGeneral;
import com.herreria.presupuestos.model.Herreria;
import com.herreria.presupuestos.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Primer ingreso guiado: en producción la base arranca vacía y el herrero debe completar,
 * en orden, los datos del negocio, los materiales, las terminaciones y sus primeros productos.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SetupService {

    public record Paso(int numero, String titulo, String descripcion, String url, boolean completo) {
    }

    private final HerreriaRepository herreriaRepository;
    private final ConfiguracionGeneralRepository configuracionRepository;
    private final MaterialRepository materialRepository;
    private final TerminacionRepository terminacionRepository;
    private final ProductoRepository productoRepository;

    public List<Paso> pasos() {
        boolean negocio = herreriaRepository.existsById(Herreria.ID_UNICO)
                && configuracionRepository.existsById(ConfiguracionGeneral.ID_UNICO);
        return List.of(
                new Paso(1, "Tu herrería", "Nombre, WhatsApp, zona, margen de ganancia y redondeo.", "/panel/negocio", negocio),
                new Paso(2, "Materiales", "Cargá los materiales que usás y sus precios.", "/panel/materiales", materialRepository.count() > 0),
                new Paso(3, "Terminaciones", "Antióxido, pintura, galvanizado...", "/panel/terminaciones", terminacionRepository.count() > 0),
                new Paso(4, "Productos", "Los trabajos que el cliente puede pedir.", "/panel/productos", productoRepository.count() > 0));
    }

    public Optional<Paso> primerPendiente() {
        return pasos().stream().filter(p -> !p.completo()).findFirst();
    }
}

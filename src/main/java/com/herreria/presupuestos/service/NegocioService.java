package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.NegocioForm;
import com.herreria.presupuestos.model.ConfiguracionGeneral;
import com.herreria.presupuestos.model.Herreria;
import com.herreria.presupuestos.repository.ConfiguracionGeneralRepository;
import com.herreria.presupuestos.repository.HerreriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NegocioService {

    private static final long MAX_LOGO_BYTES = 1024 * 1024;

    private final HerreriaRepository herreriaRepository;
    private final ConfiguracionGeneralRepository configuracionRepository;
    private final ValidadorFotos validadorImagenes;

    @Transactional(readOnly = true)
    public NegocioForm formulario() {
        NegocioForm f = new NegocioForm();
        herreriaRepository.findById(Herreria.ID_UNICO).ifPresent(h -> {
            f.setNombre(h.getNombre());
            f.setTelefonoWhatsapp(h.getTelefonoWhatsapp());
            f.setZonaTrabajo(h.getZonaTrabajo());
            f.setDiasValidezPresupuesto(h.getDiasValidezPresupuesto());
            f.setCondicionesPago(h.getCondicionesPago());
            f.setTieneLogo(h.getLogoContentType() != null);
        });
        configuracionRepository.findById(ConfiguracionGeneral.ID_UNICO).ifPresent(c -> {
            f.setMargenGananciaPct(c.getMargenGananciaPct());
            f.setRedondeo(c.getRedondeo());
        });
        return f;
    }

    /** Indica si ya hay un logo cargado (para mostrar el estado actual cuando el formulario vuelve con errores). */
    @Transactional(readOnly = true)
    public boolean tieneLogo() {
        return herreriaRepository.publica(Herreria.ID_UNICO).map(h -> h.tieneLogo()).orElse(false);
    }

    @Transactional
    public void guardar(NegocioForm f) {
        Herreria h = herreriaRepository.findById(Herreria.ID_UNICO).orElseGet(Herreria::new);
        h.setNombre(f.getNombre().trim());
        h.setTelefonoWhatsapp(soloDigitos(f.getTelefonoWhatsapp()));
        h.setZonaTrabajo(vacioANulo(f.getZonaTrabajo()));
        h.setDiasValidezPresupuesto(f.getDiasValidezPresupuesto());
        h.setCondicionesPago(vacioANulo(f.getCondicionesPago()));

        if (f.getLogo() != null && !f.getLogo().isEmpty()) {
            var imagen = validadorImagenes.validarUna(f.getLogo(), MAX_LOGO_BYTES, "logo", java.util.Set.of("image/jpeg", "image/png"));   // el PDF no lee WebP
            h.setLogo(imagen.datos());
            h.setLogoContentType(imagen.contentType());
        } else if (f.isQuitarLogo()) {
            h.setLogo(null);
            h.setLogoContentType(null);
        }
        herreriaRepository.save(h);

        ConfiguracionGeneral c = configuracionRepository.findById(ConfiguracionGeneral.ID_UNICO)
                .orElseGet(ConfiguracionGeneral::new);
        c.setMargenGananciaPct(f.getMargenGananciaPct());
        c.setRedondeo(f.getRedondeo());
        configuracionRepository.save(c);
    }

    @Transactional(readOnly = true)
    public java.util.Optional<Herreria> logo() {
        return herreriaRepository.findById(Herreria.ID_UNICO).filter(h -> h.getLogo() != null);
    }

    private String soloDigitos(String telefono) {
        if (telefono == null) {
            return null;
        }
        String digitos = telefono.replaceAll("\\D", "");
        return digitos.isEmpty() ? null : digitos;
    }

    private String vacioANulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

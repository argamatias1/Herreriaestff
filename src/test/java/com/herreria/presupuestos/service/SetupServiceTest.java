package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.ConfiguracionGeneral;
import com.herreria.presupuestos.model.Herreria;
import com.herreria.presupuestos.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SetupServiceTest {

    @Mock HerreriaRepository herreria;
    @Mock ConfiguracionGeneralRepository config;
    @Mock MaterialRepository materiales;
    @Mock TerminacionRepository terminaciones;
    @Mock ProductoRepository productos;
    @InjectMocks SetupService setup;

    @Test
    void conLaBaseVaciaElPrimerPasoPendienteEsElNegocio() {
        assertThat(setup.pasos()).hasSize(4).noneMatch(SetupService.Paso::completo);
        assertThat(setup.primerPendiente().orElseThrow().url()).isEqualTo("/panel/negocio");
    }

    @Test
    void avanzaPasoAPasoEnElOrdenIndicado() {
        when(herreria.existsById(Herreria.ID_UNICO)).thenReturn(true);
        when(config.existsById(ConfiguracionGeneral.ID_UNICO)).thenReturn(true);
        assertThat(setup.primerPendiente().orElseThrow().url()).isEqualTo("/panel/materiales");

        when(materiales.count()).thenReturn(3L);
        assertThat(setup.primerPendiente().orElseThrow().url()).isEqualTo("/panel/terminaciones");

        when(terminaciones.count()).thenReturn(2L);
        assertThat(setup.primerPendiente().orElseThrow().url()).isEqualTo("/panel/productos");

        when(productos.count()).thenReturn(1L);
        assertThat(setup.primerPendiente()).isEmpty();
    }

    @Test
    void elNegocioNoEstaCompletoSiFaltaLaConfiguracionDePrecios() {
        when(herreria.existsById(Herreria.ID_UNICO)).thenReturn(true);
        assertThat(setup.pasos().get(0).completo()).isFalse();
    }
}

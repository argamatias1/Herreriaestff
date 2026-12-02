package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.ProductoCatalogoDto;
import com.herreria.presupuestos.model.Producto;
import com.herreria.presupuestos.model.UnidadMedida;
import com.herreria.presupuestos.repository.ProductoFotoRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogoServiceTest {

    @Mock
    ProductoRepository productoRepository;

    @Mock
    ProductoFotoRepository fotoRepository;

    @InjectMocks
    CatalogoService catalogoService;

    @Test
    void convierteLosProductosActivosAlDtoDelCatalogo() {
        Producto p = new Producto();
        p.setId(7L);
        p.setNombre("Reja de ventana");
        p.setCategoria("Rejas");
        p.setUnidadMedida(UnidadMedida.M2);
        when(productoRepository.findByActivoTrueOrderByOrdenAscNombreAsc()).thenReturn(List.of(p));

        List<ProductoCatalogoDto> resultado = catalogoService.productosActivos();

        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).nombre()).isEqualTo("Reja de ventana");
        assertThat(resultado.get(0).unidad()).isEqualTo("por m²");
    }

    @Test
    void sinProductosDevuelveListaVacia() {
        when(productoRepository.findByActivoTrueOrderByOrdenAscNombreAsc()).thenReturn(List.of());

        assertThat(catalogoService.productosActivos()).isEmpty();
    }
}

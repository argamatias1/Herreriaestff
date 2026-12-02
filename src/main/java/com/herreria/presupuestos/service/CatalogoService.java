package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.ProductoCatalogoDto;
import com.herreria.presupuestos.repository.ProductoFotoRepository;
import com.herreria.presupuestos.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Catálogo que ve el cliente: se arma solo con los productos activos que cargó el herrero. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogoService {

    private final ProductoRepository productoRepository;
    private final ProductoFotoRepository fotoRepository;

    public List<ProductoCatalogoDto> productosActivos() {
        return productoRepository.findByActivoTrueOrderByOrdenAscNombreAsc().stream()
                .map(p -> ProductoCatalogoDto.desde(p, fotoRepository.idsPorProducto(p.getId())))
                .toList();
    }
}

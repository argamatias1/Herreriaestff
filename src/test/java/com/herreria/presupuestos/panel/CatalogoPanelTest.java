package com.herreria.presupuestos.panel;

import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Materiales, terminaciones y productos desde el panel, con los datos de ejemplo de dev. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "HERRERO")
@Transactional
class CatalogoPanelTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @Autowired MockMvc mvc;
    @Autowired MaterialRepository materiales;
    @Autowired TerminacionRepository terminaciones;
    @Autowired ProductoRepository productos;
    @Autowired ProductoFotoRepository fotos;
    @Autowired HistorialPrecioRepository historial;

    private Material material(String nombre) {
        return materiales.findAll().stream().filter(m -> m.getNombre().equals(nombre)).findFirst().orElseThrow();
    }

    private Producto producto(String nombre) {
        return productos.findAll().stream().filter(p -> p.getNombre().equals(nombre)).findFirst().orElseThrow();
    }

    private MockHttpServletRequestBuilder productoSimple(String nombre) {
        return productoSimple(nombre, "M2");
    }

    private MockHttpServletRequestBuilder productoSimple(String nombre, String unidad) {
        return post("/panel/productos").with(csrf())
                .param("nombre", nombre).param("modoCalculo", "SIMPLE").param("unidadMedida", unidad)
                .param("precioUnitario", "1000").param("medidaMinima", "1").param("cargoFijo", "0").param("activo", "true");
    }

    // ------------------------------------------------------------ materiales

    @Test
    void laTablaDeMaterialesMarcaEnAmarilloLosDesactualizados() throws Exception {
        // en los datos de ejemplo, Planchuela y Hierro redondo tienen 40 y 45 días
        assertThat(material("Planchuela 1 1/4").isDesactualizado()).isTrue();
        assertThat(material("Caño 20x20").isDesactualizado()).isFalse();
        String html = mvc.perform(get("/panel/materiales")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html.split("fila-aviso", -1).length - 1).isEqualTo(2);
        assertThat(html).contains("hace 40 días");
    }

    @Test
    void editarElPrecioActualizaLaFechaYDejaHistorial() throws Exception {
        Material m = material("Planchuela 1 1/4");
        long antes = historial.count();

        mvc.perform(post("/panel/materiales/" + m.getId()).with(csrf())
                        .param("nombre", m.getNombre()).param("unidadCompra", "BARRA")
                        .param("contenidoUnidadCompra", "6").param("precio", "9000"))
                .andExpect(redirectedUrl("/panel/materiales"));

        Material actualizado = materiales.findById(m.getId()).orElseThrow();
        assertThat(actualizado.getPrecio()).isEqualByComparingTo("9000");
        assertThat(actualizado.isDesactualizado()).isFalse();
        assertThat(historial.count()).isEqualTo(antes + 1);
        var h = historial.findTop200ByOrderByFechaDescIdDesc().get(0);
        assertThat(h.getPrecioAnterior()).isEqualByComparingTo("8200");
        assertThat(h.getPrecioNuevo()).isEqualByComparingTo("9000");
    }

    @Test
    void editarSinCambiarElPrecioNoTocaLaFechaNiElHistorial() throws Exception {
        Material m = material("Planchuela 1 1/4");
        LocalDateTime fecha = m.getFechaActualizacion();
        long antes = historial.count();

        mvc.perform(post("/panel/materiales/" + m.getId()).with(csrf())
                .param("nombre", "Planchuela 1 1/4 reforzada").param("unidadCompra", "BARRA")
                .param("contenidoUnidadCompra", "6").param("precio", "8200"));

        assertThat(materiales.findById(m.getId()).orElseThrow().getFechaActualizacion()).isEqualTo(fecha);
        assertThat(historial.count()).isEqualTo(antes);
    }

    @Test
    void confirmarPrecioQuitaElAvisoSinCambiarlo() throws Exception {
        Material m = material("Hierro redondo 10 mm");
        mvc.perform(post("/panel/materiales/" + m.getId() + "/confirmar-precio").with(csrf()));
        assertThat(materiales.findById(m.getId()).orElseThrow().isDesactualizado()).isFalse();
        assertThat(materiales.findById(m.getId()).orElseThrow().getPrecio()).isEqualByComparingTo("14500");
    }

    @Test
    void validaElFormularioDeMaterialEnEspanol() throws Exception {
        mvc.perform(post("/panel/materiales").with(csrf()).param("nombre", " ").param("unidadCompra", "BARRA")
                        .param("contenidoUnidadCompra", "0").param("precio", "abc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ingresá el nombre del material")))
                .andExpect(content().string(containsString("El contenido debe ser mayor a 0")))
                .andExpect(content().string(containsString("Ingresá un número válido")));
    }

    @Test
    void noPermiteBorrarUnMaterialQueUsaUnProducto() throws Exception {
        Material enUso = material("Caño 20x20");
        mvc.perform(post("/panel/materiales/" + enUso.getId() + "/eliminar").with(csrf()))
                .andExpect(flash().attribute("aviso", containsString("Reja de ventana")));
        assertThat(materiales.existsById(enUso.getId())).isTrue();
    }

    @Test
    void permiteBorrarUnMaterialSinUso() throws Exception {
        Material libre = material("Chapa N.º 18");
        mvc.perform(post("/panel/materiales/" + libre.getId() + "/eliminar").with(csrf()))
                .andExpect(flash().attribute("ok", "Material eliminado"));
        assertThat(materiales.existsById(libre.getId())).isFalse();
    }

    // ------------------------------------------------------------ terminaciones

    @Test
    void destildarActivaDesactivaLaTerminacion() throws Exception {
        Terminacion t = terminaciones.findAll().get(0);
        mvc.perform(post("/panel/terminaciones/" + t.getId()).with(csrf())
                        .param("nombre", t.getNombre()).param("tipoPrecio", t.getTipoPrecio().name())
                        .param("valor", t.getValor().toPlainString()).param("_activa", "on"))   // sin "activa" = destildado
                .andExpect(redirectedUrl("/panel/terminaciones"));
        assertThat(terminaciones.findById(t.getId()).orElseThrow().isActiva()).isFalse();
    }

    @Test
    void unaTerminacionInactivaNoSeOfreceAlCliente() throws Exception {
        Terminacion t = terminaciones.findAll().stream().filter(x -> x.getNombre().equals("Antióxido")).findFirst().orElseThrow();
        mvc.perform(post("/panel/terminaciones/" + t.getId() + "/activa").with(csrf()));
        mvc.perform(get("/pedir").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("\"nombre\":\"Antióxido\""))));
    }

    // ------------------------------------------------------------ productos

    @Test
    void creaUnProductoSimpleAlFinalDelOrden() throws Exception {
        mvc.perform(productoSimple("Puerta reja")).andExpect(status().is3xxRedirection());
        Producto nuevo = producto("Puerta reja");
        assertThat(nuevo.getModoCalculo()).isEqualTo(ModoCalculo.SIMPLE);
        assertThat(nuevo.getOrden()).isGreaterThan(producto("Pérgola").getOrden());
    }

    @Test
    void creaUnProductoPorMaterialesConSuLista() throws Exception {
        Material cano = material("Caño 40x40");
        mvc.perform(post("/panel/productos").with(csrf())
                        .param("nombre", "Pasamanos").param("modoCalculo", "MATERIALES").param("unidadMedida", "METRO_LINEAL")
                        .param("manoObraUnitaria", "20000").param("medidaMinima", "1").param("cargoFijo", "0")
                        .param("materiales[0].materialId", cano.getId().toString()).param("materiales[0].cantidad", "1.1")
                        .param("materiales[1].materialId", "").param("materiales[1].cantidad", "")   // fila vacía: se ignora
                        .param("terminacionIds", terminaciones.findAll().stream()
                                .filter(t -> t.getTipoPrecio() == TipoPrecioTerminacion.PORCENTAJE).findFirst().orElseThrow().getId().toString()))
                .andExpect(status().is3xxRedirection());

        Producto p = producto("Pasamanos");
        assertThat(p.getMateriales()).hasSize(1);
        assertThat(p.getMateriales().get(0).getCantidad()).isEqualByComparingTo("1.1");
        assertThat(p.getPrecioUnitario()).isNull();
        assertThat(p.getManoObraUnitaria()).isEqualByComparingTo("20000");
    }

    @Test
    void exigeElPrecioEnModoSimpleYMaterialesEnModoMateriales() throws Exception {
        mvc.perform(post("/panel/productos").with(csrf())
                        .param("nombre", "X").param("modoCalculo", "SIMPLE").param("unidadMedida", "M2")
                        .param("medidaMinima", "0").param("cargoFijo", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ingresá el precio por m²")));

        mvc.perform(post("/panel/productos").with(csrf())
                        .param("nombre", "X").param("modoCalculo", "MATERIALES").param("unidadMedida", "M2")
                        .param("manoObraUnitaria", "100").param("medidaMinima", "0").param("cargoFijo", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Agregá al menos un material")));
        assertThat(productos.findAll().stream().anyMatch(p -> p.getNombre().equals("X"))).isFalse();
    }

    @Test
    void validaCantidadesYMaterialesRepetidos() throws Exception {
        Material cano = material("Caño 40x40");
        mvc.perform(post("/panel/productos").with(csrf())
                        .param("nombre", "X").param("modoCalculo", "MATERIALES").param("unidadMedida", "M2")
                        .param("manoObraUnitaria", "100").param("medidaMinima", "0").param("cargoFijo", "0")
                        .param("materiales[0].materialId", cano.getId().toString()).param("materiales[0].cantidad", "0")
                        .param("materiales[1].materialId", cano.getId().toString()).param("materiales[1].cantidad", "2"))
                .andExpect(content().string(containsString("Ingresá la cantidad (mayor a 0)")))
                .andExpect(content().string(containsString("Ese material ya está en la lista")));
    }

    @Test
    void rechazaTerminacionPorM2EnUnTrabajoMedidoEnEscalones() throws Exception {
        Terminacion porM2 = terminaciones.findAll().stream().filter(t -> t.getTipoPrecio() == TipoPrecioTerminacion.POR_M2).findFirst().orElseThrow();
        mvc.perform(productoSimple("Escalera", "ESCALON")
                        .param("terminacionIds", porM2.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("se cobra por m²")));
    }

    @Test
    void editarCambiandoDeModoLimpiaLoQueYaNoCorresponde() throws Exception {
        Producto reja = producto("Reja de ventana");
        mvc.perform(post("/panel/productos/" + reja.getId()).with(csrf())
                        .param("nombre", "Reja de ventana").param("modoCalculo", "SIMPLE").param("unidadMedida", "M2")
                        .param("precioUnitario", "70000").param("medidaMinima", "0.5").param("cargoFijo", "0").param("activo", "true"))
                .andExpect(status().is3xxRedirection());

        Producto editada = productos.findById(reja.getId()).orElseThrow();
        assertThat(editada.getPrecioUnitario()).isEqualByComparingTo("70000");
        assertThat(editada.getManoObraUnitaria()).isNull();
        assertThat(editada.getMateriales()).isEmpty();
        assertThat(editada.getTerminaciones()).isEmpty();      // no se envió ninguna terminación
    }

    @Test
    void cambiarElPrecioDeUnProductoQuedaEnElHistorial() throws Exception {
        Producto porton = producto("Portón corredizo");
        mvc.perform(post("/panel/productos/" + porton.getId()).with(csrf())
                .param("nombre", "Portón corredizo").param("modoCalculo", "SIMPLE").param("unidadMedida", "M2")
                .param("precioUnitario", "200000").param("medidaMinima", "4").param("cargoFijo", "120000").param("activo", "true"));

        var h = historial.findTop200ByOrderByFechaDescIdDesc().get(0);
        assertThat(h.getEntidadNombre()).contains("Portón corredizo");
        assertThat(h.getPrecioAnterior()).isEqualByComparingTo("185000");
        assertThat(h.getPrecioNuevo()).isEqualByComparingTo("200000");
        assertThat(historial.count()).isEqualTo(1);     // el cargo fijo no cambió: no se registra
    }

    @Test
    void duplicaUnProductoComoInactivoConSusMateriales() throws Exception {
        Producto reja = producto("Reja de ventana");
        mvc.perform(post("/panel/productos/" + reja.getId() + "/duplicar").with(csrf())).andExpect(status().is3xxRedirection());

        Producto copia = producto("Reja de ventana (copia)");
        assertThat(copia.isActivo()).isFalse();
        assertThat(copia.getMateriales()).hasSize(2);
        assertThat(copia.getTerminaciones()).hasSize(reja.getTerminaciones().size());
        assertThat(copia.getOrden()).isGreaterThan(reja.getOrden());
        assertThat(copia.getId()).isNotEqualTo(reja.getId());
    }

    @Test
    void activaYDesactivaUnProducto() throws Exception {
        Producto p = producto("Pérgola");
        mvc.perform(post("/panel/productos/" + p.getId() + "/activo").with(csrf()));
        assertThat(productos.findById(p.getId()).orElseThrow().isActivo()).isTrue();
        mvc.perform(post("/panel/productos/" + p.getId() + "/activo").with(csrf()));
        assertThat(productos.findById(p.getId()).orElseThrow().isActivo()).isFalse();
    }

    @Test
    void reordenaSubiendoYBajando() throws Exception {
        List<Producto> antes = productos.findAllByOrderByOrdenAscNombreAsc();
        Long primero = antes.get(0).getId(), segundo = antes.get(1).getId();

        mvc.perform(post("/panel/productos/" + primero + "/bajar").with(csrf()));
        List<Producto> despues = productos.findAllByOrderByOrdenAscNombreAsc();
        assertThat(despues.get(0).getId()).isEqualTo(segundo);
        assertThat(despues.get(1).getId()).isEqualTo(primero);

        mvc.perform(post("/panel/productos/" + primero + "/subir").with(csrf()));
        assertThat(productos.findAllByOrderByOrdenAscNombreAsc().get(0).getId()).isEqualTo(primero);

        // subir el primero no hace nada ni rompe
        mvc.perform(post("/panel/productos/" + primero + "/subir").with(csrf())).andExpect(status().is3xxRedirection());
        assertThat(productos.findAllByOrderByOrdenAscNombreAsc().get(0).getId()).isEqualTo(primero);
    }

    @Test
    void subeYEliminaFotosDeEjemploYElClienteLasVe() throws Exception {
        Producto p = producto("Portón corredizo");
        mvc.perform(multipart("/panel/productos/" + p.getId() + "/fotos").file(new MockMultipartFile("fotos", "porton.png", "image/png", PNG)).with(csrf()))
                .andExpect(flash().attribute("ok", "Fotos agregadas"));
        Long fotoId = fotos.idsPorProducto(p.getId()).get(0);

        mvc.perform(get("/producto-foto/" + fotoId).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"));
        mvc.perform(get("/").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(content().string(containsString("/producto-foto/" + fotoId)));

        mvc.perform(post("/panel/productos/" + p.getId() + "/fotos/" + fotoId + "/eliminar").with(csrf()));
        assertThat(fotos.idsPorProducto(p.getId())).isEmpty();
    }

    @Test
    void rechazaFotosQueNoSonImagenYElExcesoDeFotos() throws Exception {
        Producto p = producto("Portón corredizo");
        mvc.perform(multipart("/panel/productos/" + p.getId() + "/fotos")
                        .file(new MockMultipartFile("fotos", "x.png", "image/png", "texto".getBytes())).with(csrf()))
                .andExpect(flash().attribute("aviso", containsString("no es una imagen válida")));
        assertThat(fotos.idsPorProducto(p.getId())).isEmpty();

        var req = multipart("/panel/productos/" + p.getId() + "/fotos");
        for (int i = 0; i < 7; i++) req.file(new MockMultipartFile("fotos", "f" + i + ".png", "image/png", PNG));
        mvc.perform(req.with(csrf())).andExpect(flash().attribute("aviso", containsString("hasta 6 fotos")));
    }

    // ------------------------------------------------------------ vista previa

    @Test
    void laVistaPreviaCalculaConLosDatosDelFormularioSinGuardar() throws Exception {
        Material cano = material("Caño 20x20");
        long productosAntes = productos.count();
        // caño 9500/6 × 3,5 = 5.541,67/m² × 3 m² = 16.625 + mano de obra 114.000 = 130.625 → +20 % = 156.750 → 156.800
        mvc.perform(post("/panel/api/productos/vista-previa").with(csrf())
                        .param("nombre", "Sin guardar").param("modoCalculo", "MATERIALES").param("unidadMedida", "M2")
                        .param("manoObraUnitaria", "38000").param("medidaMinima", "0.5").param("cargoFijo", "0")
                        .param("materiales[0].materialId", cano.getId().toString()).param("materiales[0].cantidad", "3.5")
                        .param("pvAncho", "2").param("pvAlto", "1.5").param("pvCantidad", "1"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.total").value(156800))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.subtotal").value(130625.0))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.margen").value(26125.0));
        assertThat(productos.count()).isEqualTo(productosAntes);
    }

    @Test
    void laVistaPreviaAvisaSiFaltanDatos() throws Exception {
        mvc.perform(post("/panel/api/productos/vista-previa").with(csrf())
                        .param("modoCalculo", "SIMPLE").param("unidadMedida", "M2").param("pvAncho", "2").param("pvAlto", "2"))
                .andExpect(status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.mensaje").value(containsString("Ingresá el precio")));
    }

    @Test
    void elFormularioDeProductoSeRenderizaParaNuevoYParaEditar() throws Exception {
        mvc.perform(get("/panel/productos/nuevo")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Vista previa")))
                .andExpect(content().string(containsString("Guardá el producto para poder agregarle fotos")));
        mvc.perform(get("/panel/productos/" + producto("Reja de ventana").getId())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Caño 20x20")))
                .andExpect(content().string(containsString("Fotos de trabajos hechos")));
        mvc.perform(get("/panel/productos")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Portón corredizo")));
    }
}

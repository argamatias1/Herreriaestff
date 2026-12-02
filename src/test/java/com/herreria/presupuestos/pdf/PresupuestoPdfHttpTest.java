package com.herreria.presupuestos.pdf;

import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.HerreriaRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.service.PedidoPanelService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PresupuestoPdfHttpTest {

    @Autowired MockMvc mvc;
    @Autowired PedidoRepository pedidos;
    @Autowired PedidoPanelService panel;
    @Autowired HerreriaRepository herreria;

    Pedido pedido;

    @BeforeEach
    void crearPedido() {
        pedido = new Pedido();
        pedido.setProductoNombre("Portón corredizo");
        pedido.setUnidadMedida(UnidadMedida.M2);
        pedido.setAncho(new BigDecimal("2"));
        pedido.setAlto(new BigDecimal("3"));
        pedido.setClienteNombre("Laura Díaz");
        pedido.setClienteTelefono("11 4444-1111");
        pedido.setTerminacionNombre("Pintura sintética");
        pedido.setPrecioEstimado(new BigDecimal("1476000"));
        pedido.setSnapshotDesglose("{\"unidad\":\"M2\",\"total\":1476000,\"margen\":246000,\"subtotal\":1230000,"
                + "\"lineas\":[{\"concepto\":\"Trabajo (materiales y mano de obra)\",\"monto\":1332000},{\"concepto\":\"Cargo fijo\",\"monto\":144000}]}");
        pedido = pedidos.save(pedido);
    }

    private String codigo() {
        return pedido.getCodigoSeguimiento().toString();
    }

    private String textoDe(byte[] pdf) throws Exception {
        PdfReader r = new PdfReader(pdf);
        String t = new PdfTextExtractor(r).getTextFromPage(1).replaceAll("\\s+", " ");
        r.close();
        return t;
    }

    // ---------------------------------------------------------------- cliente

    @Test
    void elClienteNoPuedeBajarElPdfHastaQueElHerreroEnvieElPresupuesto() throws Exception {
        mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf")).andExpect(status().isNotFound());

        // un precio final cargado pero NO enviado tampoco se le muestra
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));
        mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf")).andExpect(status().isNotFound());
        mvc.perform(get("/seguimiento/" + codigo())).andExpect(content().string(not(containsString("Descargar presupuesto (PDF)"))));
    }

    @Test
    void elClienteBajaElPdfConSuCodigoCuandoYaSeLoEnviaron() throws Exception {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        byte[] pdf = mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("presupuesto-" + String.format("%06d", pedido.getId()) + ".pdf")))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn().getResponse().getContentAsByteArray();

        String t = textoDe(pdf);
        assertThat(t).contains("Laura Díaz").contains("Portón corredizo").contains("2 × 3 m").contains("$ 1.500.000");
        // el margen NO aparece en el PDF del cliente
        assertThat(t).doesNotContain("Margen").doesNotContain("246.000").doesNotContain("1.230.000");
        mvc.perform(get("/seguimiento/" + codigo())).andExpect(content().string(containsString("Descargar presupuesto (PDF)")));
    }

    @Test
    void siElPrecioFinalDifiereDelEstimadoElPdfAgregaUnRenglonDeAjusteYSumaElTotal() throws Exception {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));    // estimado 1.476.000 → ajuste +24.000
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        String t = textoDe(mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf")).andReturn().getResponse().getContentAsByteArray());

        assertThat(t).contains("Ajuste según relevamiento del trabajo").contains("$ 24.000")
                .contains("$ 1.332.000").contains("$ 144.000").contains("$ 1.500.000");
    }

    @Test
    void elPdfSeguraElPrecioDelMomentoSiLuegoCambiaElCatalogo() throws Exception {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1476000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        String t = textoDe(mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf")).andReturn().getResponse().getContentAsByteArray());

        assertThat(t).doesNotContain("Ajuste según relevamiento");     // coincide con el estimado: sin ajuste
    }

    @Test
    void unPedidoSinDesgloseGuardadoSigueDandoUnPdfConElTotal() throws Exception {
        pedido.setSnapshotDesglose(null);
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("80000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        String t = textoDe(mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf")).andReturn().getResponse().getContentAsByteArray());

        assertThat(t).contains("Trabajo: Portón corredizo").contains("$ 80.000");
    }

    @Test
    void conUnPresupuestoRechazadoElClienteYaNoLoBaja() throws Exception {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);
        panel.cambiarEstado(pedido.getId(), EstadoPedido.RECHAZADO);

        mvc.perform(get("/seguimiento/" + codigo() + "/presupuesto.pdf")).andExpect(status().isNotFound());
    }

    @Test
    void elCodigoDeOtroPedidoOUnoInvalidoNoSirve() throws Exception {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        mvc.perform(get("/seguimiento/" + java.util.UUID.randomUUID() + "/presupuesto.pdf")).andExpect(status().isNotFound());
        mvc.perform(get("/seguimiento/basura/presupuesto.pdf")).andExpect(status().isNotFound());
        mvc.perform(get("/seguimiento/" + pedido.getId() + "/presupuesto.pdf")).andExpect(status().isNotFound());   // el id no es una llave
    }

    // ---------------------------------------------------------------- herrero

    @Test
    void elPanelExigeSesionParaElPdf() throws Exception {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));
        mvc.perform(get("/panel/pedidos/" + pedido.getId() + "/presupuesto.pdf")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elHerreroBajaElPdfAunqueTodaviaNoSeLoHayaEnviadoAlCliente() throws Exception {
        mvc.perform(get("/panel/pedidos/" + pedido.getId() + "/presupuesto.pdf")).andExpect(status().isNotFound());   // sin precio final

        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));
        byte[] pdf = mvc.perform(get("/panel/pedidos/" + pedido.getId() + "/presupuesto.pdf"))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(textoDe(pdf)).contains("$ 1.500.000");
        mvc.perform(get("/panel/pedidos/" + pedido.getId())).andExpect(content().string(containsString("Descargar PDF del presupuesto")));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void elPdfUsaLosDatosYElLogoDeLaHerreria() throws Exception {
        // dev trae "Herrería Don Ramón" con condiciones de pago; se le agrega un logo PNG real
        byte[] png = java.util.Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");
        Herreria h = herreria.findById(Herreria.ID_UNICO).orElseThrow();
        h.setLogo(png);
        h.setLogoContentType("image/png");
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("1500000"));

        byte[] pdf = mvc.perform(get("/panel/pedidos/" + pedido.getId() + "/presupuesto.pdf")).andReturn().getResponse().getContentAsByteArray();

        assertThat(textoDe(pdf)).contains("Herrería Don Ramón").contains("50% de seña para comenzar y el saldo contra entrega").contains("válido por 15 días");
        var recursos = new PdfReader(pdf).getPageN(1).getAsDict(org.openpdf.text.pdf.PdfName.RESOURCES);
        assertThat(recursos.getAsDict(org.openpdf.text.pdf.PdfName.XOBJECT)).as("la página tiene una imagen (el logo)").isNotNull();
    }

    // ---------------------------------------------------------------- logo del negocio (solo JPG o PNG)

    @Test
    @WithMockUser(roles = "HERRERO")
    void elLogoSoloAceptaJpgOPngPorqueElPdfNoLeeWebp() throws Exception {
        byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 1};
        mvc.perform(multipart("/panel/negocio").file(new MockMultipartFile("logo", "logo.webp", "image/webp", webp)).with(csrf())
                        .param("nombre", "Herrería").param("diasValidezPresupuesto", "15")
                        .param("margenGananciaPct", "20").param("redondeo", "100"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("solo se aceptan JPEG o PNG")));
    }
}

package com.herreria.presupuestos.pdf;

import com.herreria.presupuestos.config.Formato;
import com.herreria.presupuestos.dto.DatosPresupuesto;
import com.herreria.presupuestos.dto.LineaDesglose;
import com.herreria.presupuestos.service.PresupuestoPdfGenerador;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Genera PDFs de verdad y lee su texto para comprobar el contenido. No necesita base de datos. */
class PresupuestoPdfGeneradorTest {

    PresupuestoPdfGenerador generador = new PresupuestoPdfGenerador(new Formato());

    private DatosPresupuesto datos(byte[] logo, String descripcion, List<LineaDesglose> lineas) {
        return new DatosPresupuesto("000123", LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 17), 15,
                "Herrería Don Ramón", "5491155550000", "Zona Oeste y CABA", logo,
                "50% de seña y el saldo contra entrega",
                "Laura Díaz", "11 4444-1111", "Morón",
                "Portón corredizo", "2 × 3 m", "Pintura sintética", descripcion,
                lineas, new BigDecimal("1500000"));
    }

    private List<LineaDesglose> lineasNormales() {
        return List.of(new LineaDesglose("Trabajo (materiales y mano de obra)", new BigDecimal("1330000")),
                new LineaDesglose("Cargo fijo", new BigDecimal("170000")));
    }

    /** Texto de todas las páginas del PDF, con los espacios normalizados. */
    private String texto(byte[] pdf) throws Exception {
        PdfReader lector = new PdfReader(pdf);
        PdfTextExtractor extractor = new PdfTextExtractor(lector);
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lector.getNumberOfPages(); i++) {
            sb.append(extractor.getTextFromPage(i)).append('\n');
        }
        lector.close();
        return sb.toString().replaceAll("\\s+", " ");
    }

    private byte[] png() throws Exception {
        BufferedImage img = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 40; x++) for (int y = 0; y < 40; y++) img.setRGB(x, y, 0xFF7A2E);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void generaUnPdfValidoConTodosLosDatosDelPresupuesto() throws Exception {
        byte[] pdf = generador.generar(datos(null, "Portón para el garaje", lineasNormales()));

        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        String t = texto(pdf);
        assertThat(t).contains("Herrería Don Ramón").contains("Trabajamos en Zona Oeste y CABA").contains("5491155550000")
                .contains("PRESUPUESTO").contains("N.º 000123").contains("02/12/2026")
                .contains("Laura Díaz").contains("11 4444-1111").contains("Morón")
                .contains("Portón corredizo").contains("2 × 3 m").contains("Pintura sintética")
                .contains("Portón para el garaje")
                .contains("Trabajo (materiales y mano de obra)").contains("$ 1.330.000").contains("$ 170.000")
                .contains("TOTAL").contains("$ 1.500.000")
                .contains("válido por 15 días, hasta el 17/12/2026")
                .contains("50% de seña y el saldo contra entrega");
    }

    @Test
    void conLogoGeneraUnPdfMasGrandeQueSinLogo() throws Exception {
        byte[] sin = generador.generar(datos(null, null, lineasNormales()));
        byte[] con = generador.generar(datos(png(), null, lineasNormales()));

        assertThat(con.length).isGreaterThan(sin.length);
        assertThat(texto(con)).contains("Herrería Don Ramón");
    }

    @Test
    void unLogoDanadoNoImpideGenerarElPresupuesto() throws Exception {
        byte[] pdf = generador.generar(datos("esto no es una imagen".getBytes(), null, lineasNormales()));

        assertThat(texto(pdf)).contains("$ 1.500.000");
    }

    @Test
    void sinDescripcionNiTerminacionNiCondicionesNoDibujaEsasSecciones() throws Exception {
        DatosPresupuesto d = new DatosPresupuesto("000007", LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 20), 15,
                "Herrería", null, null, null, null, "Ana", "1155550000", null,
                "Reja", "1 m", null, null, List.of(new LineaDesglose("Trabajo: Reja", new BigDecimal("50000"))), new BigDecimal("50000"));

        String t = texto(generador.generar(d));

        assertThat(t).doesNotContain("Lo que pidió el cliente").doesNotContain("Terminación:")
                .doesNotContain("Condiciones de pago").doesNotContain("Zona:").doesNotContain("WhatsApp:");
        assertThat(t).contains("$ 50.000").contains("válido por 15 días");
    }

    @Test
    void unAjusteNegativoSeMuestraComoDescuento() throws Exception {
        var lineas = List.of(new LineaDesglose("Trabajo", new BigDecimal("1600000")),
                new LineaDesglose("Ajuste según relevamiento del trabajo", new BigDecimal("-100000")));

        assertThat(texto(generador.generar(datos(null, null, lineas)))).contains("Ajuste según relevamiento").contains("$ -100.000");
    }

    @Test
    void soportaTextosLargosYCaracteresRarosSinRomperse() throws Exception {
        String largo = ("Necesito una reja con diseño especial, ñandú, ¿se puede? ¡Sí! " + "x".repeat(40) + " ").repeat(60);
        byte[] pdf = generador.generar(datos(null, largo + " emoji 😀 flecha →", lineasNormales()));

        PdfReader lector = new PdfReader(pdf);
        assertThat(lector.getNumberOfPages()).isGreaterThanOrEqualTo(1);
        assertThat(texto(pdf)).contains("$ 1.500.000").contains("ñandú").contains("¿se puede?");
    }

    @Test
    void unaVezValidadoElPdfSePuedeAbrirDeNuevoConElLector() throws Exception {
        byte[] pdf = generador.generar(datos(png(), "Detalle", lineasNormales()));

        PdfReader lector = new PdfReader(pdf);
        assertThat(lector.getInfo().get("Title")).isEqualTo("Presupuesto 000123");
        assertThat(lector.getInfo().get("Author")).isEqualTo("Herrería Don Ramón");
    }
}

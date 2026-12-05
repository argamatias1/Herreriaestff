package com.herreria.presupuestos.service;

import com.herreria.presupuestos.config.Formato;
import com.herreria.presupuestos.dto.DatosPresupuesto;
import com.herreria.presupuestos.dto.LineaDesglose;
import lombok.RequiredArgsConstructor;
import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Dibuja el PDF del presupuesto (OpenPDF). Recibe todo ya calculado en {@link DatosPresupuesto};
 * no consulta la base de datos, así que se puede probar con datos armados a mano.
 * Usa la tipografía Helvetica del PDF (cubre acentos, ñ, ¿ y ¡).
 */
@Component
@RequiredArgsConstructor
public class PresupuestoPdfGenerador {

    private static final Color ACENTO = new Color(0xFF, 0x7A, 0x2E);
    private static final Color OSCURO = new Color(0x1F, 0x22, 0x26);
    private static final Color GRIS = new Color(0x6B, 0x70, 0x76);
    private static final Color BORDE = new Color(0xD9, 0xDC, 0xE0);
    private static final Color FONDO_SUAVE = new Color(0xF5, 0xF6, 0xF7);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Formato formato;

    public byte[] generar(DatosPresupuesto d) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, 42, 42, 40, 40);
        try {
            PdfWriter.getInstance(documento, salida);
            documento.addTitle("Presupuesto " + d.numero());
            documento.addAuthor(d.herreriaNombre());
            documento.addCreator("Sistema de presupuestos");
            documento.open();

            documento.add(encabezado(d));
            documento.add(franjaDeColor());
            documento.add(espacio(10));
            documento.add(datos(d));
            if (d.descripcion() != null && !d.descripcion().isBlank()) {
                documento.add(espacio(8));
                documento.add(bloqueTexto("Lo que pidió el cliente", d.descripcion()));
            }
            documento.add(espacio(14));
            documento.add(detalleDePrecio(d));
            documento.add(espacio(14));
            documento.add(condiciones(d));
            documento.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF del presupuesto", e);
        }
        return salida.toByteArray();
    }

    // ---------------------------------------------------------------- secciones

    private PdfPTable encabezado(DatosPresupuesto d) throws DocumentException {
        PdfPTable tabla = new PdfPTable(new float[]{3.2f, 2f});
        tabla.setWidthPercentage(100);

        // izquierda: logo (si hay y se puede leer) + datos del negocio
        PdfPTable negocio = new PdfPTable(new float[]{1f, 4f});
        negocio.setWidthPercentage(100);
        Image logo = logo(d.logo());
        PdfPCell celdaLogo = sinBorde(logo == null ? new Phrase("") : new Phrase(new Chunk(logo, 0, 0, true)));
        celdaLogo.setVerticalAlignment(Element.ALIGN_MIDDLE);
        negocio.addCell(celdaLogo);

        Paragraph textoNegocio = new Paragraph();
        textoNegocio.add(new Chunk(d.herreriaNombre(), fuente(18, Font.BOLD, OSCURO)));
        if (hay(d.herreriaZona())) textoNegocio.add(new Chunk("\nTrabajamos en " + d.herreriaZona(), fuente(9, Font.NORMAL, GRIS)));
        if (hay(d.herreriaTelefono())) textoNegocio.add(new Chunk("\nWhatsApp: " + d.herreriaTelefono(), fuente(9, Font.NORMAL, GRIS)));
        PdfPCell celdaTexto = sinBorde(textoNegocio);
        celdaTexto.setVerticalAlignment(Element.ALIGN_MIDDLE);
        celdaTexto.setPaddingLeft(logo == null ? 0 : 8);
        negocio.addCell(celdaTexto);
        if (logo == null) {
            negocio.setWidths(new float[]{0.01f, 5f});
        }
        PdfPCell izquierda = new PdfPCell(negocio);
        izquierda.setBorder(Rectangle.NO_BORDER);
        tabla.addCell(izquierda);

        // derecha: título y número
        Paragraph titulo = new Paragraph();
        titulo.setAlignment(Element.ALIGN_RIGHT);
        titulo.add(new Chunk("PRESUPUESTO", fuente(22, Font.BOLD, ACENTO)));
        titulo.add(new Chunk("\nN.º " + d.numero(), fuente(11, Font.BOLD, OSCURO)));
        titulo.add(new Chunk("\nFecha: " + d.fecha().format(FECHA), fuente(9, Font.NORMAL, GRIS)));
        PdfPCell derecha = sinBorde(titulo);
        derecha.setHorizontalAlignment(Element.ALIGN_RIGHT);
        derecha.setVerticalAlignment(Element.ALIGN_MIDDLE);
        tabla.addCell(derecha);
        return tabla;
    }

    private PdfPTable franjaDeColor() {
        PdfPTable franja = new PdfPTable(1);
        franja.setWidthPercentage(100);
        PdfPCell celda = new PdfPCell(new Phrase(" ", fuente(2, Font.NORMAL, ACENTO)));
        celda.setBackgroundColor(ACENTO);
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setFixedHeight(4);
        franja.addCell(celda);
        franja.setSpacingBefore(8);
        return franja;
    }

    private PdfPTable datos(DatosPresupuesto d) {
        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(4);

        Paragraph cliente = new Paragraph();
        cliente.add(rotulo("CLIENTE"));
        cliente.add(new Chunk("\n" + d.clienteNombre(), fuente(11, Font.BOLD, OSCURO)));
        cliente.add(new Chunk("\nTeléfono: " + d.clienteTelefono(), fuente(10, Font.NORMAL, OSCURO)));
        if (hay(d.clienteZona())) cliente.add(new Chunk("\nZona: " + d.clienteZona(), fuente(10, Font.NORMAL, OSCURO)));

        Paragraph trabajo = new Paragraph();
        trabajo.add(rotulo("TRABAJO"));
        trabajo.add(new Chunk("\n" + d.trabajo(), fuente(11, Font.BOLD, OSCURO)));
        trabajo.add(new Chunk("\nMedidas: " + d.medidas(), fuente(10, Font.NORMAL, OSCURO)));
        if (hay(d.terminacion())) trabajo.add(new Chunk("\nTerminación: " + d.terminacion(), fuente(10, Font.NORMAL, OSCURO)));

        tabla.addCell(caja(cliente));
        tabla.addCell(caja(trabajo));
        return tabla;
    }

    private PdfPTable bloqueTexto(String rotulo, String texto) {
        PdfPTable tabla = new PdfPTable(1);
        tabla.setWidthPercentage(100);
        Paragraph p = new Paragraph();
        p.add(rotulo(rotulo.toUpperCase()));
        p.add(new Chunk("\n" + texto, fuente(10, Font.NORMAL, OSCURO)));
        tabla.addCell(caja(p));
        return tabla;
    }

    private PdfPTable detalleDePrecio(DatosPresupuesto d) throws DocumentException {
        PdfPTable tabla = new PdfPTable(new float[]{4f, 1.6f});
        tabla.setWidthPercentage(100);
        tabla.setHeaderRows(1);
        tabla.addCell(encabezadoTabla("Detalle", Element.ALIGN_LEFT));
        tabla.addCell(encabezadoTabla("Importe", Element.ALIGN_RIGHT));

        for (LineaDesglose l : d.lineas()) {
            tabla.addCell(celdaDetalle(l.concepto(), Element.ALIGN_LEFT, false));
            tabla.addCell(celdaDetalle(formato.peso(l.monto()), Element.ALIGN_RIGHT, false));
        }

        PdfPCell total = new PdfPCell(new Phrase("TOTAL", fuente(13, Font.BOLD, Color.WHITE)));
        total.setBackgroundColor(OSCURO);
        total.setBorder(Rectangle.NO_BORDER);
        total.setPadding(9);
        PdfPCell monto = new PdfPCell(new Phrase(formato.peso(d.total()), fuente(16, Font.BOLD, ACENTO)));
        monto.setBackgroundColor(OSCURO);
        monto.setBorder(Rectangle.NO_BORDER);
        monto.setHorizontalAlignment(Element.ALIGN_RIGHT);
        monto.setPadding(9);
        tabla.addCell(total);
        tabla.addCell(monto);
        return tabla;
    }

    private PdfPTable condiciones(DatosPresupuesto d) {
        PdfPTable tabla = new PdfPTable(1);
        tabla.setWidthPercentage(100);
        Paragraph p = new Paragraph();
        p.add(rotulo("VALIDEZ Y CONDICIONES"));
        p.add(new Chunk("\nEste presupuesto es válido por " + d.diasValidez() + (d.diasValidez() == 1 ? " día" : " días")
                + ", hasta el " + d.vence().format(FECHA) + ".", fuente(10, Font.BOLD, OSCURO)));
        if (hay(d.condicionesPago())) {
            p.add(new Chunk("\nCondiciones de pago: " + d.condicionesPago(), fuente(10, Font.NORMAL, OSCURO)));
        }
        p.add(new Chunk("\nEl precio corresponde a las medidas y características indicadas arriba.", fuente(9, Font.NORMAL, GRIS)));
        tabla.addCell(caja(p));
        return tabla;
    }

    // ---------------------------------------------------------------- piezas

    private PdfPCell encabezadoTabla(String texto, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(texto.toUpperCase(), fuente(9, Font.BOLD, GRIS)));
        c.setBackgroundColor(FONDO_SUAVE);
        c.setBorderColor(BORDE);
        c.setHorizontalAlignment(alineacion);
        c.setPadding(7);
        return c;
    }

    private PdfPCell celdaDetalle(String texto, int alineacion, boolean negrita) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fuente(11, negrita ? Font.BOLD : Font.NORMAL, OSCURO)));
        c.setBorderColor(BORDE);
        c.setBorder(Rectangle.BOTTOM);
        c.setHorizontalAlignment(alineacion);
        c.setPadding(8);
        return c;
    }

    private PdfPCell caja(Paragraph contenido) {
        contenido.setMultipliedLeading(1.35f);      // un poco de aire entre renglones
        PdfPCell c = new PdfPCell(contenido);
        c.setBackgroundColor(FONDO_SUAVE);
        c.setBorderColor(BORDE);
        c.setPadding(10);
        return c;
    }

    private PdfPCell sinBorde(Element contenido) {
        PdfPCell c = new PdfPCell();
        c.addElement(contenido);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(0);
        return c;
    }

    private Chunk rotulo(String texto) {
        return new Chunk(texto, fuente(8, Font.BOLD, ACENTO));
    }

    private Paragraph espacio(float puntos) {
        Paragraph p = new Paragraph(" ", fuente(1, Font.NORMAL, Color.WHITE));
        p.setSpacingBefore(puntos);
        return p;
    }

    private Font fuente(float tamano, int estilo, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, tamano, estilo, color);
    }

    private boolean hay(String texto) {
        return texto != null && !texto.isBlank();
    }

    /** Un logo ilegible (archivo dañado) no debe impedir generar el presupuesto: simplemente no se dibuja. */
    private Image logo(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try {
            Image imagen = Image.getInstance(bytes);
            imagen.scaleToFit(64, 64);
            return imagen;
        } catch (Exception e) {
            return null;
        }
    }
}

package com.herreria.presupuestos.service;

import com.herreria.presupuestos.model.FotoPedido;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidadorFotosTest {

    ValidadorFotos validador = new ValidadorFotos();

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
    static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 1};

    private MockMultipartFile archivo(String nombre, byte[] datos) {
        return new MockMultipartFile("fotos", nombre, "image/png", datos);
    }

    @Test
    void aceptaJpgPngYWebpDetectandoElTipoPorLosBytes() {
        List<FotoPedido> fotos = validador.validarYConvertir(
                List.of(archivo("a.png", PNG), archivo("b.jpg", JPG), archivo("c.webp", WEBP)));

        assertThat(fotos).extracting(FotoPedido::getContentType)
                .containsExactly("image/png", "image/jpeg", "image/webp");
    }

    @Test
    void ignoraLosCamposVaciosQueManandaElNavegador() {
        assertThat(validador.validarYConvertir(List.of(archivo("", new byte[0])))).isEmpty();
        assertThat(validador.validarYConvertir(null)).isEmpty();
    }

    @Test
    void rechazaUnArchivoQueNoEsImagenAunqueSeLlamePng() {
        var falso = archivo("virus.png", "<script>alert(1)</script>".getBytes());

        assertThatThrownBy(() -> validador.validarYConvertir(List.of(falso)))
                .isInstanceOf(ValidacionException.class)
                .hasMessageContaining("no es una imagen válida");
    }

    @Test
    void rechazaMasDeTresFotos() {
        var f = archivo("a.png", PNG);

        assertThatThrownBy(() -> validador.validarYConvertir(List.of(f, f, f, f)))
                .isInstanceOf(ValidacionException.class)
                .hasMessageContaining("hasta 3");
    }

    @Test
    void rechazaFotosDeMasDeDosMegas() {
        byte[] grande = new byte[(int) ValidadorFotos.MAXIMO_BYTES + 1];
        System.arraycopy(PNG, 0, grande, 0, PNG.length);

        assertThatThrownBy(() -> validador.validarYConvertir(List.of(archivo("grande.png", grande))))
                .isInstanceOf(ValidacionException.class)
                .hasMessageContaining("2 MB");
    }

    @Test
    void limpiaLasRutasDelNombreDelArchivo() {
        var fotos = validador.validarYConvertir(List.of(archivo("C:\\fotos\\..\\reja.png", PNG)));

        assertThat(fotos.get(0).getNombreArchivo()).isEqualTo("reja.png");
    }
}

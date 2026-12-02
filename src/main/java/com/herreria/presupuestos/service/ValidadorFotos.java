package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.model.FotoPedido;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Valida las fotos que sube el cliente: máximo 3, hasta 2 MB cada una y solo JPG, PNG o WebP.
 * El tipo se detecta mirando los primeros bytes del archivo (no se confía en el nombre ni en el
 * Content-Type que manda el navegador, que se pueden falsificar).
 */
@Component
public class ValidadorFotos {

    public static final int MAXIMO_FOTOS = 3;
    public static final long MAXIMO_BYTES = 2L * 1024 * 1024;

    public List<FotoPedido> validarYConvertir(List<MultipartFile> archivos) {
        List<MultipartFile> subidos = archivos == null ? List.of()
                : archivos.stream().filter(f -> f != null && !f.isEmpty()).toList();

        List<ErrorCampo> errores = new ArrayList<>();
        if (subidos.size() > MAXIMO_FOTOS) {
            throw new ValidacionException("fotos", "Podés subir hasta " + MAXIMO_FOTOS + " fotos");
        }

        List<FotoPedido> fotos = new ArrayList<>();
        for (MultipartFile archivo : subidos) {
            String nombre = nombreSeguro(archivo.getOriginalFilename());
            if (archivo.getSize() > MAXIMO_BYTES) {
                errores.add(new ErrorCampo("fotos", "La foto \"" + nombre + "\" pesa más de 2 MB"));
                continue;
            }
            try {
                byte[] datos = archivo.getBytes();
                String tipo = detectarTipo(datos);
                if (tipo == null) {
                    errores.add(new ErrorCampo("fotos", "\"" + nombre + "\" no es una imagen válida (usá JPG, PNG o WebP)"));
                    continue;
                }
                FotoPedido foto = new FotoPedido();
                foto.setNombreArchivo(nombre);
                foto.setContentType(tipo);
                foto.setDatos(datos);
                fotos.add(foto);
            } catch (IOException e) {
                errores.add(new ErrorCampo("fotos", "No pudimos leer la foto \"" + nombre + "\""));
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores);
        }
        return fotos;
    }

    /** Imagen ya verificada. */
    public record Imagen(String contentType, byte[] datos, String nombre) {
    }

    /** Valida una sola imagen (logo, foto de producto...) con el límite de tamaño indicado. */
    public Imagen validarUna(MultipartFile archivo, long maxBytes, String campo) {
        return validarUna(archivo, maxBytes, campo, Set.of("image/jpeg", "image/png", "image/webp"));
    }

    /** Igual que la anterior, pero limitando los tipos de imagen aceptados. */
    public Imagen validarUna(MultipartFile archivo, long maxBytes, String campo, Set<String> tiposPermitidos) {
        String nombre = nombreSeguro(archivo.getOriginalFilename());
        if (archivo.getSize() > maxBytes) {
            throw new ValidacionException(campo, "La imagen \"" + nombre + "\" pesa más de " + (maxBytes / 1024 / 1024 > 0 ? maxBytes / 1024 / 1024 + " MB" : maxBytes / 1024 + " KB"));
        }
        try {
            byte[] datos = archivo.getBytes();
            String tipo = detectarTipo(datos);
            if (tipo == null) {
                throw new ValidacionException(campo, "\"" + nombre + "\" no es una imagen válida (usá JPG, PNG o WebP)");
            }
            if (!tiposPermitidos.contains(tipo)) {
                throw new ValidacionException(campo, "\"" + nombre + "\" es " + tipo.substring(6).toUpperCase()
                        + ": en este campo solo se aceptan " + tiposPermitidos.stream().map(t -> t.substring(6).toUpperCase()).sorted().collect(java.util.stream.Collectors.joining(" o ")));
            }
            return new Imagen(tipo, datos, nombre);
        } catch (IOException e) {
            throw new ValidacionException(campo, "No pudimos leer la imagen \"" + nombre + "\"");
        }
    }

    /** Devuelve el tipo MIME según la firma del archivo, o null si no es JPG/PNG/WebP. */
    static String detectarTipo(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) {
            return "image/png";
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    /** Se queda solo con el nombre (sin carpetas) y lo recorta para que entre en la base. */
    private String nombreSeguro(String original) {
        if (original == null || original.isBlank()) {
            return "foto";
        }
        String soloNombre = original.replace('\\', '/');
        soloNombre = soloNombre.substring(soloNombre.lastIndexOf('/') + 1);
        return soloNombre.length() > 100 ? soloNombre.substring(0, 100) : soloNombre;
    }
}

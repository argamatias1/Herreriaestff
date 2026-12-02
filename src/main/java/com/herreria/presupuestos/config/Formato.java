package com.herreria.presupuestos.config;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formato de números para las vistas: en Thymeleaf se usa como ${@fmt.peso(valor)}. */
@Component("fmt")
public class Formato {

    private static final DecimalFormatSymbols AR = new DecimalFormatSymbols(Locale.forLanguageTag("es-AR"));

    /** $ 1.234.567 (sin centavos si es entero, con dos decimales si los tiene). */
    public String peso(BigDecimal valor) {
        if (valor == null) {
            return "—";
        }
        boolean entero = valor.stripTrailingZeros().scale() <= 0;
        return "$ " + new DecimalFormat(entero ? "#,##0" : "#,##0.00", AR).format(valor);
    }

    /** Número con hasta 3 decimales: 1.234,5 */
    public String numero(BigDecimal valor) {
        return valor == null ? "—" : new DecimalFormat("#,##0.###", AR).format(valor);
    }
}

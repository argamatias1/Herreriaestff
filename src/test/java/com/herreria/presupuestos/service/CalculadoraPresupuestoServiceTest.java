package com.herreria.presupuestos.service;

import com.herreria.presupuestos.dto.LineaDesglose;
import com.herreria.presupuestos.dto.ResultadoPresupuesto;
import com.herreria.presupuestos.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculadoraPresupuestoServiceTest {

    CalculadoraPresupuestoService calculadora = new CalculadoraPresupuestoService();

    /** Sin margen ni redondeo, para que las cuentas se verifiquen a mano. */
    ConfiguracionGeneral sinMargen = config("0", 0);

    Material canio20, planchuela, canio40;

    @BeforeEach
    void materiales() {
        canio20 = material("Caño 20x20", UnidadCompra.BARRA, "6", "9500");      // 1583,33 por metro
        planchuela = material("Planchuela 1 1/4", UnidadCompra.BARRA, "6", "8200"); // 1366,67 por metro
        canio40 = material("Caño 40x40", UnidadCompra.BARRA, "6", "21000");      // 3500 por metro
    }

    // ---------------------------------------------------------------- modo SIMPLE

    @Nested
    class PrecioSimple {

        @Test
        void multiplicaPrecioPorM2YSumaCargoFijo() {
            // Portón 2 × 3 = 6 m² × 185.000 = 1.110.000 + cargo fijo 120.000
            Producto porton = simple(UnidadMedida.M2, "185000", "4", "120000");

            ResultadoPresupuesto r = calculadora.calcular(porton, null, bd("2"), bd("3"), 1, sinMargen);

            assertThat(r.medidaCobrada()).isEqualByComparingTo("6");
            assertThat(r.precioBase()).isEqualByComparingTo("1110000");
            assertThat(r.cargoFijo()).isEqualByComparingTo("120000");
            assertThat(r.total()).isEqualByComparingTo("1230000");
        }

        @Test
        void siLaMedidaEsMenorALaMinimaCobraLaMinima() {
            // 1 × 1 = 1 m², pero el mínimo es 4 m²
            Producto porton = simple(UnidadMedida.M2, "185000", "4", "0");

            ResultadoPresupuesto r = calculadora.calcular(porton, null, bd("1"), bd("1"), 1, sinMargen);

            assertThat(r.aplicoMedidaMinima()).isTrue();
            assertThat(r.medidaReal()).isEqualByComparingTo("1");
            assertThat(r.medidaCobrada()).isEqualByComparingTo("4");
            assertThat(r.total()).isEqualByComparingTo("740000");
        }

        @Test
        void conMedidaIgualALaMinimaNoLaMarcaComoAplicada() {
            Producto porton = simple(UnidadMedida.M2, "185000", "4", "0");

            ResultadoPresupuesto r = calculadora.calcular(porton, null, bd("2"), bd("2"), 1, sinMargen);

            assertThat(r.aplicoMedidaMinima()).isFalse();
        }

        @Test
        void laCantidadMultiplicaLasPiezas() {
            // 2 portones de 1 × 2 m = 4 m²
            Producto p = simple(UnidadMedida.M2, "1000", "0", "0");

            ResultadoPresupuesto r = calculadora.calcular(p, null, bd("1"), bd("2"), 2, sinMargen);

            assertThat(r.medidaCobrada()).isEqualByComparingTo("4");
            assertThat(r.total()).isEqualByComparingTo("4000");
        }

        @Test
        void escalonesUsanLaCantidadComoMedida() {
            // 8 escalones × 95.000 = 760.000 + 80.000 de cargo fijo
            Producto escalera = simple(UnidadMedida.ESCALON, "95000", "6", "80000");

            ResultadoPresupuesto r = calculadora.calcular(escalera, null, null, null, 8, sinMargen);

            assertThat(r.medidaCobrada()).isEqualByComparingTo("8");
            assertThat(r.total()).isEqualByComparingTo("840000");
        }

        @Test
        void metroLinealUsaSoloElLargo() {
            Producto p = simple(UnidadMedida.METRO_LINEAL, "30000", "1", "0");

            ResultadoPresupuesto r = calculadora.calcular(p, null, bd("2.5"), null, 1, sinMargen);

            assertThat(r.total()).isEqualByComparingTo("75000");
        }

        @Test
        void productoSimpleSinPrecioCargadoEsUnErrorDeConfiguracion() {
            Producto p = simple(UnidadMedida.M2, "1", "0", "0");
            p.setPrecioUnitario(null);

            assertThatThrownBy(() -> calculadora.calcular(p, null, bd("1"), bd("1"), 1, sinMargen))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    // ---------------------------------------------------------------- modo POR MATERIALES

    @Nested
    class PorMateriales {

        @Test
        void sumaMaterialesConSuPrecioPorMetroMasManoDeObra() {
            // Reja de 2 × 1,5 = 3 m². Por m²: 3,5 m de caño 20x20 + 2 m de planchuela.
            //   caño: 9500/6 × 3,5 = 5.541,67 | planchuela: 8200/6 × 2 = 2.733,33 → 8.275 por m²
            //   materiales = 8.275 × 3 = 24.825 | mano de obra = 38.000 × 3 = 114.000
            Producto reja = porMateriales(UnidadMedida.M2, "38000", "0.5", "0");
            agregarMaterial(reja, canio20, "3.5");
            agregarMaterial(reja, planchuela, "2");

            ResultadoPresupuesto r = calculadora.calcular(reja, null, bd("2"), bd("1.5"), 1, sinMargen);

            assertThat(r.materiales()).isEqualByComparingTo("24825");
            assertThat(r.manoObra()).isEqualByComparingTo("114000");
            assertThat(r.detalleMateriales()).hasSize(2);
            assertThat(r.total()).isEqualByComparingTo("138825");
        }

        @Test
        void unaPlanchaSeConvierteAPrecioPorM2() {
            // Plancha de 2,88 m² a $57.600 → $20.000 por m². El producto lleva 0,5 m² por unidad.
            Material chapa = material("Chapa N.º 18", UnidadCompra.PLANCHA, "2.88", "57600");
            Producto p = porMateriales(UnidadMedida.UNIDAD, "0", "0", "0");
            agregarMaterial(p, chapa, "0.5");

            ResultadoPresupuesto r = calculadora.calcular(p, null, null, null, 3, sinMargen);

            assertThat(r.materiales()).isEqualByComparingTo("30000"); // 3 unidades × 0,5 m² × 20.000
        }

        @Test
        void usaElPrecioActualDelMaterial() {
            Producto p = porMateriales(UnidadMedida.METRO_LINEAL, "0", "0", "0");
            agregarMaterial(p, canio40, "2"); // 3.500 por metro × 2 = 7.000 por metro lineal
            BigDecimal antes = calculadora.calcular(p, null, bd("1"), null, 1, sinMargen).total();

            canio40.setPrecio(bd("24000")); // aumento: 4.000 por metro
            BigDecimal despues = calculadora.calcular(p, null, bd("1"), null, 1, sinMargen).total();

            assertThat(antes).isEqualByComparingTo("7000");
            assertThat(despues).isEqualByComparingTo("8000");
        }

        @Test
        void tambienAplicaLaMedidaMinima() {
            Producto reja = porMateriales(UnidadMedida.M2, "38000", "0.5", "0");
            agregarMaterial(reja, canio20, "3.5");

            ResultadoPresupuesto r = calculadora.calcular(reja, null, bd("0.2"), bd("0.5"), 1, sinMargen);

            assertThat(r.aplicoMedidaMinima()).isTrue();
            assertThat(r.manoObra()).isEqualByComparingTo("19000"); // 38.000 × 0,5 m²
        }
    }

    // ---------------------------------------------------------------- terminaciones

    @Nested
    class Terminaciones {

        @Test
        void terminacionPorM2SeMultiplicaPorLaMedida() {
            Producto p = simple(UnidadMedida.M2, "10000", "0", "0");
            Terminacion pintura = terminacion("Pintura", TipoPrecioTerminacion.POR_M2, "6000");

            ResultadoPresupuesto r = calculadora.calcular(p, pintura, bd("2"), bd("1.5"), 1, sinMargen);

            assertThat(r.terminacion()).isEqualByComparingTo("18000"); // 3 m² × 6.000
            assertThat(r.total()).isEqualByComparingTo("48000");
        }

        @Test
        void terminacionPorcentualSeCalculaSobreLaBaseSinCargoFijo() {
            // base 100.000 (10 m² × 10.000) + 25 % = 25.000; el cargo fijo de 50.000 no lleva porcentaje
            Producto p = simple(UnidadMedida.M2, "10000", "0", "50000");
            Terminacion galvanizado = terminacion("Galvanizado", TipoPrecioTerminacion.PORCENTAJE, "25");

            ResultadoPresupuesto r = calculadora.calcular(p, galvanizado, bd("5"), bd("2"), 1, sinMargen);

            assertThat(r.terminacion()).isEqualByComparingTo("25000");
            assertThat(r.total()).isEqualByComparingTo("175000");
        }

        @Test
        void terminacionPorM2NoSePuedeUsarEnEscalones() {
            Producto escalera = simple(UnidadMedida.ESCALON, "95000", "6", "0");
            Terminacion pintura = terminacion("Pintura", TipoPrecioTerminacion.POR_M2, "6000");

            assertThatThrownBy(() -> calculadora.calcular(escalera, pintura, null, null, 8, sinMargen))
                    .isInstanceOf(ValidacionException.class)
                    .satisfies(e -> assertThat(((ValidacionException) e).getErrores().get(0).campo()).isEqualTo("terminacionId"));
        }

        @Test
        void terminacionPorcentualSiSirveEnEscalones() {
            Producto escalera = simple(UnidadMedida.ESCALON, "100000", "1", "0");
            Terminacion galvanizado = terminacion("Galvanizado", TipoPrecioTerminacion.PORCENTAJE, "10");

            ResultadoPresupuesto r = calculadora.calcular(escalera, galvanizado, null, null, 2, sinMargen);

            assertThat(r.total()).isEqualByComparingTo("220000");
        }
    }

    // ---------------------------------------------------------------- margen y redondeo

    @Nested
    class MargenYRedondeo {

        @Test
        void aplicaElMargenSobreElSubtotal() {
            Producto p = simple(UnidadMedida.UNIDAD, "1000000", "0", "0");

            ResultadoPresupuesto r = calculadora.calcular(p, null, null, null, 1, config("20", 0));

            assertThat(r.margen()).isEqualByComparingTo("200000");
            assertThat(r.total()).isEqualByComparingTo("1200000");
        }

        @Test
        void redondeaALaCentenaMasCercana() {
            Producto p = simple(UnidadMedida.UNIDAD, "123449.99", "0", "0");
            assertThat(calculadora.calcular(p, null, null, null, 1, config("0", 100)).total()).isEqualByComparingTo("123400");

            p.setPrecioUnitario(bd("123450"));
            assertThat(calculadora.calcular(p, null, null, null, 1, config("0", 100)).total()).isEqualByComparingTo("123500");
        }

        @Test
        void redondeaALosMilSiSeConfiguraAsi() {
            Producto p = simple(UnidadMedida.UNIDAD, "123500", "0", "0");

            assertThat(calculadora.calcular(p, null, null, null, 1, config("0", 1000)).total()).isEqualByComparingTo("124000");
        }

        @Test
        void sinRedondeoConservaLosCentavos() {
            Producto p = simple(UnidadMedida.UNIDAD, "100.55", "0", "0");

            assertThat(calculadora.calcular(p, null, null, null, 1, config("0", 0)).total()).isEqualByComparingTo("100.55");
        }

        @Test
        void elMargenSeAplicaAntesDelRedondeo() {
            // 1.234.567 × 1,2 = 1.481.480,4 → 1.481.500
            Producto p = simple(UnidadMedida.UNIDAD, "1234567", "0", "0");

            ResultadoPresupuesto r = calculadora.calcular(p, null, null, null, 1, config("20", 100));

            assertThat(r.totalSinRedondeo()).isEqualByComparingTo("1481480.40");
            assertThat(r.total()).isEqualByComparingTo("1481500");
        }
    }

    // ---------------------------------------------------------------- desglose para el cliente

    @Nested
    class Desglose {

        @Test
        void losRenglonesSiempreSumanElTotalYNoMuestranElMargen() {
            Producto reja = porMateriales(UnidadMedida.M2, "38000", "0.5", "15000");
            agregarMaterial(reja, canio20, "3.5");
            agregarMaterial(reja, planchuela, "2");
            Terminacion pintura = terminacion("Pintura", TipoPrecioTerminacion.POR_M2, "6000");

            ResultadoPresupuesto r = calculadora.calcular(reja, pintura, bd("2"), bd("1.5"), 1, config("20", 100));

            BigDecimal suma = r.lineas().stream().map(LineaDesglose::monto).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(suma).isEqualByComparingTo(r.total());
            assertThat(r.lineas()).extracting(LineaDesglose::concepto)
                    .containsExactly("Materiales", "Mano de obra", "Terminación: Pintura", "Cargo fijo");
        }

        @Test
        void modoSimpleMuestraUnSoloRenglonDeTrabajo() {
            Producto p = simple(UnidadMedida.M2, "10000", "0", "0");

            ResultadoPresupuesto r = calculadora.calcular(p, null, bd("1"), bd("1"), 1, sinMargen);

            assertThat(r.lineas()).hasSize(1);
            assertThat(r.lineas().get(0).concepto()).startsWith("Trabajo");
        }
    }

    // ---------------------------------------------------------------- validaciones

    @Nested
    class Validaciones {

        @Test
        void m2ExigeAnchoYAlto() {
            Producto p = simple(UnidadMedida.M2, "1000", "0", "0");

            assertThatThrownBy(() -> calculadora.calcular(p, null, null, null, 1, sinMargen))
                    .isInstanceOf(ValidacionException.class)
                    .satisfies(e -> assertThat(((ValidacionException) e).getErrores())
                            .extracting("campo").containsExactly("ancho", "alto"));
        }

        @Test
        void rechazaMedidasCeroNegativasOExageradas() {
            Producto p = simple(UnidadMedida.M2, "1000", "0", "0");

            assertThatThrownBy(() -> calculadora.calcular(p, null, bd("0"), bd("-1"), 1, sinMargen))
                    .isInstanceOf(ValidacionException.class);
            assertThatThrownBy(() -> calculadora.calcular(p, null, bd("101"), bd("1"), 1, sinMargen))
                    .isInstanceOf(ValidacionException.class);
        }

        @Test
        void rechazaCantidadFueraDeRango() {
            Producto p = simple(UnidadMedida.UNIDAD, "1000", "0", "0");

            assertThatThrownBy(() -> calculadora.calcular(p, null, null, null, 0, sinMargen))
                    .isInstanceOf(ValidacionException.class);
            assertThatThrownBy(() -> calculadora.calcular(p, null, null, null, 1000, sinMargen))
                    .isInstanceOf(ValidacionException.class);
        }

        @Test
        void enEscalonesNoPideAnchoNiAlto() {
            Producto p = simple(UnidadMedida.ESCALON, "1000", "0", "0");

            assertThat(calculadora.calcular(p, null, null, null, 3, sinMargen).total()).isEqualByComparingTo("3000");
        }
    }

    // ---------------------------------------------------------------- helpers

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private static ConfiguracionGeneral config(String margenPct, int redondeo) {
        ConfiguracionGeneral c = new ConfiguracionGeneral();
        c.setMargenGananciaPct(bd(margenPct));
        c.setRedondeo(redondeo);
        return c;
    }

    private static Material material(String nombre, UnidadCompra unidad, String contenido, String precio) {
        Material m = new Material();
        m.setNombre(nombre);
        m.setUnidadCompra(unidad);
        m.setContenidoUnidadCompra(bd(contenido));
        m.setPrecio(bd(precio));
        return m;
    }

    private static Terminacion terminacion(String nombre, TipoPrecioTerminacion tipo, String valor) {
        Terminacion t = new Terminacion();
        t.setNombre(nombre);
        t.setTipoPrecio(tipo);
        t.setValor(bd(valor));
        return t;
    }

    private static Producto simple(UnidadMedida unidad, String precio, String minima, String cargoFijo) {
        Producto p = new Producto();
        p.setNombre("Producto de prueba");
        p.setModoCalculo(ModoCalculo.SIMPLE);
        p.setUnidadMedida(unidad);
        p.setPrecioUnitario(bd(precio));
        p.setMedidaMinima(bd(minima));
        p.setCargoFijo(bd(cargoFijo));
        return p;
    }

    private static Producto porMateriales(UnidadMedida unidad, String manoObra, String minima, String cargoFijo) {
        Producto p = new Producto();
        p.setNombre("Producto de prueba");
        p.setModoCalculo(ModoCalculo.MATERIALES);
        p.setUnidadMedida(unidad);
        p.setManoObraUnitaria(bd(manoObra));
        p.setMedidaMinima(bd(minima));
        p.setCargoFijo(bd(cargoFijo));
        return p;
    }

    private static void agregarMaterial(Producto p, Material m, String cantidad) {
        ProductoMaterial pm = new ProductoMaterial();
        pm.setProducto(p);
        pm.setMaterial(m);
        pm.setCantidad(bd(cantidad));
        p.getMateriales().add(pm);
    }
}

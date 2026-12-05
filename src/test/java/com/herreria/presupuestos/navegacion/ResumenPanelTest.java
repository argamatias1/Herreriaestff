package com.herreria.presupuestos.navegacion;

import com.herreria.presupuestos.dto.ResumenDto;
import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.service.ResumenPanelService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Las cuentas del Resumen, probadas como diferencia contra lo que ya hubiera en la base. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ResumenPanelTest {

    @Autowired ResumenPanelService servicio;
    @Autowired PedidoRepository pedidos;
    @Autowired MockMvc mvc;

    private void pedido(String producto, EstadoPedido estado, String estimado, String finalPrecio, LocalDateTime fecha) {
        Pedido p = new Pedido();
        p.setProductoNombre(producto);
        p.setUnidadMedida(UnidadMedida.UNIDAD);
        p.setClienteNombre("Cliente");
        p.setClienteTelefono("1155550000");
        p.setPrecioEstimado(new BigDecimal(estimado));
        if (finalPrecio != null) p.setPrecioFinal(new BigDecimal(finalPrecio));
        p.setEstado(estado);
        p.setFechaCreacion(fecha);
        pedidos.save(p);
    }

    @Test
    void sumaLoVendidoUsandoElPrecioFinalSiExisteYElEstimadoSiNo() {
        ResumenDto antes = servicio.resumen();
        LocalDateTime ahora = LocalDateTime.now();

        pedido("Portón", EstadoPedido.ACEPTADO, "1000000", "1100000", ahora);     // final: 1.100.000
        pedido("Reja", EstadoPedido.TERMINADO, "200000", null, ahora);              // sin final: estimado 200.000
        pedido("Baranda", EstadoPedido.NUEVO, "500000", null, ahora);               // no cuenta como vendido
        pedido("Escalera", EstadoPedido.RECHAZADO, "800000", "800000", ahora);      // tampoco

        ResumenDto despues = servicio.resumen();

        assertThat(despues.ingresosConfirmados().subtract(antes.ingresosConfirmados())).isEqualByComparingTo("1300000");
        assertThat(despues.ingresosConfirmadosMes().subtract(antes.ingresosConfirmadosMes())).isEqualByComparingTo("1300000");
        assertThat(despues.totalPedidos() - antes.totalPedidos()).isEqualTo(4);
        assertThat(despues.porEstado().get(EstadoPedido.NUEVO) - antes.porEstado().get(EstadoPedido.NUEVO)).isEqualTo(1);
    }

    @Test
    void loDeMesesAnterioresNoEntraEnElMes() {
        ResumenDto antes = servicio.resumen();
        pedido("Portón", EstadoPedido.ACEPTADO, "500000", null, LocalDateTime.now().withDayOfMonth(1).minusDays(2));

        ResumenDto despues = servicio.resumen();

        assertThat(despues.ingresosConfirmados().subtract(antes.ingresosConfirmados())).isEqualByComparingTo("500000");
        assertThat(despues.ingresosConfirmadosMes().subtract(antes.ingresosConfirmadosMes())).isEqualByComparingTo("0");
    }

    @Test
    void enNegociacionSumaLosPresupuestosSinResponder() {
        ResumenDto antes = servicio.resumen();
        pedido("Portón", EstadoPedido.PRESUPUESTADO, "100", "300000", LocalDateTime.now());
        pedido("Reja", EstadoPedido.PRESUPUESTADO, "150000", null, LocalDateTime.now());

        assertThat(servicio.resumen().enNegociacion().subtract(antes.enNegociacion())).isEqualByComparingTo("450000");
    }

    @Test
    void laTasaDeAceptacionEsAceptadosSobreLosPresupuestosEnviados() {
        // se parte de una base sin pedidos propios: se miran las cuentas sobre un conjunto conocido
        ResumenDto base = servicio.resumen();
        long aceptadosAntes = base.porEstado().get(EstadoPedido.ACEPTADO) + base.porEstado().get(EstadoPedido.TERMINADO);
        long enviadosAntes = aceptadosAntes + base.porEstado().get(EstadoPedido.PRESUPUESTADO) + base.porEstado().get(EstadoPedido.RECHAZADO);

        pedido("A", EstadoPedido.ACEPTADO, "1", null, LocalDateTime.now());
        pedido("B", EstadoPedido.TERMINADO, "1", null, LocalDateTime.now());
        pedido("C", EstadoPedido.PRESUPUESTADO, "1", null, LocalDateTime.now());
        pedido("D", EstadoPedido.RECHAZADO, "1", null, LocalDateTime.now());

        long esperado = Math.round((aceptadosAntes + 2) * 100.0 / (enviadosAntes + 4));
        assertThat(servicio.resumen().tasaAceptacion()).isEqualTo((int) esperado);
    }

    @Test
    void sinPresupuestosEnviadosLaTasaNoSeInventa() {
        ResumenDto r = servicio.resumen();
        long enviados = r.porEstado().get(EstadoPedido.ACEPTADO) + r.porEstado().get(EstadoPedido.TERMINADO)
                + r.porEstado().get(EstadoPedido.PRESUPUESTADO) + r.porEstado().get(EstadoPedido.RECHAZADO);
        if (enviados == 0) {
            assertThat(r.tasaAceptacion()).isNull();
        } else {
            assertThat(r.tasaAceptacion()).isBetween(0, 100);
        }
    }

    @Test
    void elRankingOrdenaLosTrabajosMasPedidos() {
        for (int i = 0; i < 40; i++) pedido("Trabajo muy pedido del test", EstadoPedido.NUEVO, "1", null, LocalDateTime.now());
        pedido("Trabajo poco pedido del test", EstadoPedido.NUEVO, "1", null, LocalDateTime.now());

        ResumenDto r = servicio.resumen();

        assertThat(r.masPedidos()).isNotEmpty();
        assertThat(r.masPedidos().get(0).nombre()).isEqualTo("Trabajo muy pedido del test");
        assertThat(r.masPedidos().get(0).cantidad()).isGreaterThanOrEqualTo(40);
        assertThat(r.masPedidos()).hasSizeLessThanOrEqualTo(5);
        // y de mayor a menor
        for (int i = 1; i < r.masPedidos().size(); i++) {
            assertThat(r.masPedidos().get(i - 1).cantidad()).isGreaterThanOrEqualTo(r.masPedidos().get(i).cantidad());
        }
    }

    @Test
    void losUltimosPedidosSonCincoDelMasNuevoAlMasViejo() {
        for (int i = 0; i < 7; i++) pedido("Pedido " + i, EstadoPedido.NUEVO, "1", null, LocalDateTime.now().plusMinutes(i + 1));

        ResumenDto r = servicio.resumen();

        assertThat(r.ultimos()).hasSize(5);
        assertThat(r.ultimos().get(0).productoNombre()).isEqualTo("Pedido 6");
        assertThat(r.ultimos().get(4).productoNombre()).isEqualTo("Pedido 2");
    }

    @Test
    void cuentaLosMaterialesDesactualizadosYLosProductosActivos() {
        ResumenDto r = servicio.resumen();

        assertThat(r.materialesDesactualizados()).isGreaterThanOrEqualTo(2);     // los datos de ejemplo traen 2 viejos
        assertThat(r.productosActivos()).isGreaterThanOrEqualTo(4);
    }

    // ---------------------------------------------------------------- la pantalla

    @Test
    void laPantallaExigeSesionDeHerrero() throws Exception {
        mvc.perform(get("/panel/resumen")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void laPantallaMuestraLosNumeros() throws Exception {
        pedido("Portón de prueba", EstadoPedido.ACEPTADO, "1000000", "1234567", LocalDateTime.now());

        mvc.perform(get("/panel/resumen"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Resumen")))
                .andExpect(content().string(containsString("Vendido (aceptado y terminado)")))
                .andExpect(content().string(containsString("Pedidos por estado")))
                .andExpect(content().string(containsString("Lo que más se pide")))
                .andExpect(content().string(containsString("Últimos pedidos")))
                .andExpect(content().string(containsString("Portón de prueba")))
                .andExpect(content().string(containsString("Ver la tienda (modo comprador)")));
    }

    @Test
    @WithMockUser(roles = "HERRERO")
    void laPantallaAvisaDeLosMaterialesSinActualizar() throws Exception {
        mvc.perform(get("/panel/resumen"))
                .andExpect(content().string(containsString("sin actualizar hace más de 30 días")));
    }
}

package com.herreria.presupuestos.chat;

import com.herreria.presupuestos.dto.MensajeDto;
import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.MensajeRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import com.herreria.presupuestos.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ChatServiceTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @Autowired ChatService chat;
    @Autowired PedidoPanelService panel;
    @Autowired PedidoRepository pedidos;
    @Autowired MensajeRepository mensajes;

    Pedido pedido;
    String codigo;

    @BeforeEach
    void crearPedido() {
        pedido = new Pedido();
        pedido.setProductoNombre("Reja de ventana");
        pedido.setUnidadMedida(UnidadMedida.M2);
        pedido.setClienteNombre("Ana");
        pedido.setClienteTelefono("1155550000");
        pedido.setPrecioEstimado(new BigDecimal("100000"));
        pedido = pedidos.save(pedido);
        codigo = pedido.getCodigoSeguimiento().toString();
    }

    private Pedido recargar() {
        return pedidos.findById(pedido.getId()).orElseThrow();
    }

    // ---------------------------------------------------------------- texto

    @Test
    void guardaElMensajeConElAutorQueSeIndica() {
        MensajeDto c = chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "  Hola, ¿cuánto tarda?  ");
        MensajeDto h = chat.enviarTexto(codigo, AutorMensaje.HERRERO, "Unos 10 días");

        assertThat(c.texto()).isEqualTo("Hola, ¿cuánto tarda?");     // sin espacios de más
        assertThat(c.autor()).isEqualTo(AutorMensaje.CLIENTE);
        assertThat(h.autor()).isEqualTo(AutorMensaje.HERRERO);
        assertThat(c.estadoPedido()).isEqualTo(EstadoPedido.NUEVO);
        assertThat(mensajes.findById(c.id()).orElseThrow().isLeido()).isFalse();   // el herrero todavía no lo leyó
        assertThat(mensajes.findById(h.id()).orElseThrow().isLeido()).isTrue();
    }

    @Test
    void rechazaMensajesVaciosOMuyLargos() {
        assertThatThrownBy(() -> chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "   ")).isInstanceOf(ValidacionException.class);
        assertThatThrownBy(() -> chat.enviarTexto(codigo, AutorMensaje.CLIENTE, null)).isInstanceOf(ValidacionException.class);
        assertThatThrownBy(() -> chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "x".repeat(1001)))
                .isInstanceOf(ValidacionException.class).hasMessageContaining("demasiado largo");
        chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "x".repeat(1000));     // justo en el límite
    }

    @Test
    void frenaElSpamEnElMismoPedido() {
        for (int i = 0; i < ChatService.MENSAJES_POR_MINUTO; i++) {
            chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "mensaje " + i);
        }
        assertThatThrownBy(() -> chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "uno más"))
                .isInstanceOf(ValidacionException.class).hasMessageContaining("muy rápido");
        // el límite es por autor: el herrero puede seguir contestando
        chat.enviarTexto(codigo, AutorMensaje.HERRERO, "Te respondo");
    }

    @Test
    void unCodigoInexistenteOMalFormadoNoEncuentraElPedido() {
        assertThatThrownBy(() -> chat.enviarTexto("no-es-uuid", AutorMensaje.CLIENTE, "hola")).isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> chat.enviarTexto(java.util.UUID.randomUUID().toString(), AutorMensaje.CLIENTE, "hola"))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------------------------------------------------------------- historial

    @Test
    void elHistorialVieneEnOrdenCronologicoYSePuedePedirSoloLoNuevo() {
        MensajeDto m1 = chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "uno");
        MensajeDto m2 = chat.enviarTexto(codigo, AutorMensaje.HERRERO, "dos");
        MensajeDto m3 = chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "tres");

        assertThat(chat.historial(pedido.getId(), null)).extracting(MensajeDto::texto).containsExactly("uno", "dos", "tres");
        assertThat(chat.historial(pedido.getId(), m1.id())).extracting(MensajeDto::texto).containsExactly("dos", "tres");
        assertThat(chat.historial(pedido.getId(), m3.id())).isEmpty();
        assertThat(m2.id()).isGreaterThan(m1.id());
    }

    @Test
    void elHistorialNoMezclaPedidos() {
        Pedido otro = new Pedido();
        otro.setProductoNombre("Otro");
        otro.setUnidadMedida(UnidadMedida.UNIDAD);
        otro.setClienteNombre("Beto");
        otro.setClienteTelefono("1100000000");
        otro = pedidos.save(otro);

        chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "mío");
        chat.enviarTexto(otro.getCodigoSeguimiento().toString(), AutorMensaje.CLIENTE, "del otro");

        assertThat(chat.historial(pedido.getId(), null)).extracting(MensajeDto::texto).containsExactly("mío");
    }

    // ---------------------------------------------------------------- no leídos

    @Test
    void cuentaLosNoLeidosDelClienteYSeMarcanAlAbrirElChat() {
        long antes = chat.noLeidosTotal();
        chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "uno");
        chat.enviarTexto(codigo, AutorMensaje.CLIENTE, "dos");
        chat.enviarTexto(codigo, AutorMensaje.HERRERO, "respuesta");     // lo del herrero no cuenta

        assertThat(chat.noLeidosTotal()).isEqualTo(antes + 2);
        assertThat(chat.noLeidosPorPedido()).containsEntry(pedido.getId(), 2L);

        chat.marcarLeidos(pedido.getId());

        assertThat(chat.noLeidosTotal()).isEqualTo(antes);
        assertThat(chat.noLeidosPorPedido()).doesNotContainKey(pedido.getId());
    }

    // ---------------------------------------------------------------- fotos

    @Test
    void guardaFotosVerificandoQueSeanImagenes() {
        MensajeDto m = chat.enviarFoto(codigo, AutorMensaje.CLIENTE, new MockMultipartFile("foto", "reja.png", "image/png", PNG), "Así está hoy");

        assertThat(m.tieneFoto()).isTrue();
        assertThat(m.texto()).isEqualTo("Así está hoy");
        Mensaje guardado = chat.foto(pedido.getId(), m.id());
        assertThat(guardado.getFotoContentType()).isEqualTo("image/png");
        assertThat(guardado.getFoto()).isEqualTo(PNG);

        assertThatThrownBy(() -> chat.enviarFoto(codigo, AutorMensaje.CLIENTE,
                new MockMultipartFile("foto", "x.png", "image/png", "no soy imagen".getBytes()), null))
                .isInstanceOf(ValidacionException.class).hasMessageContaining("no es una imagen válida");
        assertThatThrownBy(() -> chat.enviarFoto(codigo, AutorMensaje.CLIENTE, new MockMultipartFile("foto", new byte[0]), null))
                .isInstanceOf(ValidacionException.class);
    }

    @Test
    void elHistorialIndicaQueHayFotoPeroNoTraeLosBytes() {
        chat.enviarFoto(codigo, AutorMensaje.HERRERO, new MockMultipartFile("foto", "a.png", "image/png", PNG), null);

        MensajeDto dto = chat.historial(pedido.getId(), null).get(0);
        assertThat(dto.tieneFoto()).isTrue();
        assertThat(dto.texto()).isNull();
    }

    @Test
    void unaFotoSoloSeEntregaDentroDeSuPropioPedido() {
        MensajeDto m = chat.enviarFoto(codigo, AutorMensaje.CLIENTE, new MockMultipartFile("foto", "a.png", "image/png", PNG), null);
        Pedido otro = new Pedido();
        otro.setProductoNombre("Otro");
        otro.setUnidadMedida(UnidadMedida.UNIDAD);
        otro.setClienteNombre("Beto");
        otro.setClienteTelefono("1100000000");
        Long idOtro = pedidos.save(otro).getId();

        assertThatThrownBy(() -> chat.foto(idOtro, m.id())).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void limitaLaCantidadDeFotosPorChat() {
        var png = new MockMultipartFile("foto", "a.png", "image/png", PNG);
        // las fotos no cuentan para el límite de ritmo del mismo minuto si las manda el herrero y el cliente alternados
        for (int i = 0; i < ChatService.MAX_FOTOS_POR_PEDIDO; i++) {
            chat.enviarFoto(codigo, i % 2 == 0 ? AutorMensaje.CLIENTE : AutorMensaje.HERRERO, png, null);
            if (i == 14) { // evita el límite por minuto: se ajusta la fecha de los mensajes ya enviados
                mensajes.findAll().forEach(m -> m.setFecha(m.getFecha().minusMinutes(5)));
            }
        }
        mensajes.flush();
        mensajes.findAll().forEach(m -> m.setFecha(m.getFecha().minusMinutes(5)));
        assertThatThrownBy(() -> chat.enviarFoto(codigo, AutorMensaje.CLIENTE, png, null))
                .isInstanceOf(ValidacionException.class).hasMessageContaining("máximo de 30 fotos");
    }

    // ---------------------------------------------------------------- presupuesto

    @Test
    void noSePuedeEnviarElPresupuestoSinPrecioFinal() {
        assertThatThrownBy(() -> chat.enviarPresupuesto(pedido.getId(), null))
                .isInstanceOf(ValidacionException.class).hasMessageContaining("precio final");
    }

    @Test
    void enviarElPresupuestoCreaLaTarjetaYPasaElPedidoAPresupuestado() {
        pedido.setPrecioFinal(new BigDecimal("190000"));

        MensajeDto tarjeta = chat.enviarPresupuesto(pedido.getId(), "Incluye colocación");

        assertThat(tarjeta.tipo()).isEqualTo(TipoMensaje.PRESUPUESTO);
        assertThat(tarjeta.autor()).isEqualTo(AutorMensaje.HERRERO);
        assertThat(tarjeta.monto()).isEqualByComparingTo("190000");
        assertThat(tarjeta.texto()).isEqualTo("Incluye colocación");
        assertThat(tarjeta.estadoPedido()).isEqualTo(EstadoPedido.PRESUPUESTADO);
        assertThat(recargar().getEstado()).isEqualTo(EstadoPedido.PRESUPUESTADO);
        assertThat(recargar().getFechaPresupuesto()).isNotNull();
    }

    @Test
    void elClienteAceptaDesdeLaTarjeta() {
        pedido.setPrecioFinal(new BigDecimal("190000"));
        chat.enviarPresupuesto(pedido.getId(), null);
        long antes = chat.noLeidosTotal();

        MensajeDto aviso = chat.aceptarPresupuesto(codigo);

        assertThat(recargar().getEstado()).isEqualTo(EstadoPedido.ACEPTADO);
        assertThat(aviso.tipo()).isEqualTo(TipoMensaje.SISTEMA);
        assertThat(aviso.texto()).contains("Aceptó el presupuesto de $ 190.000");
        assertThat(aviso.estadoPedido()).isEqualTo(EstadoPedido.ACEPTADO);
        assertThat(chat.noLeidosTotal()).isEqualTo(antes + 1);     // el herrero se entera
    }

    @Test
    void soloSePuedeAceptarUnPresupuestoVigente() {
        // todavía no hay presupuesto
        assertThatThrownBy(() -> chat.aceptarPresupuesto(codigo)).isInstanceOf(ValidacionException.class);

        pedido.setPrecioFinal(new BigDecimal("190000"));
        chat.enviarPresupuesto(pedido.getId(), null);
        chat.aceptarPresupuesto(codigo);
        // aceptarlo dos veces no hace nada raro
        assertThatThrownBy(() -> chat.aceptarPresupuesto(codigo)).isInstanceOf(ValidacionException.class);
        assertThat(mensajes.findAll().stream().filter(m -> m.getTipo() == TipoMensaje.SISTEMA)).hasSize(1);
    }

    @Test
    void despuesDeAceptadoElHerreroNoPuedeReenviarElPresupuesto() {
        pedido.setPrecioFinal(new BigDecimal("190000"));
        chat.enviarPresupuesto(pedido.getId(), null);
        chat.aceptarPresupuesto(codigo);

        assertThatThrownBy(() -> chat.enviarPresupuesto(pedido.getId(), null))
                .isInstanceOf(ValidacionException.class).hasMessageContaining("ya aceptó");
    }

    // ---------------------------------------------------------------- estado desde el panel

    @Test
    void cambiarElEstadoDesdeElPanelAvisaEnElChat() {
        panel.cambiarEstado(pedido.getId(), EstadoPedido.POR_VISITAR);

        assertThat(recargar().getEstado()).isEqualTo(EstadoPedido.POR_VISITAR);
        List<MensajeDto> historial = chat.historial(pedido.getId(), null);
        assertThat(historial).hasSize(1);
        assertThat(historial.get(0).tipo()).isEqualTo(TipoMensaje.SISTEMA);
        assertThat(historial.get(0).texto()).isEqualTo("Tu pedido pasó a: Por visitar");
        assertThat(historial.get(0).estadoPedido()).isEqualTo(EstadoPedido.POR_VISITAR);
        // lo automático no cuenta como "sin leer"
        assertThat(chat.noLeidosPorPedido()).doesNotContainKey(pedido.getId());
    }

    @Test
    void pasarAPresupuestadoDesdeElPanelSiempreEnviaLaTarjeta() {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("200000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        assertThat(chat.historial(pedido.getId(), null)).extracting(MensajeDto::tipo).containsExactly(TipoMensaje.PRESUPUESTO);
        // elegir el mismo estado otra vez no repite nada
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);
        assertThat(chat.historial(pedido.getId(), null)).hasSize(1);
    }

    @Test
    void siCambiaElPrecioYaPresupuestadoSeReenviaLaTarjetaConElNuevoTotal() {
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("200000"));
        panel.cambiarEstado(pedido.getId(), EstadoPedido.PRESUPUESTADO);

        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("210000"));
        panel.fijarPrecioFinal(pedido.getId(), new BigDecimal("210000"));     // mismo precio: no reenvía

        List<MensajeDto> tarjetas = chat.historial(pedido.getId(), null).stream().filter(m -> m.tipo() == TipoMensaje.PRESUPUESTO).toList();
        assertThat(tarjetas).extracting(MensajeDto::monto).usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(new BigDecimal("200000"), new BigDecimal("210000"));
    }
}

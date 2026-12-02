package com.herreria.presupuestos.service;

import com.herreria.presupuestos.config.Formato;
import com.herreria.presupuestos.dto.ErrorCampo;
import com.herreria.presupuestos.dto.MensajeDto;
import com.herreria.presupuestos.dto.PanelEvento;
import com.herreria.presupuestos.model.*;
import com.herreria.presupuestos.repository.MensajeRepository;
import com.herreria.presupuestos.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Chat de cada pedido. Reglas importantes:
 * - el AUTOR lo decide el servidor según quién está conectado, nunca el navegador;
 * - los mensajes se envían a los navegadores recién cuando la transacción se confirmó (commit);
 * - hay límites de ritmo y de fotos para que nadie pueda llenar la base.
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    public static final int MAX_TEXTO = 1000;
    public static final int MAX_NOTA = 500;
    public static final int MENSAJES_POR_MINUTO = 20;
    public static final int MAX_FOTOS_POR_PEDIDO = 30;
    public static final long MAX_BYTES_FOTO = 2L * 1024 * 1024;
    private static final int PAGINA = 100;

    private final PedidoRepository pedidoRepository;
    private final MensajeRepository mensajeRepository;
    private final ChatPublisher publisher;
    private final ValidadorFotos validadorImagenes;
    private final Formato formato;

    // ------------------------------------------------------------------ lectura

    @Transactional(readOnly = true)
    public Long pedidoId(String codigo) {
        return pedidoPorCodigo(codigo).getId();
    }

    @Transactional(readOnly = true)
    public String codigoDe(Long pedidoId) {
        return pedido(pedidoId).getCodigoSeguimiento().toString();
    }

    /**
     * Historial en orden cronológico. Sin "despuesDe" devuelve los últimos 100 mensajes;
     * con "despuesDe" devuelve lo nuevo desde ese mensaje (se usa al reconectar).
     */
    @Transactional(readOnly = true)
    public List<MensajeDto> historial(Long pedidoId, Long despuesDe) {
        if (despuesDe == null || despuesDe <= 0) {
            List<MensajeDto> ultimos = new ArrayList<>(mensajeRepository.ultimos(pedidoId, PageRequest.of(0, PAGINA)));
            Collections.reverse(ultimos);
            return ultimos;
        }
        return mensajeRepository.despuesDe(pedidoId, despuesDe, PageRequest.of(0, PAGINA * 2));
    }

    @Transactional(readOnly = true)
    public Mensaje foto(Long pedidoId, Long mensajeId) {
        return mensajeRepository.findByIdAndPedido_Id(mensajeId, pedidoId)
                .filter(Mensaje::isTieneFoto)
                .orElseThrow(() -> new RecursoNoEncontradoException("Foto " + mensajeId));
    }

    @Transactional(readOnly = true)
    public long noLeidosTotal() {
        return mensajeRepository.countByAutorAndLeidoFalse(AutorMensaje.CLIENTE);
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> noLeidosPorPedido() {
        Map<Long, Long> mapa = new HashMap<>();
        for (Object[] fila : mensajeRepository.noLeidosPorPedido(AutorMensaje.CLIENTE)) {
            mapa.put((Long) fila[0], (Long) fila[1]);
        }
        return mapa;
    }

    // ------------------------------------------------------------------ escritura

    @Transactional
    public MensajeDto enviarTexto(String codigo, AutorMensaje autor, String texto) {
        Pedido p = pedidoPorCodigo(codigo);
        String limpio = validarTexto(texto, MAX_TEXTO, true);
        controlarRitmo(p, autor);
        return guardar(p, nuevo(autor, TipoMensaje.TEXTO, limpio));
    }

    @Transactional
    public MensajeDto enviarFoto(String codigo, AutorMensaje autor, MultipartFile archivo, String texto) {
        Pedido p = pedidoPorCodigo(codigo);
        if (archivo == null || archivo.isEmpty()) {
            throw new ValidacionException("foto", "Elegí una foto para enviar");
        }
        String leyenda = validarTexto(texto, MAX_TEXTO, false);
        controlarRitmo(p, autor);
        if (mensajeRepository.countByPedido_IdAndTieneFotoTrue(p.getId()) >= MAX_FOTOS_POR_PEDIDO) {
            throw new ValidacionException("foto", "Se alcanzó el máximo de " + MAX_FOTOS_POR_PEDIDO + " fotos en este chat");
        }
        var imagen = validadorImagenes.validarUna(archivo, MAX_BYTES_FOTO, "foto");
        Mensaje m = nuevo(autor, TipoMensaje.TEXTO, leyenda);
        m.setFoto(imagen.datos());
        m.setFotoContentType(imagen.contentType());
        m.setTieneFoto(true);
        return guardar(p, m);
    }

    /**
     * El herrero envía el presupuesto final: el pedido pasa a PRESUPUESTADO y en el chat aparece
     * la tarjeta con el total y los botones Aceptar / Consultar.
     */
    @Transactional
    public MensajeDto enviarPresupuesto(Long pedidoId, String nota) {
        Pedido p = pedido(pedidoId);
        if (p.getPrecioFinal() == null) {
            throw new ValidacionException(null, "Cargá el precio final antes de enviar el presupuesto");
        }
        if (p.getEstado() == EstadoPedido.ACEPTADO || p.getEstado() == EstadoPedido.TERMINADO) {
            throw new ValidacionException(null, "El cliente ya aceptó este presupuesto");
        }
        String texto = validarTexto(nota, MAX_NOTA, false);

        p.setEstado(EstadoPedido.PRESUPUESTADO);
        p.setFechaPresupuesto(LocalDateTime.now());
        Mensaje m = nuevo(AutorMensaje.HERRERO, TipoMensaje.PRESUPUESTO, texto);
        m.setMonto(p.getPrecioFinal());
        return guardar(p, m);
    }

    /** El cliente acepta el presupuesto desde la tarjeta del chat. */
    @Transactional
    public MensajeDto aceptarPresupuesto(String codigo) {
        Pedido p = pedidoPorCodigo(codigo);
        if (p.getEstado() != EstadoPedido.PRESUPUESTADO || p.getPrecioFinal() == null) {
            throw new ValidacionException(null, "Este presupuesto ya no está disponible para aceptar");
        }
        p.setEstado(EstadoPedido.ACEPTADO);
        return guardar(p, nuevo(AutorMensaje.CLIENTE, TipoMensaje.SISTEMA,
                "Aceptó el presupuesto de " + formato.peso(p.getPrecioFinal())));
    }

    /** Aviso automático en el chat cuando el herrero cambia el estado del pedido. */
    @Transactional
    public MensajeDto registrarCambioEstado(Pedido p) {
        return guardar(p, nuevo(AutorMensaje.HERRERO, TipoMensaje.SISTEMA, "Tu pedido pasó a: " + p.getEstado().getEtiqueta()));
    }

    @Transactional
    public void marcarLeidos(Long pedidoId) {
        Pedido p = pedido(pedidoId);
        if (mensajeRepository.marcarLeidos(pedidoId, AutorMensaje.CLIENTE) > 0) {
            avisarAlPanel(p);
        }
    }

    // ------------------------------------------------------------------ internos

    private MensajeDto guardar(Pedido p, Mensaje m) {
        m.setPedido(p);
        m = mensajeRepository.save(m);
        MensajeDto dto = MensajeDto.desde(m, p.getEstado());
        String codigo = p.getCodigoSeguimiento().toString();
        boolean delCliente = m.getAutor() == AutorMensaje.CLIENTE;
        despuesDelCommit(() -> publisher.chat(codigo, dto));
        if (delCliente) {
            avisarAlPanel(p);
        }
        return dto;
    }

    private void avisarAlPanel(Pedido p) {
        PanelEvento evento = new PanelEvento(p.getId(),
                mensajeRepository.countByPedido_IdAndAutorAndLeidoFalse(p.getId(), AutorMensaje.CLIENTE),
                mensajeRepository.countByAutorAndLeidoFalse(AutorMensaje.CLIENTE));
        despuesDelCommit(() -> publisher.panel(evento));
    }

    /** Los avisos por WebSocket salen recién cuando la base confirmó el cambio (o ya, si no hay transacción). */
    private void despuesDelCommit(Runnable accion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    accion.run();
                }
            });
        } else {
            accion.run();
        }
    }

    private Mensaje nuevo(AutorMensaje autor, TipoMensaje tipo, String texto) {
        Mensaje m = new Mensaje();
        m.setAutor(autor);
        m.setTipo(tipo);
        m.setTexto(texto);
        // "leído" solo importa para lo que escribe el cliente (indicador del panel del herrero)
        m.setLeido(autor == AutorMensaje.HERRERO);
        return m;
    }

    private String validarTexto(String texto, int maximo, boolean obligatorio) {
        String limpio = texto == null ? "" : texto.strip();
        if (limpio.isEmpty()) {
            if (obligatorio) {
                throw new ValidacionException("texto", "Escribí un mensaje");
            }
            return null;
        }
        if (limpio.length() > maximo) {
            throw new ValidacionException("texto", "El mensaje es demasiado largo (máximo " + maximo + " caracteres)");
        }
        return limpio;
    }

    private void controlarRitmo(Pedido p, AutorMensaje autor) {
        long ultimoMinuto = mensajeRepository.countByPedido_IdAndAutorAndFechaAfter(p.getId(), autor, LocalDateTime.now().minusMinutes(1));
        if (ultimoMinuto >= MENSAJES_POR_MINUTO) {
            throw new ValidacionException(List.of(new ErrorCampo("texto", "Estás enviando mensajes muy rápido. Esperá unos segundos.")));
        }
    }

    private Pedido pedido(Long id) {
        return pedidoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Pedido " + id));
    }

    private Pedido pedidoPorCodigo(String codigo) {
        try {
            return pedidoRepository.findByCodigoSeguimiento(UUID.fromString(codigo))
                    .orElseThrow(() -> new RecursoNoEncontradoException("Pedido"));
        } catch (IllegalArgumentException e) {
            throw new RecursoNoEncontradoException("Pedido");
        }
    }
}

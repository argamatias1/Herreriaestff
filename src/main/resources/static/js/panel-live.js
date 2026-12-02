// Panel del herrero: actualiza en vivo el contador de mensajes sin leer (menú y tarjetas de pedidos).
(() => {
    'use strict';
    if (!window.HerreriaWS) return;

    function actualizar(evento) {
        document.querySelectorAll('[data-badge-pedidos]').forEach((el) => {
            el.textContent = evento.noLeidosTotal;
            el.hidden = evento.noLeidosTotal === 0;
        });
        document.querySelectorAll(`[data-no-leidos-pedido="${evento.pedidoId}"]`).forEach((el) => {
            el.textContent = `${evento.noLeidosPedido} sin leer`;
            el.hidden = evento.noLeidosPedido === 0;
        });
    }

    HerreriaWS.iniciar(null);
    HerreriaWS.alConectar((cliente) => {
        cliente.subscribe('/topic/panel', (msg) => actualizar(JSON.parse(msg.body)));
    });
})();

// Conexión WebSocket (STOMP) compartida por toda la página: el chat y el contador de no leídos
// usan la MISMA conexión. Se reconecta sola; los módulos se re-suscriben en cada reconexión.
window.HerreriaWS = (() => {
    'use strict';

    let cliente = null;
    let estado = 'conectando';
    const alConectar = [];
    const alCambiarEstado = [];

    function cambiarEstado(nuevo) {
        estado = nuevo;
        alCambiarEstado.forEach((fn) => fn(nuevo));
    }

    function urlWebSocket() {
        const ruta = document.querySelector('meta[name=ws-path]')?.content || '/ws';
        const url = new URL(ruta, window.location.href);
        url.protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        return url.toString();
    }

    return {
        /** Crea la conexión una sola vez. El cliente se identifica con su código; el herrero, con su sesión. */
        iniciar(codigo) {
            if (cliente || typeof StompJs === 'undefined') return;
            cliente = new StompJs.Client({
                brokerURL: urlWebSocket(),
                connectHeaders: codigo ? { codigo } : {},
                reconnectDelay: 3000,          // si se corta (por ejemplo, el servidor dormía), reintenta solo
                heartbeatIncoming: 10000,
                heartbeatOutgoing: 10000,
            });
            cliente.onConnect = () => {
                cambiarEstado('conectado');
                alConectar.forEach((fn) => fn(cliente));
            };
            cliente.onWebSocketClose = () => cambiarEstado('reconectando');
            cliente.onStompError = (frame) => {
                // el servidor rechazó la conexión (código inválido): reintentar no sirve
                console.warn('Chat rechazado:', frame.headers?.message);
                cambiarEstado('rechazado');
                cliente.deactivate();
            };
            cliente.activate();
        },
        /** Ejecuta fn(cliente) en cada conexión (y ya mismo si ya está conectado). */
        alConectar(fn) {
            alConectar.push(fn);
            if (cliente?.connected) fn(cliente);
        },
        alCambiarEstado(fn) {
            alCambiarEstado.push(fn);
            fn(estado);
        },
        estado: () => estado,
        publicar(destino, cuerpo) {
            if (!cliente?.connected) return false;
            cliente.publish({ destination: destino, body: JSON.stringify(cuerpo), headers: { 'content-type': 'application/json' } });
            return true;
        },
    };
})();

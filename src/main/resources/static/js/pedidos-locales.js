// Pedidos del comprador guardados EN ESTE DISPOSITIVO (localStorage). Solo se guarda el código de seguimiento
// (la "llave" de cada pedido) y el nombre del trabajo; el estado y los precios siempre se piden al servidor.
window.PedidosLocales = (() => {
    'use strict';

    const CLAVE = 'herreria.pedidos';
    const UUID = /[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i;

    function leer() {
        try {
            const lista = JSON.parse(window.localStorage.getItem(CLAVE) || '[]');
            return Array.isArray(lista) ? lista.filter((p) => p && UUID.test(p.codigo)) : [];
        } catch {
            return [];          // almacenamiento no disponible (modo privado) o datos dañados
        }
    }

    function escribir(lista) {
        try {
            window.localStorage.setItem(CLAVE, JSON.stringify(lista));
            return true;
        } catch {
            return false;
        }
    }

    return {
        leer,
        /** Agrega (o actualiza el nombre de) un pedido. Los más nuevos van primero. */
        agregar(codigo, producto) {
            const limpio = (UUID.exec(codigo || '') || [''])[0].toLowerCase();
            if (!limpio) return false;
            const lista = leer().filter((p) => p.codigo.toLowerCase() !== limpio);
            const anterior = leer().find((p) => p.codigo.toLowerCase() === limpio);
            lista.unshift({ codigo: limpio, producto: producto || anterior?.producto || '' });
            return escribir(lista.slice(0, 30));
        },
        quitar(codigo) {
            return escribir(leer().filter((p) => p.codigo.toLowerCase() !== String(codigo).toLowerCase()));
        },
        /** Saca el código de un link de seguimiento pegado (o el código solo). */
        extraerCodigo(texto) {
            const m = UUID.exec(texto || '');
            return m ? m[0].toLowerCase() : null;
        },
    };
})();

// Pantalla "Mis pedidos": lista los pedidos guardados en este dispositivo con su estado actual.
// Todo lo que viene del servidor se inserta con textContent (nunca como HTML).
(() => {
    'use strict';

    const raiz = document.getElementById('mis-pedidos');
    if (!raiz || !window.PedidosLocales) return;

    const lista = document.getElementById('mp-lista');
    const vacio = document.getElementById('mp-vacio');
    const cargando = document.getElementById('mp-cargando');
    const errorEl = document.getElementById('mp-error');
    const csrfToken = document.querySelector('meta[name=csrf-token]')?.content;
    const csrfHeader = document.querySelector('meta[name=csrf-header]')?.content;

    const ESTADOS = {
        NUEVO: ['Nuevo', 'nuevo'], POR_VISITAR: ['Por visitar', 'por-visitar'], PRESUPUESTADO: ['Presupuestado', 'presupuestado'],
        ACEPTADO: ['Aceptado', 'aceptado'], TERMINADO: ['Terminado', 'terminado'], RECHAZADO: ['Rechazado', 'rechazado'],
    };
    const peso = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 });
    const fecha = (iso) => `${iso.substring(8, 10)}/${iso.substring(5, 7)}/${iso.substring(0, 4)}`;

    function el(tag, clase, texto) {
        const n = document.createElement(tag);
        if (clase) n.className = clase;
        if (texto !== undefined) n.textContent = texto;
        return n;
    }

    function tarjeta(codigo, contenido) {
        const li = el('li', 'tarjeta pedido-card');
        li.append(...contenido);
        const acciones = el('div', 'mp-acciones');
        const ver = el('a', 'boton boton--chico boton--primario', 'Ver pedido');
        ver.href = `${raiz.dataset.seguimiento}${codigo}`;
        const quitar = el('button', 'boton boton--chico', 'Quitar de la lista');
        quitar.type = 'button';
        quitar.addEventListener('click', () => {
            window.PedidosLocales.quitar(codigo);
            cargar();
        });
        acciones.append(ver, quitar);
        li.append(acciones);
        return li;
    }

    function tarjetaNoDisponible(p) {
        const li = tarjeta(p.codigo, [
            el('strong', 'pedido-card__titulo', p.producto || 'Pedido'),
            el('p', 'nota', 'Este pedido ya no está disponible en el servidor.'),
        ]);
        li.querySelector('a').remove();
        return li;
    }

    function tarjetaPedido(p) {
        const [etiqueta, css] = ESTADOS[p.estado] || [p.estado, 'nuevo'];
        const fila1 = el('div', 'pedido-card__fila');
        fila1.append(el('strong', 'pedido-card__titulo', p.productoNombre), el('span', `estado estado-${css}`, etiqueta));
        const fila2 = el('div', 'pedido-card__fila');
        fila2.append(el('span', 'texto-secundario', p.medidas), el('span', 'pedido-card__precio', peso.format(p.precio)));
        const pie = el('div', 'nota',
            `${fecha(p.fechaCreacion)} · ${p.esPrecioFinal ? 'presupuesto final' : 'estimado'}${p.presupuestoListo && p.estado === 'PRESUPUESTADO' ? ' · esperando tu respuesta' : ''}`);
        return tarjeta(p.codigo, [fila1, fila2, pie]);
    }

    async function cargar() {
        const guardados = window.PedidosLocales.leer();
        lista.replaceChildren();
        errorEl.textContent = '';
        vacio.hidden = guardados.length > 0;
        cargando.hidden = guardados.length === 0;
        if (guardados.length === 0) return;

        try {
            const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };
            if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
            const resp = await fetch(raiz.dataset.api, {
                method: 'POST', headers, body: JSON.stringify({ codigos: guardados.map((p) => p.codigo) }),
            });
            if (!resp.ok) throw new Error();
            const encontrados = new Map((await resp.json()).map((p) => [p.codigo.toLowerCase(), p]));
            const nodos = [];
            for (const g of guardados) {
                const p = encontrados.get(g.codigo.toLowerCase());
                nodos.push(p ? tarjetaPedido(p) : tarjetaNoDisponible(g));
            }
            lista.replaceChildren(...nodos);
        } catch {
            errorEl.textContent = 'No pudimos cargar tus pedidos. Revisá tu conexión y probá de nuevo.';
        } finally {
            cargando.hidden = true;
        }
    }

    // Agregar un pedido pegando su link (por ejemplo, el que te mandaron por WhatsApp)
    document.getElementById('mp-form').addEventListener('submit', (e) => {
        e.preventDefault();
        const campo = document.getElementById('mp-link');
        const codigo = window.PedidosLocales.extraerCodigo(campo.value);
        const msg = document.getElementById('mp-link-error');
        if (!codigo) {
            msg.textContent = 'No encontramos un código de pedido en lo que pegaste. Pegá el link completo.';
            return;
        }
        msg.textContent = '';
        window.PedidosLocales.agregar(codigo, '');
        campo.value = '';
        cargar();
    });

    cargar();
})();

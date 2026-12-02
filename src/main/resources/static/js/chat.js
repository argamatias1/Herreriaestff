// Chat de un pedido (lo usan el cliente y el herrero). Todo el contenido que escriben los usuarios se
// inserta con textContent, nunca como HTML, para que nadie pueda inyectar código en el chat.
(() => {
    'use strict';

    const raiz = document.getElementById('chat');
    if (!raiz || !window.HerreriaWS) return;

    const esCliente = raiz.dataset.modo === 'cliente';
    const csrfToken = document.querySelector('meta[name=csrf-token]')?.content;
    const csrfHeader = document.querySelector('meta[name=csrf-header]')?.content;
    const lista = document.getElementById('chat-mensajes');
    const form = document.getElementById('chat-form');
    const texto = document.getElementById('chat-texto');
    const inputFoto = document.getElementById('chat-foto');
    const errorEl = document.getElementById('chat-error');
    const conexionEl = document.getElementById('chat-conexion');
    const botonEnviar = form.querySelector('button[type=submit]');

    const ESTADOS = {
        NUEVO: { etiqueta: 'Nuevo', paso: 1, css: 'nuevo' },
        POR_VISITAR: { etiqueta: 'Por visitar', paso: 2, css: 'por-visitar' },
        PRESUPUESTADO: { etiqueta: 'Presupuestado', paso: 3, css: 'presupuestado' },
        ACEPTADO: { etiqueta: 'Aceptado', paso: 4, css: 'aceptado' },
        TERMINADO: { etiqueta: 'Terminado', paso: 5, css: 'terminado' },
        RECHAZADO: { etiqueta: 'Rechazado', paso: 0, css: 'rechazado' },
    };
    const peso = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 2, minimumFractionDigits: 0 });

    const vistos = new Set();
    let ultimoId = 0;
    let ultimaFecha = '';
    let estadoPedido = raiz.dataset.estado;
    let ultimaTarjeta = null;        // el presupuesto más reciente: es el único "vigente"
    let leyendo = false;

    // ------------------------------------------------------------ utilidades

    function headersSeguros() {
        const h = { Accept: 'application/json' };
        if (csrfToken && csrfHeader) h[csrfHeader] = csrfToken;
        return h;
    }

    function mostrarError(mensaje) {
        errorEl.textContent = mensaje || '';
    }

    function el(tag, clase, contenido) {
        const nodo = document.createElement(tag);
        if (clase) nodo.className = clase;
        if (contenido !== undefined) nodo.textContent = contenido;
        return nodo;
    }

    const hora = (iso) => iso.substring(11, 16);
    const dia = (iso) => iso.substring(8, 10) + '/' + iso.substring(5, 7) + '/' + iso.substring(0, 4);

    // ------------------------------------------------------------ estado del pedido (barra de progreso)

    function aplicarEstado(nombre) {
        if (!nombre || !ESTADOS[nombre]) return;
        estadoPedido = nombre;
        const info = ESTADOS[nombre];
        const progreso = document.getElementById('progreso');
        progreso.querySelectorAll('li').forEach((li) => {
            const paso = Number(li.dataset.paso);
            li.classList.toggle('hecho', info.paso > 0 && paso < info.paso);
            li.classList.toggle('actual', paso === info.paso);
        });
        progreso.classList.toggle('progreso--cerrado', info.paso === 0);
        document.getElementById('progreso-rechazado').hidden = info.paso !== 0;

        // chips de estado de la página (cliente y panel)
        // el panel del herrero: el selector de estado sigue al estado real, y no se reenvía un presupuesto ya aceptado
        const selector = document.getElementById('estado');
        if (selector) selector.value = nombre;
        document.querySelectorAll('[data-oculto-si-aceptado]').forEach((nodo) => {
            nodo.hidden = nombre === 'ACEPTADO' || nombre === 'TERMINADO';
        });
        document.querySelectorAll('[data-estado-chip]').forEach((chip) => {
            chip.className = `estado estado-${info.css}`;
            chip.textContent = info.etiqueta;
        });
        actualizarTarjetas();
    }

    // ------------------------------------------------------------ tarjetas de presupuesto

    function actualizarTarjetas() {
        lista.querySelectorAll('.msg--tarjeta').forEach((tarjeta) => {
            const acciones = tarjeta.querySelector('.tarjeta__acciones');
            const pie = tarjeta.querySelector('.tarjeta__estado');
            const pdf = tarjeta.querySelector('.tarjeta__pdf');
            acciones.hidden = true;
            // el PDF refleja el presupuesto vigente: solo lo ofrece la tarjeta más reciente
            if (pdf) pdf.hidden = !(tarjeta === ultimaTarjeta && ['PRESUPUESTADO', 'ACEPTADO', 'TERMINADO'].includes(estadoPedido));
            if (tarjeta !== ultimaTarjeta) {
                pie.textContent = 'Reemplazado por un presupuesto más nuevo';
            } else if (estadoPedido === 'PRESUPUESTADO') {
                if (esCliente) {
                    acciones.hidden = false;
                    pie.textContent = '';
                } else {
                    pie.textContent = 'Esperando la respuesta del cliente';
                }
            } else if (estadoPedido === 'ACEPTADO' || estadoPedido === 'TERMINADO') {
                pie.textContent = '✓ Presupuesto aceptado';
            } else {
                pie.textContent = 'Presupuesto no vigente';
            }
        });
    }

    function crearTarjeta(m) {
        const t = el('div', 'msg msg--tarjeta');
        t.dataset.id = m.id;
        t.append(el('span', 'tarjeta__etiqueta', 'Presupuesto final'));
        t.append(el('div', 'precio', peso.format(m.monto)));
        if (m.texto) t.append(el('p', 'nota', m.texto));

        const acciones = el('div', 'tarjeta__acciones');
        const aceptar = el('button', 'boton boton--primario', 'Aceptar');
        aceptar.type = 'button';
        aceptar.addEventListener('click', () => aceptarPresupuesto(aceptar));
        const consultar = el('button', 'boton', 'Consultar');
        consultar.type = 'button';
        consultar.addEventListener('click', () => {
            texto.value = 'Tengo una consulta sobre el presupuesto: ';
            texto.focus();
        });
        acciones.append(aceptar, consultar);
        if (raiz.dataset.pdfUrl) {
            const pdf = el('a', 'boton boton--chico tarjeta__pdf', 'Descargar PDF');
            pdf.href = raiz.dataset.pdfUrl;
            pdf.target = '_blank';
            pdf.rel = 'noopener';
            t.append(pdf);
        }
        t.append(acciones, el('p', 'tarjeta__estado nota'), el('time', 'msg__hora', hora(m.fecha)));
        return t;
    }

    async function aceptarPresupuesto(boton) {
        boton.disabled = true;
        mostrarError('');
        try {
            const resp = await fetch(raiz.dataset.aceptarUrl, { method: 'POST', headers: headersSeguros() });
            const datos = await resp.json();
            if (!resp.ok) throw new Error(datos.mensaje || 'No se pudo aceptar el presupuesto');
            mostrar(datos);
        } catch (e) {
            mostrarError(e.message);
            boton.disabled = false;
        }
    }

    // ------------------------------------------------------------ mensajes

    function mostrar(m) {
        if (vistos.has(m.id)) return;
        vistos.add(m.id);
        ultimoId = Math.max(ultimoId, m.id);

        const cerca = lista.scrollHeight - lista.scrollTop - lista.clientHeight < 80;
        const fecha = dia(m.fecha);
        if (fecha !== ultimaFecha) {
            lista.append(el('div', 'msg--fecha', fecha));
            ultimaFecha = fecha;
        }

        let nodo;
        if (m.tipo === 'SISTEMA') {
            nodo = el('div', 'msg msg--sistema', m.texto);
        } else if (m.tipo === 'PRESUPUESTO') {
            nodo = crearTarjeta(m);
            ultimaTarjeta = nodo;
        } else {
            // los mensajes del cliente van a la derecha en naranja; los del herrero, a la izquierda en gris
            nodo = el('div', `msg ${m.autor === 'CLIENTE' ? 'msg--cliente' : 'msg--herrero'}`);
            if (m.tieneFoto) {
                const enlace = el('a', 'msg__foto');
                enlace.href = raiz.dataset.fotoUrl + m.id;
                enlace.target = '_blank';
                enlace.rel = 'noopener';
                const img = el('img');
                img.src = raiz.dataset.fotoUrl + m.id;
                img.alt = 'Foto enviada en el chat';
                img.loading = 'lazy';
                img.addEventListener('load', () => { if (cerca) lista.scrollTop = lista.scrollHeight; });
                enlace.append(img);
                nodo.append(enlace);
            }
            if (m.texto) nodo.append(el('span', 'msg__texto', m.texto));
            nodo.append(el('time', 'msg__hora', hora(m.fecha)));
        }
        lista.append(nodo);
        document.getElementById('chat-vacio').hidden = true;
        aplicarEstado(m.estadoPedido);

        const propio = esCliente ? m.autor === 'CLIENTE' : m.autor === 'HERRERO';
        if (cerca || propio) lista.scrollTop = lista.scrollHeight;
        if (!esCliente && m.autor === 'CLIENTE') marcarLeidos();
    }

    async function cargar() {
        try {
            const resp = await fetch(`${raiz.dataset.mensajesUrl}?despues=${ultimoId}`, { headers: headersSeguros() });
            if (!resp.ok) return;
            (await resp.json()).forEach(mostrar);
            document.getElementById('chat-vacio').hidden = vistos.size > 0;
        } catch { /* sin red: se reintenta solo */ }
    }

    // El herrero marca como leído lo que ve en pantalla (para el indicador de no leídos)
    async function marcarLeidos() {
        if (esCliente || !raiz.dataset.leerUrl || leyendo || document.visibilityState !== 'visible') return;
        leyendo = true;
        try {
            await fetch(raiz.dataset.leerUrl, { method: 'POST', headers: headersSeguros() });
        } finally {
            leyendo = false;
        }
    }
    document.addEventListener('visibilitychange', marcarLeidos);

    // ------------------------------------------------------------ enviar

    function enviarTexto(contenido) {
        const limpio = contenido.trim();
        if (!limpio) return false;
        if (!HerreriaWS.publicar(`/app/chat/${raiz.dataset.codigo}`, { texto: limpio })) {
            mostrarError('Sin conexión con el chat. Reconectando…');
            return false;
        }
        mostrarError('');
        return true;
    }

    form.addEventListener('submit', (e) => {
        e.preventDefault();
        if (enviarTexto(texto.value)) texto.value = '';
        texto.focus();
    });

    // Respuestas rápidas (solo cliente)
    raiz.querySelectorAll('[data-rapida]').forEach((boton) => {
        boton.addEventListener('click', () => enviarTexto(boton.dataset.rapida));
    });

    // Fotos: van por HTTP (no por WebSocket) para no cargar el canal con archivos
    inputFoto.addEventListener('change', async () => {
        const archivo = inputFoto.files[0];
        if (!archivo) return;
        if (!['image/jpeg', 'image/png', 'image/webp'].includes(archivo.type)) {
            mostrarError('Solo se pueden enviar fotos JPG, PNG o WebP.');
        } else if (archivo.size > 2 * 1024 * 1024) {
            mostrarError('La foto pesa más de 2 MB.');
        } else {
            mostrarError('');
            botonEnviar.disabled = true;
            const datos = new FormData();
            datos.append('foto', archivo);
            if (texto.value.trim()) datos.append('texto', texto.value.trim());
            try {
                const resp = await fetch(raiz.dataset.fotoEnviarUrl, { method: 'POST', body: datos, headers: headersSeguros() });
                const cuerpo = await resp.json().catch(() => ({}));
                if (!resp.ok) throw new Error(cuerpo.mensaje || 'No se pudo enviar la foto');
                texto.value = '';
                mostrar(cuerpo);
            } catch (e) {
                mostrarError(e.message);
            } finally {
                botonEnviar.disabled = false;
            }
        }
        inputFoto.value = '';
    });

    // ------------------------------------------------------------ conexión

    const TEXTOS_CONEXION = {
        conectado: 'En línea',
        conectando: 'Conectando…',
        reconectando: 'Reconectando…',
        rechazado: 'Sin acceso al chat',
    };
    let sondeo = null;

    HerreriaWS.alCambiarEstado((estado) => {
        conexionEl.textContent = TEXTOS_CONEXION[estado] || '';
        conexionEl.dataset.estado = estado;
        // Si el WebSocket no está disponible (red, proxy, servidor dormido), el chat sigue andando
        // consultando cada 5 segundos hasta que vuelva la conexión.
        if (estado === 'conectado') {
            clearInterval(sondeo);
            sondeo = null;
        } else if (!sondeo) {
            sondeo = setInterval(cargar, 5000);
        }
    });

    aplicarEstado(estadoPedido);
    cargar();
    marcarLeidos();
    HerreriaWS.iniciar(esCliente ? raiz.dataset.codigo : null);
    HerreriaWS.alConectar((cliente) => {
        cliente.subscribe(`/topic/chat/${raiz.dataset.codigo}`, (msg) => mostrar(JSON.parse(msg.body)));
        cargar();           // completa lo que pudo llegar mientras estuvo desconectado
    });
})();

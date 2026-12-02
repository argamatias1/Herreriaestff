// Formulario de pedido: muestra los campos según el tipo de trabajo y recalcula el estimado en vivo.
(() => {
    'use strict';

    const form = document.getElementById('form-pedido');
    if (!form) return;

    const productos = window.PRODUCTOS || [];
    const urlEstimado = form.dataset.estimadoUrl;
    const urlFotos = form.dataset.fotosUrl;
    const galeria = document.getElementById('galeria');
    const MAX_FOTOS = 3;
    const MAX_BYTES = 2 * 1024 * 1024;

    // Qué campos usa cada unidad de medida y cómo se llaman
    const CONFIG_UNIDAD = {
        M2:           { ancho: 'Ancho (m)', alto: 'Alto (m)', cantidad: 'Cantidad de piezas' },
        METRO_LINEAL: { ancho: 'Largo (m)', cantidad: 'Cantidad de piezas' },
        ESCALON:      { cantidad: 'Cantidad de escalones' },
        UNIDAD:       { cantidad: 'Cantidad' },
    };
    const UNIDAD_MINIMA = { M2: 'm²', METRO_LINEAL: 'm', ESCALON: 'escalones', UNIDAD: 'unidades' };

    const peso = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 });
    const numero = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 });

    const el = {
        campos: {
            ancho: form.querySelector('[data-campo=ancho]'),
            alto: form.querySelector('[data-campo=alto]'),
            cantidad: form.querySelector('[data-campo=cantidad]'),
        },
        terminacion: form.querySelector('#terminacionId'),
        notaMinimo: document.getElementById('nota-minimo'),
        total: document.getElementById('estimado-total'),
        lineas: document.getElementById('estimado-lineas'),
        mensaje: document.getElementById('estimado-mensaje'),
        fotos: document.getElementById('fotos'),
        errorFotos: document.getElementById('error-fotos'),
    };
    const input = (campo) => el.campos[campo].querySelector('input');

    const productoElegido = () => {
        const marcado = form.querySelector('input[name=productoId]:checked');
        return marcado ? productos.find((p) => String(p.id) === marcado.value) : null;
    };

    // ---- Mostrar solo los campos que corresponden al trabajo elegido
    let primeraCarga = true;
    function actualizarProducto() {
        const p = productoElegido();
        const cfg = p ? CONFIG_UNIDAD[p.unidadMedida] : null;

        for (const [campo, cont] of Object.entries(el.campos)) {
            const usa = !cfg || campo in cfg;      // sin selección se muestran todos
            cont.hidden = !usa;
            input(campo).disabled = !usa;          // los campos ocultos no se envían
            input(campo).required = usa && !!cfg && campo !== 'cantidad';
            if (cfg && usa) cont.querySelector('label').textContent = cfg[campo];
        }

        // Terminaciones disponibles para este trabajo
        const guardada = primeraCarga ? el.terminacion.dataset.valor : el.terminacion.value;
        el.terminacion.length = 1;                 // deja solo "Sin terminación"
        (p ? p.terminaciones : []).forEach((t) => el.terminacion.add(new Option(t.nombre, t.id)));
        el.terminacion.value = guardada || '';
        if (el.terminacion.value !== (guardada || '')) el.terminacion.value = '';
        primeraCarga = false;

        // Medida mínima
        if (p && Number(p.medidaMinima) > 0) {
            el.notaMinimo.textContent = `Medida mínima que se cotiza: ${numero.format(p.medidaMinima)} ${UNIDAD_MINIMA[p.unidadMedida]}.`;
            el.notaMinimo.hidden = false;
        } else {
            el.notaMinimo.hidden = true;
        }
        mostrarGaleria(p);
        pedirEstimado();
    }

    // Fotos de trabajos hechos del producto elegido
    function mostrarGaleria(p) {
        const ids = p ? p.fotoIds || [] : [];
        galeria.hidden = ids.length === 0;
        galeria.querySelector('.galeria__fotos').replaceChildren(...ids.map((id) => {
            const img = document.createElement('img');
            img.src = urlFotos + id;
            img.alt = `Trabajo realizado: ${p.nombre}`;
            img.loading = 'lazy';
            return img;
        }));
    }

    // ---- Estimado en vivo (con espera de 250 ms para no llamar en cada tecla)
    let temporizador = null;
    let controlador = null;

    function mostrarMensaje(texto) {
        el.total.textContent = '—';
        el.lineas.replaceChildren();
        el.mensaje.textContent = texto;
        el.mensaje.hidden = false;
    }

    function mostrarEstimado(datos) {
        el.total.textContent = peso.format(datos.total);
        el.lineas.replaceChildren(...datos.lineas.map((l) => {
            const li = document.createElement('li');
            const concepto = document.createElement('span');
            const monto = document.createElement('span');
            concepto.textContent = l.concepto;     // textContent: nunca interpreta HTML
            monto.textContent = peso.format(l.monto);
            li.append(concepto, monto);
            return li;
        }));
        el.mensaje.textContent = datos.aplicoMedidaMinima
            ? `Se cotizó la medida mínima de ${numero.format(datos.medidaMinima)} ${UNIDAD_MINIMA[productoElegido().unidadMedida]}.`
            : '';
        el.mensaje.hidden = !datos.aplicoMedidaMinima;
    }

    function pedirEstimado() {
        clearTimeout(temporizador);
        temporizador = setTimeout(async () => {
            const p = productoElegido();
            if (!p) return mostrarMensaje('Elegí un trabajo y cargá las medidas para ver el estimado.');

            const cfg = CONFIG_UNIDAD[p.unidadMedida];
            const params = new URLSearchParams({ productoId: p.id, cantidad: input('cantidad').value || '1' });
            for (const campo of ['ancho', 'alto']) {
                if (!(campo in cfg)) continue;
                if (!input(campo).value) return mostrarMensaje('Cargá las medidas para ver el estimado.');
                params.set(campo, input(campo).value);
            }
            if (el.terminacion.value) params.set('terminacionId', el.terminacion.value);

            controlador?.abort();                   // si hay una consulta anterior en curso, se cancela
            controlador = new AbortController();
            try {
                const resp = await fetch(`${urlEstimado}?${params}`, {
                    signal: controlador.signal, headers: { Accept: 'application/json' },
                });
                const datos = await resp.json();
                if (resp.ok) mostrarEstimado(datos);
                else mostrarMensaje(datos.mensaje || 'No pudimos calcular el estimado.');
            } catch (e) {
                if (e.name !== 'AbortError') mostrarMensaje('No pudimos calcular el estimado. Probá de nuevo.');
            }
        }, 250);
    }

    // ---- Control de fotos en el navegador (el servidor las vuelve a validar)
    el.fotos.addEventListener('change', () => {
        const archivos = [...el.fotos.files];
        let error = '';
        if (archivos.length > MAX_FOTOS) error = `Podés subir hasta ${MAX_FOTOS} fotos.`;
        else if (archivos.some((f) => f.size > MAX_BYTES)) error = 'Cada foto puede pesar hasta 2 MB.';
        el.errorFotos.textContent = error;
        if (error) el.fotos.value = '';
    });

    form.addEventListener('change', (e) => {
        if (e.target.name === 'productoId') actualizarProducto();
        else if (e.target !== el.fotos) pedirEstimado();
    });
    form.addEventListener('input', (e) => {
        if (e.target.type === 'number') pedirEstimado();
    });

    actualizarProducto();
})();

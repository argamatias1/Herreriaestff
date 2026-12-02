// Formulario de producto (panel): muestra los campos según el modo y la unidad, maneja la lista
// de materiales y calcula la vista previa del precio con lo que hay en pantalla (sin guardar).
(() => {
    'use strict';

    const form = document.getElementById('form-producto');
    if (!form) return;

    const urlPreview = form.dataset.previewUrl;
    const unidad = form.querySelector('#unidadMedida');
    const radios = form.querySelectorAll('input[name=modoCalculo]');
    const bloqueSimple = document.getElementById('bloque-simple');
    const bloqueMateriales = document.getElementById('bloque-materiales');
    const filas = document.getElementById('filas-materiales');
    const plantilla = document.getElementById('tpl-material');

    const peso = new Intl.NumberFormat('es-AR', { style: 'currency', currency: 'ARS', maximumFractionDigits: 0 });
    const numero = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 });

    const UNIDADES = {
        M2:           { por: 'por m²',       minima: 'Medida mínima (m²)',            pv: ['ancho', 'alto', 'cantidad'] },
        METRO_LINEAL: { por: 'por metro',    minima: 'Medida mínima (metros)',        pv: ['ancho', 'cantidad'] },
        ESCALON:      { por: 'por escalón',  minima: 'Cantidad mínima de escalones',  pv: ['cantidad'] },
        UNIDAD:       { por: 'por unidad',   minima: 'Cantidad mínima de unidades',   pv: ['cantidad'] },
    };
    const modo = () => form.querySelector('input[name=modoCalculo]:checked')?.value || 'SIMPLE';

    // ---- Modo y unidad
    function actualizarModo() {
        const simple = modo() === 'SIMPLE';
        bloqueSimple.hidden = !simple;
        bloqueMateriales.hidden = simple;
        // lo que está oculto no se envía ni entra en la vista previa
        bloqueSimple.querySelectorAll('input').forEach((i) => (i.disabled = !simple));
        bloqueMateriales.querySelectorAll('input, select, button').forEach((i) => (i.disabled = simple));
    }

    function actualizarUnidad() {
        const u = UNIDADES[unidad.value];
        form.querySelector('[data-etiqueta-precio]').textContent = `Precio ${u.por} ($)`;
        form.querySelector('[data-etiqueta-mano]').textContent = `Mano de obra ${u.por} ($)`;
        form.querySelector('[data-etiqueta-por]').textContent = u.por;
        form.querySelector('[data-etiqueta-minima]').textContent = u.minima;

        // una terminación "por m²" solo sirve en trabajos medidos en m²
        form.querySelectorAll('input[name=terminacionIds]').forEach((c) => {
            const noAplica = c.dataset.porM2 === 'true' && unidad.value !== 'M2';
            c.disabled = noAplica;
            if (noAplica) c.checked = false;
            c.parentElement.classList.toggle('deshabilitada', noAplica);
            c.title = noAplica ? 'Se cobra por m²: solo sirve en trabajos medidos en m²' : '';
        });

        document.querySelectorAll('[data-pv]').forEach((el) => {
            el.hidden = !u.pv.includes(el.dataset.pv);
        });
        actualizarTerminacionesPreview();
    }

    // ---- Lista de materiales
    let siguiente = filas.querySelectorAll('.fila-material').length;

    function etiquetarUso(fila) {
        const sel = fila.querySelector('select');
        fila.querySelector('[data-uso-label]').textContent = sel.selectedOptions[0]?.dataset.uso || '';
    }
    filas.querySelectorAll('.fila-material').forEach(etiquetarUso);

    document.getElementById('btn-agregar-material').addEventListener('click', () => {
        const html = plantilla.innerHTML.replaceAll('__I__', String(siguiente++));
        filas.insertAdjacentHTML('beforeend', html);
        filas.lastElementChild.querySelector('select').focus();
    });
    filas.addEventListener('click', (e) => {
        if (e.target.closest('[data-quitar]')) {
            e.target.closest('.fila-material').remove();
            pedirVistaPrevia();
        }
    });
    filas.addEventListener('change', (e) => {
        if (e.target.matches('select')) etiquetarUso(e.target.closest('.fila-material'));
    });

    // ---- Vista previa
    const pv = {
        ancho: document.getElementById('pvAncho'), alto: document.getElementById('pvAlto'),
        cantidad: document.getElementById('pvCantidad'), terminacion: document.getElementById('pvTerminacion'),
        total: document.getElementById('pv-total'), mensaje: document.getElementById('pv-mensaje'),
        lineas: document.getElementById('pv-lineas'), interno: document.getElementById('pv-interno'),
        costo: document.getElementById('pv-costo'), margen: document.getElementById('pv-margen'),
    };

    function actualizarTerminacionesPreview() {
        const actual = pv.terminacion.value;
        pv.terminacion.length = 1;
        form.querySelectorAll('input[name=terminacionIds]:checked').forEach((c) => {
            pv.terminacion.add(new Option(c.dataset.nombre, c.value));
        });
        pv.terminacion.value = actual;
        if (pv.terminacion.value !== actual) pv.terminacion.value = '';
    }

    function limpiar(mensaje) {
        pv.total.textContent = '—';
        pv.mensaje.textContent = mensaje;
        pv.lineas.replaceChildren();
        pv.interno.hidden = true;
    }

    let temporizador = null;
    let controlador = null;

    function pedirVistaPrevia() {
        clearTimeout(temporizador);
        temporizador = setTimeout(async () => {
            // URLSearchParams: se envía como formulario normal (el token CSRF va dentro de los datos)
            const datos = new URLSearchParams(new FormData(form));
            const u = UNIDADES[unidad.value];
            if (u.pv.includes('ancho')) datos.set('pvAncho', pv.ancho.value);
            if (u.pv.includes('alto')) datos.set('pvAlto', pv.alto.value);
            datos.set('pvCantidad', pv.cantidad.value || '1');
            if (pv.terminacion.value) datos.set('pvTerminacionId', pv.terminacion.value);

            controlador?.abort();
            controlador = new AbortController();
            try {
                const resp = await fetch(urlPreview, {
                    method: 'POST', body: datos, signal: controlador.signal, headers: { Accept: 'application/json' },
                });
                const r = await resp.json();
                if (!resp.ok) return limpiar(r.mensaje || 'No se pudo calcular.');

                pv.total.textContent = peso.format(r.total);
                pv.mensaje.textContent = r.aplicoMedidaMinima
                    ? `Se cobró la medida mínima (${numero.format(r.medidaCobrada)}).` : '';
                pv.lineas.replaceChildren(...r.lineas.map((l) => {
                    const li = document.createElement('li');
                    const a = document.createElement('span');
                    const b = document.createElement('span');
                    a.textContent = l.concepto;
                    b.textContent = peso.format(l.monto);
                    li.append(a, b);
                    return li;
                }));
                pv.costo.textContent = peso.format(r.subtotal);
                pv.margen.textContent = `${peso.format(r.margen)} (${numero.format(r.margenPct)} %)`;
                pv.interno.hidden = false;
            } catch (e) {
                if (e.name !== 'AbortError') limpiar('No se pudo calcular la vista previa.');
            }
        }, 400);
    }

    // ---- Eventos
    form.addEventListener('change', (e) => {
        if (e.target === unidad) actualizarUnidad();
        if (e.target.name === 'modoCalculo') actualizarModo();
        if (e.target.name === 'terminacionIds') actualizarTerminacionesPreview();
        pedirVistaPrevia();
    });
    form.addEventListener('input', (e) => {
        if (e.target.type === 'number') pedirVistaPrevia();
    });
    document.getElementById('vista-previa').addEventListener('input', pedirVistaPrevia);
    document.getElementById('vista-previa').addEventListener('change', pedirVistaPrevia);

    actualizarModo();
    actualizarUnidad();
    pedirVistaPrevia();
})();

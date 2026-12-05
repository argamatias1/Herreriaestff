// Navegación común: botón de volver (arriba a la izquierda) y menú lateral del comprador.
(() => {
    'use strict';

    // ---------------------------------------------------------- Volver
    const volver = document.getElementById('btn-volver');
    if (volver) {
        const quitarBarra = (ruta) => (ruta.length > 1 ? ruta.replace(/\/$/, '') : ruta);
        const inicio = new URL(volver.dataset.inicio, window.location.origin);
        const enInicio = quitarBarra(window.location.pathname) === quitarBarra(inicio.pathname);

        if (!enInicio) {                                   // en la pantalla de inicio no hay a dónde volver
            volver.hidden = false;
            volver.addEventListener('click', () => {
                // Si el visitante vino de otra pantalla de ESTE sitio, vuelve a esa; si no (link directo,
                // pestaña nueva), va al inicio. Así el botón nunca lo saca de la aplicación.
                let vinoDeAca = false;
                try {
                    vinoDeAca = !!document.referrer && new URL(document.referrer).origin === window.location.origin;
                } catch { /* referrer inválido: se trata como "no vino de acá" */ }
                if (vinoDeAca && window.history.length > 1) window.history.back();
                else window.location.href = inicio.href;
            });
        }
    }

    // ---------------------------------------------------------- Menú del comprador
    const boton = document.getElementById('btn-menu');
    const menu = document.getElementById('menu-publico');
    if (boton && menu) {
        const abrir = () => {
            menu.hidden = false;
            boton.setAttribute('aria-expanded', 'true');
            document.body.classList.add('con-menu');
            menu.querySelector('a, button')?.focus();
        };
        const cerrar = () => {
            menu.hidden = true;
            boton.setAttribute('aria-expanded', 'false');
            document.body.classList.remove('con-menu');
            boton.focus();
        };
        boton.addEventListener('click', abrir);
        menu.addEventListener('click', (e) => {
            if (e.target.closest('[data-cerrar]')) cerrar();
        });
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && !menu.hidden) cerrar();
        });
    }
})();

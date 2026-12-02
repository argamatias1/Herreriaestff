// Botón "Copiar link" de la pantalla de confirmación.
(() => {
    const boton = document.getElementById('btn-copiar');
    const campo = document.getElementById('link');
    if (!boton || !campo) return;

    boton.addEventListener('click', async () => {
        try {
            await navigator.clipboard.writeText(campo.value);
        } catch {
            campo.select();                    // navegadores viejos o sin https
            document.execCommand('copy');
        }
        const texto = boton.querySelector('span');
        texto.textContent = '¡Link copiado!';
        setTimeout(() => (texto.textContent = 'Copiar link'), 2000);
    });
})();

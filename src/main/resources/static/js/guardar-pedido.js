// En la confirmación y en el seguimiento: recuerda el pedido en este dispositivo para "Mis pedidos".
(() => {
    const datos = document.getElementById('datos-pedido');
    if (datos && window.PedidosLocales) {
        window.PedidosLocales.agregar(datos.dataset.codigo, datos.dataset.producto);
    }
})();

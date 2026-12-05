# Capturas del README

Las imágenes se generan solas con datos de demostración (pedidos en distintos estados, un chat con presupuesto,
mensajes sin leer y materiales desactualizados):

| Archivo | Qué muestra |
|---|---|
| `01-inicio.png` | Inicio del cliente con la grilla de trabajos |
| `02-pedido-estimado.png` | Formulario de pedido con el estimado en vivo y su desglose |
| `03-chat-cliente.png` | Chat del cliente con la barra de progreso y la tarjeta de presupuesto |
| `04-panel-pedidos.png` | Lista de pedidos del herrero con contadores, filtros y mensajes sin leer |
| `05-panel-pedido.png` | Detalle de un pedido con el chat y "Cómo se calculó" |
| `06-panel-producto.png` | Edición de un producto con la vista previa de precio |
| `07-panel-materiales.png` | Tabla de materiales con los precios desactualizados en amarillo |
| `08-presupuesto-pdf.png` | El PDF del presupuesto (el archivo real está en `presupuesto-demo.pdf`) |
| `09-menu-modo.png` | Menú del comprador con el cambio de modo Comprador / Vendedor |
| `10-panel-resumen.png` | Resumen del vendedor: ventas, pedidos por estado y lo que más se pide |

## Regenerarlas

Cuando cambie el diseño:

```bash
mvn spring-boot:run                       # en una terminal: la app LIMPIA (los datos de ejemplo se cargan solos)
node docs/capturas/generar-capturas.js    # en otra
```

Necesita Node con el paquete `playwright` (y Chromium), y `pdftoppm` + ImageMagick para convertir el PDF.
Reiniciá la app antes de volver a correrlo: el script crea pedidos de ejemplo y no los borra.
El logo de demo está en `demo/logo.png`.

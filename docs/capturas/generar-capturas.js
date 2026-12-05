/*
 * Genera las capturas del README con datos de demostración.
 *
 * Cómo usarlo:
 *   1) Levantá la app LIMPIA (los datos de ejemplo del perfil dev se cargan solos):  mvn spring-boot:run
 *   2) node docs/capturas/generar-capturas.js          (necesita el paquete "playwright" y Chromium instalados)
 *   3) El PDF se convierte a imagen con pdftoppm (poppler-utils) y ImageMagick; si faltan, se guarda solo el .pdf
 *
 * Crea pedidos de ejemplo, un chat con presupuesto, etc. Corre sobre una base en memoria: se pierde al reiniciar.
 * Variables opcionales: BASE (por defecto http://localhost:8080), HERRERO_USER / HERRERO_PASS.
 */
const { chromium } = require('playwright');
const { execSync } = require('child_process');
const fs = require('fs');
const path = require('path');

const BASE = process.env.BASE || 'http://localhost:8080';
const USER = process.env.HERRERO_USER || 'herrero';
const PASS = process.env.HERRERO_PASS || 'herrero1234';
const SALIDA = __dirname;
const LOGO = path.join(__dirname, 'demo', 'logo.png');

const MOVIL = { width: 390, height: 844 };
const ESCRITORIO = { width: 1000, height: 900 };

async function esperarFuentes(p) {
  await p.evaluate(() => document.fonts.ready);
  await p.waitForTimeout(300);
}

async function foto(p, nombre, opciones = {}) {
  await esperarFuentes(p);
  await p.screenshot({ path: path.join(SALIDA, nombre), ...opciones });
  console.log('  ✓', nombre);
}

/** Un cliente pide un presupuesto desde el formulario público. Devuelve el link de seguimiento. */
async function pedir(contexto, { producto, medidas, terminacion, nombre, telefono, zona, descripcion }) {
  const p = await contexto.newPage();
  await p.goto(`${BASE}/pedir`);
  await p.click(`label.opcion:has-text("${producto}")`);
  if (medidas.ancho) await p.fill('#ancho', String(medidas.ancho));
  if (medidas.alto) await p.fill('#alto', String(medidas.alto));
  if (medidas.cantidad) await p.fill('#cantidad', String(medidas.cantidad));
  if (terminacion) await p.selectOption('#terminacionId', { label: terminacion });
  await p.waitForFunction(() => document.getElementById('estimado-total').textContent.includes('$'));
  if (descripcion) await p.fill('#descripcion', descripcion);
  await p.fill('#clienteNombre', nombre);
  await p.fill('#clienteTelefono', telefono);
  await p.fill('#zona', zona);
  await p.click('button[type=submit]');
  await p.waitForURL(/pedido\/enviado/);
  const link = await p.inputValue('#link');
  await p.close();
  return link;
}

(async () => {
  // --lang: la interfaz nativa del navegador (por ejemplo el botón de elegir archivos) sale en español
  const b = await chromium.launch({ args: ['--lang=es-419'], env: { ...process.env, LANGUAGE: 'es_419' } });
  const nuevoContexto = (viewport, escala = 2) => b.newContext({ viewport, deviceScaleFactor: escala, locale: 'es-AR' });

  // ------------------------------------------------------------------ herrero: sesión y logo
  const ctxH = await nuevoContexto(ESCRITORIO, 1.5);
  const h = await ctxH.newPage();
  await h.goto(`${BASE}/panel/login`);
  await h.fill('#username', USER);
  await h.fill('#password', PASS);
  await h.click('button[type=submit]');
  await h.waitForURL('**/panel/resumen');
  await h.goto(`${BASE}/panel/negocio`);
  await h.setInputFiles('#logo', LOGO);
  await h.click('button:has-text("Guardar")');
  await h.waitForSelector('.mensaje--ok');

  // ------------------------------------------------------------------ pedidos de ejemplo
  console.log('Creando pedidos de ejemplo…');
  const ctxC = await nuevoContexto(MOVIL);
  await pedir(ctxC, { producto: 'Escalera caracol', medidas: { cantidad: 8 }, nombre: 'Martín Ríos', telefono: '11 5123-4455', zona: 'Haedo' });
  await pedir(ctxC, { producto: 'Portón corredizo', medidas: { ancho: 3.2, alto: 2 }, terminacion: 'Pintura sintética', nombre: 'Diego Fernández', telefono: '11 6234-8890', zona: 'Castelar' });
  await pedir(ctxC, { producto: 'Baranda de balcón', medidas: { ancho: 3.5 }, nombre: 'Carolina Suárez', telefono: '11 4455-7012', zona: 'Ramos Mejía' });
  const linkLaura = await pedir(ctxC, {
    producto: 'Reja de ventana', medidas: { ancho: 2, alto: 1.5 }, terminacion: 'Pintura sintética',
    nombre: 'Laura Díaz', telefono: '11 4444-1111', zona: 'Ituzaingó',
    descripcion: 'Reja para la ventana del living, planta baja. Prefiero un diseño simple, con barrotes verticales.',
  });
  const linkJulieta = await pedir(ctxC, { producto: 'Reja de ventana', medidas: { ancho: 1.2, alto: 1 }, nombre: 'Julieta Acosta', telefono: '11 3344-9021', zona: 'Morón' });

  // estados de los pedidos más viejos, desde el panel
  async function cambiarEstado(cliente, estado) {
    await h.goto(`${BASE}/panel/pedidos`);
    await h.click(`.pedido-card:has-text("${cliente}")`);
    await h.selectOption('#estado', estado);
    await h.click('button:has-text("Guardar estado")');
    await h.waitForSelector('.mensaje--ok');
  }
  await cambiarEstado('Martín Ríos', 'TERMINADO');
  await cambiarEstado('Diego Fernández', 'ACEPTADO');
  await cambiarEstado('Carolina Suárez', 'POR_VISITAR');

  // ------------------------------------------------------------------ chat de Laura (tiempo real, cliente + herrero)
  console.log('Armando el chat de Laura…');
  const laura = await ctxC.newPage();
  await laura.goto(linkLaura);
  await laura.waitForSelector('#chat-conexion[data-estado=conectado]');
  await h.goto(`${BASE}/panel/pedidos`);
  await h.click('.pedido-card:has-text("Laura Díaz")');
  await h.waitForSelector('#chat-conexion[data-estado=conectado]');
  const pedidoUrlLaura = h.url();

  async function cliente(texto) {
    await laura.fill('#chat-texto', texto);
    await laura.press('#chat-texto', 'Enter');
    await h.waitForFunction((t) => [...document.querySelectorAll('.msg--cliente .msg__texto')].some((e) => e.textContent.includes(t)), texto.slice(0, 15));
  }
  async function herrero(texto) {
    await h.fill('#chat-texto', texto);
    await h.press('#chat-texto', 'Enter');
    await laura.waitForFunction((t) => [...document.querySelectorAll('.msg--herrero .msg__texto')].some((e) => e.textContent.includes(t)), texto.slice(0, 15));
  }
  await cliente('Hola, ¿cuánto tarda?');
  await herrero('Hola Laura, unos 10 días hábiles desde que confirmás.');
  await laura.click('.chat__rapidas >> text=¿Se puede pagar en cuotas?');
  await h.waitForFunction(() => [...document.querySelectorAll('.msg--cliente .msg__texto')].some((e) => e.textContent.includes('cuotas')));
  await herrero('Sí, hasta 3 cuotas sin interés con transferencia.');

  // el herrero fija el precio final y manda el presupuesto
  await h.fill('#precioFinal', '188200');
  await h.click('button:has-text("Guardar precio final")');
  await h.waitForSelector('.mensaje--ok');
  await h.fill('#nota', 'Incluye colocación y pintura sintética');
  await h.click('button:has-text("Enviar presupuesto al chat")');
  await h.waitForSelector('.mensaje--ok');
  await laura.waitForSelector('.msg--tarjeta .tarjeta__pdf:not([hidden])');

  // el PDF (como lo descarga el cliente)
  const hrefPdf = await laura.getAttribute('.msg--tarjeta .tarjeta__pdf', 'href');
  const respuestaPdf = await laura.request.get(new URL(hrefPdf, BASE).toString());
  fs.writeFileSync(path.join(SALIDA, 'presupuesto-demo.pdf'), await respuestaPdf.body());

  // Julieta deja un mensaje sin leer (se ve el indicador en el panel)
  const julieta = await ctxC.newPage();
  await julieta.goto(linkJulieta);
  await julieta.waitForSelector('#chat-conexion[data-estado=conectado]');
  await julieta.fill('#chat-texto', 'Hola, ¿hacen la visita sin costo?');
  await julieta.press('#chat-texto', 'Enter');
  await julieta.waitForSelector('.msg--cliente');
  await julieta.waitForTimeout(500);

  // ------------------------------------------------------------------ capturas
  console.log('Sacando capturas…');
  const c = await (await nuevoContexto(MOVIL)).newPage();

  // 01 · inicio
  await c.goto(`${BASE}/`);
  await foto(c, '01-inicio.png');

  // 02 · pedido con estimado en vivo
  await c.goto(`${BASE}/pedir`);
  await c.click('label.opcion:has-text("Reja de ventana")');
  await c.fill('#ancho', '2');
  await c.fill('#alto', '1.5');
  await c.selectOption('#terminacionId', { label: 'Pintura sintética' });
  await c.waitForFunction(() => document.getElementById('estimado-total').textContent.includes('188'));
  await c.evaluate(() => window.scrollTo(0, document.querySelector('.paso-titulo:nth-of-type(2), h2.paso-titulo:nth-of-type(2)')?.getBoundingClientRect().top + window.scrollY - 80));
  await c.evaluate(() => {
    const titulo = [...document.querySelectorAll('.paso-titulo')].find((e) => e.textContent.includes('Medidas'));
    window.scrollTo(0, titulo.getBoundingClientRect().top + window.scrollY - 76);
  });
  // el selector de archivos nativo sale en inglés en este navegador sin interfaz: se oculta solo para la captura
  await c.evaluate(() => { document.querySelector('#fotos').closest('.campo').style.display = 'none'; });
  await foto(c, '02-pedido-estimado.png');

  // 09 · menú del comprador con el cambio de modo
  await c.goto(`${BASE}/`);
  await c.click('#btn-menu');
  await foto(c, '09-menu-modo.png');

  // 03 · chat del cliente con la tarjeta de presupuesto
  await laura.reload();
  await laura.waitForSelector('.msg--tarjeta');
  await laura.waitForSelector('#chat-conexion[data-estado=conectado]');
  await laura.evaluate(() => {
    const chat = document.getElementById('chat');
    window.scrollTo(0, chat.getBoundingClientRect().top + window.scrollY - 72);
    const lista = document.getElementById('chat-mensajes');
    lista.scrollTop = lista.scrollHeight;
  });
  await foto(laura, '03-chat-cliente.png');

  // 04 · lista de pedidos del panel (móvil)
  const hm = await (await (async () => {
    const ctx = await nuevoContexto(MOVIL);
    const p = await ctx.newPage();
    await p.goto(`${BASE}/panel/login`);
    await p.fill('#username', USER);
    await p.fill('#password', PASS);
    await p.click('button[type=submit]');
    await p.waitForURL('**/panel/resumen');
    return ctx;
  })()).pages()[0];
  await hm.goto(`${BASE}/panel/pedidos`);
  await hm.waitForSelector('.pedido-card');
  await foto(hm, '04-panel-pedidos.png');

  // 05 · detalle del pedido (escritorio): chat + cómo se calculó
  await h.goto(pedidoUrlLaura);
  await h.waitForSelector('#chat-conexion[data-estado=conectado]');
  await h.waitForSelector('.msg--tarjeta');
  await h.waitForSelector('text=Cómo se calculó');
  await h.evaluate(() => {
    const lista = document.getElementById('chat-mensajes');
    lista.scrollTop = lista.scrollHeight;
  });
  await foto(h, '05-panel-pedido.png', { fullPage: true });

  // 06 · edición de producto con vista previa
  await h.goto(`${BASE}/panel/productos`);
  await h.click('.producto-fila:has-text("Reja de ventana") a.producto-fila__nombre');
  await h.waitForFunction(() => document.getElementById('pv-total').textContent.includes('$'));
  await h.evaluate(() => { document.querySelector('#fotos').closest('section').style.display = 'none'; });   // idem (selector de archivos nativo)
  await foto(h, '06-panel-producto.png', { clip: { x: 0, y: 0, width: 1000, height: 1225 }, fullPage: true });

  // 07 · materiales con los precios desactualizados en amarillo
  await h.goto(`${BASE}/panel/materiales`);
  await h.waitForSelector('.fila-aviso');
  await foto(h, '07-panel-materiales.png', { clip: { x: 0, y: 0, width: 1000, height: 560 }, fullPage: true });

  // 10 · resumen del vendedor (escritorio)
  await h.goto(`${BASE}/panel/resumen`);
  await h.waitForSelector('.kpis');
  await foto(h, '10-panel-resumen.png', { fullPage: true });

  await b.close();

  // 08 · PDF → imagen
  try {
    const pdf = path.join(SALIDA, 'presupuesto-demo.pdf');
    const base = path.join(SALIDA, '_pdf');
    execSync(`pdftoppm -r 130 -png -singlefile "${pdf}" "${base}"`);
    execSync(`convert "${base}.png" -trim +repage -bordercolor white -border 36 -bordercolor '#d9dce0' -border 1 -strip "${path.join(SALIDA, '08-presupuesto-pdf.png')}"`);
    fs.unlinkSync(`${base}.png`);
    console.log('  ✓ 08-presupuesto-pdf.png');
  } catch (e) {
    console.log('  (no se pudo convertir el PDF a imagen: instalá poppler-utils e ImageMagick)', e.message);
  }
  console.log('Listo. Capturas en', SALIDA);
})().catch((e) => { console.error(e); process.exit(1); });

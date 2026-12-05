# Herrería · Presupuestos online

[![CI](https://github.com/argamatias1/Herreriaestff/actions/workflows/ci.yml/badge.svg)](https://github.com/argamatias1/Herreriaestff/actions/workflows/ci.yml)

**Demo en vivo:** https://herreria-presupuestos.onrender.com  
<sub>Está en el plan gratuito de Render: si nadie la visitó en los últimos ~15 minutos, la primera carga tarda 1 o 2 minutos en "despertar". El panel del herrero (`/panel`) pide usuario y contraseña.</sub>

Aplicación web para una herrería: los clientes piden presupuestos de trabajos en hierro, ven un **precio estimado al instante** y **chatean en tiempo real** con el herrero; el herrero gestiona pedidos, productos, materiales y precios desde un panel, y envía el presupuesto final en **PDF**.

Proyecto de portafolio hecho con **Java 21 + Spring Boot 3**, pensado para el celular (mobile-first) y para correr en un servidor chico (512 MB).

## Qué hace

**Para el cliente** (sin crear cuenta):
- Elige el tipo de trabajo, carga las medidas y la terminación y ve el **estimado en vivo**, con desglose (materiales, mano de obra, terminación).
- Sube hasta 3 fotos y envía el pedido. Recibe un **link de seguimiento** secreto (copiable o por WhatsApp).
- **Mis pedidos**: los pedidos hechos desde el dispositivo quedan guardados en él (solo en ese navegador) y se ven con su estado actual; también se puede sumar un pedido pegando su link.
- Menú con **Cómo funciona**, **Preguntas frecuentes** y **Contacto** (WhatsApp, zona de trabajo, validez y condiciones de pago), y un **botón de volver** en todas las pantallas.
- Desde ese link ve el estado del pedido en una barra de progreso, **chatea en tiempo real** (texto y fotos, con respuestas rápidas), descarga el **presupuesto en PDF** y lo **acepta** con un botón.

**Vendedor y comprador desde el mismo dispositivo:** el menú tiene un selector de modo. Un herrero con la sesión abierta pasa de la tienda al panel (y de vuelta) sin volver a ingresar, y puede hacer pedidos como comprador con la misma sesión.

**Para el herrero** (con usuario y contraseña):
- **Primer ingreso guiado**: carga los datos del negocio, materiales, terminaciones y sus primeros productos paso a paso. Los productos y precios no están en el código: los edita él.
- **Resumen**: lo vendido (total y del mes), lo que está en negociación, el porcentaje de presupuestos aceptados, los pedidos por estado, lo que más se pide y avisos de lo que requiere atención.
- **Pedidos**: contadores, filtros por estado, detalle con fotos, cambio de estado, precio final, chat con indicador de mensajes sin leer y el cálculo completo (costo y margen).
- **Productos**: precio simple (por m², metro, escalón o unidad) o **por materiales** (lista de materiales + mano de obra), con una **vista previa** del precio mientras edita. Duplicar, activar/desactivar, reordenar y fotos de ejemplo.
- **Materiales y precios**: marca en amarillo los precios con más de 30 días, **aumento masivo** en dos pasos (vista previa y confirmación) e **historial** de cambios. Los pedidos ya enviados conservan los precios con que se calcularon.

## Capturas

> Capturas con datos de demostración. Se regeneran con un script: ver [`docs/capturas/`](docs/capturas/LEEME.md). El PDF de ejemplo está en [`presupuesto-demo.pdf`](docs/capturas/presupuesto-demo.pdf).

| Inicio | Estimado en vivo | Chat |
|---|---|---|
| ![Inicio](docs/capturas/01-inicio.png) | ![Estimado](docs/capturas/02-pedido-estimado.png) | ![Chat](docs/capturas/03-chat-cliente.png) |

| Pedidos (panel) | Detalle del pedido | Producto y vista previa |
|---|---|---|
| ![Pedidos](docs/capturas/04-panel-pedidos.png) | ![Detalle](docs/capturas/05-panel-pedido.png) | ![Producto](docs/capturas/06-panel-producto.png) |

| Materiales | Presupuesto en PDF |
|---|---|
| ![Materiales](docs/capturas/07-panel-materiales.png) | ![PDF](docs/capturas/08-presupuesto-pdf.png) |

| Menú y cambio de modo | Resumen del vendedor |
|---|---|
| ![Menú](docs/capturas/09-menu-modo.png) | ![Resumen](docs/capturas/10-panel-resumen.png) |

## Tecnologías

| Área | Tecnología |
|---|---|
| Lenguaje y framework | Java 21, Spring Boot 3.5, Maven |
| Vistas | Spring Web + Thymeleaf (renderizado en el servidor), CSS propio y JavaScript sin frameworks |
| Datos | Spring Data JPA, PostgreSQL (producción) y H2 en memoria (desarrollo), migraciones con Flyway |
| Seguridad | Spring Security (login del herrero, BCrypt, CSRF) |
| Tiempo real | Spring WebSocket con STOMP (`@stomp/stompjs` incluido sin build) |
| PDF | OpenPDF |
| Tests | JUnit 5, Mockito, MockMvc, cliente WebSocket real |
| Despliegue | Docker multi-etapa, Render, Neon (PostgreSQL), GitHub Actions |

## Arquitectura

```mermaid
flowchart LR
    N[Navegador<br/>Thymeleaf + JS] -- HTTP --> C[Controllers]
    N -- WebSocket / STOMP --> W[ChatSecurityInterceptor<br/>+ ChatStompController]
    C --> S[Services]
    W --> S
    S --> R[Repositories JPA]
    R --> DB[(PostgreSQL)]
    S --> P[Calculadora de presupuesto<br/>Generador de PDF]
```

Estructura por capas en `com.herreria.presupuestos`:

```
config/       Seguridad, WebSocket, propiedades de la app, formato de números
controller/   Páginas públicas, API del estimado y del chat · controller/panel/ → panel del herrero
service/      Lógica de negocio (calculadora, pedidos, chat, productos, precios, PDF...)
repository/   Spring Data JPA
model/        Entidades y enums
dto/          Formularios y objetos que viajan a las vistas
```

Decisiones que vale la pena destacar:
- **`CalculadoraPresupuestoService` es una clase pura** (sin base de datos): recibe producto, terminación y medidas y devuelve el desglose. Cubre precio simple y por materiales, medida mínima, cargo fijo, margen y redondeo, con tests unitarios con cuentas verificables a mano.
- **El precio se recalcula siempre en el servidor** al enviar el pedido; el estimado del navegador es solo informativo.
- **Snapshot de precios**: cada pedido guarda una copia del cálculo, así un aumento de precios no cambia presupuestos viejos.
- **El margen de ganancia nunca llega al cliente**: se reparte en los renglones del desglose y ni la API ni el PDF lo exponen.
- **Chat seguro**: el cliente solo entra con el código secreto (UUID) de su pedido y solo puede suscribirse y escribir en *su* canal (los destinos se validan con una expresión regular estricta, sin comodines); el autor de cada mensaje lo decide el servidor; el WebSocket acepta solo el mismo origen.
- **Esquema solo con migraciones** (`ddl-auto=validate`): el mismo SQL corre en H2 y PostgreSQL.
- **Resiliencia del chat**: se reconecta solo y, si el WebSocket no está disponible (proxy, servidor dormido), sigue funcionando por consulta periódica.

## Correrlo en local

Requisitos: **Java 21** y **Maven**. No hace falta instalar ninguna base de datos.

```bash
mvn spring-boot:run
```

Abrí http://localhost:8080. Arranca con el perfil `dev`: base H2 en memoria con **datos de ejemplo** (productos, materiales, terminaciones) que se pierden al reiniciar.

- Panel del herrero: http://localhost:8080/panel · usuario `herrero` · contraseña `herrero1234` (**solo para desarrollo**).
- Para ver el **primer ingreso guiado** como en producción (base vacía): `SPRING_PROFILES_ACTIVE=dev,vacio mvn spring-boot:run`

Tests (usan H2, no necesitan nada más): `mvn test`

### Con PostgreSQL y Docker (como en producción)

```bash
# 1) PostgreSQL local
docker run -d --name pg -e POSTGRES_USER=herreria -e POSTGRES_PASSWORD=herreria -e POSTGRES_DB=herreria -p 5432:5432 postgres:16

# 2) La app (construye la imagen y corre con el perfil prod)
docker build -t herreria-presupuestos .
docker run --rm -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/herreria -e DB_USER=herreria -e DB_PASSWORD=herreria \
  -e ADMIN_USER=herrero -e ADMIN_PASSWORD=una-clave-larga herreria-presupuestos
```

En Linux agregá `--add-host=host.docker.internal:host-gateway` al `docker run` de la app. En producción la base arranca **vacía**: entrá a `/panel` y el sistema te guía para cargar todo.

## Variables de entorno

Nada sensible está en el código ni en el repositorio. Hay una plantilla en [`.env.example`](.env.example).

| Variable | Obligatoria | Descripción |
|---|---|---|
| `DB_URL` | Sí (prod) | URL **JDBC** de PostgreSQL, p. ej. `jdbc:postgresql://host/base?sslmode=require` |
| `DB_USER` | Sí (prod) | Usuario de la base |
| `DB_PASSWORD` | Sí (prod) | Contraseña de la base |
| `ADMIN_USER` | Sí | Usuario del herrero |
| `ADMIN_PASSWORD` | Sí | Contraseña del herrero (mínimo 8 caracteres) |
| `PORT` | No | Puerto HTTP. Render lo define solo; por defecto 8080 |
| `SPRING_PROFILES_ACTIVE` | No | `prod` ya viene activado en el Dockerfile; en local el defecto es `dev` |
| `JAVA_OPTS` | No | Opciones de la JVM (el Dockerfile ya trae valores para 512 MB) |
| `SPRING_FLYWAY_LOCATIONS` | No | **Modo demo:** con el valor `classpath:db/migration,classpath:db/dev` la base arranca con el catálogo de ejemplo (ver abajo) |

Si falta `ADMIN_USER` / `ADMIN_PASSWORD` (o la contraseña es corta) la aplicación **se niega a arrancar** con un mensaje claro, para no publicar un panel sin protección.

## Publicarlo en Render con una base PostgreSQL de Neon

### 1. Base de datos en Neon
1. Creá una cuenta en [neon.tech](https://neon.tech) y un proyecto nuevo (región cercana a la de Render).
2. En **Connection Details** copiá la cadena de conexión. Conviene la conexión **directa** (desactivá el switch *Connection pooling*): la app ya limita su propio pool a 5 conexiones.
3. Se ve así: `postgresql://USUARIO:CONTRASEÑA@HOST/BASE?sslmode=require`. Separala en tres variables:
   - `DB_URL` → `jdbc:postgresql://HOST/BASE?sslmode=require` (le agregás `jdbc:` adelante y sacás usuario y contraseña)
   - `DB_USER` → `USUARIO`
   - `DB_PASSWORD` → `CONTRASEÑA`

No hay que crear tablas: Flyway las crea solo al primer arranque.

### 2. Servicio web en Render
1. Subí el proyecto a un repositorio de GitHub.
2. En [render.com](https://render.com): **New + → Blueprint** y elegí el repo (usa [`render.yaml`](render.yaml)). O **New + → Web Service**, runtime **Docker**, plan **Free**, *Health Check Path* `/actuator/health`.
3. Cargá las cinco variables (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `ADMIN_USER`, `ADMIN_PASSWORD`) en **Environment**.
4. Desplegá. Cuando esté **Live**, entrá a `https://<tu-servicio>.onrender.com/panel`, iniciá sesión y completá el primer ingreso guiado.

Render pasa el puerto en `PORT` y la app lo lee. Cada `git push` vuelve a desplegar (`autoDeploy`).

### Modo demo (catálogo de ejemplo en producción)
Por defecto la base de producción arranca **vacía** y el primer ingreso guiado te pide cargar todo. Para mostrar la app funcionando desde el primer minuto, definí en Render esta variable de entorno y volvé a desplegar:

```
SPRING_FLYWAY_LOCATIONS = classpath:db/migration,classpath:db/dev
```

Flyway carga entonces los mismos datos de ejemplo del modo desarrollo: una herrería de ejemplo, 5 materiales (dos con el precio desactualizado), 3 terminaciones y 4 trabajos (portón, reja, escalera y baranda). Después editás todo desde el panel: **Mi herrería** (nombre, WhatsApp, margen), **Materiales**, **Terminaciones** y **Productos**. Los datos de ejemplo se cargan una sola vez; lo que cambies después no se pisa al reiniciar.

### Cosas a tener en cuenta del plan gratuito
- **Render duerme el servicio tras ~15 min sin tráfico**: el primer acceso tarda cerca de un minuto en despertar y los chats abiertos se reconectan solos.
- **Neon (0,5 GB)**: las fotos se guardan en la base (como `bytea`); con fotos de hasta 2 MB se llena de a poco. Para un portafolio alcanza de sobra.
- La imagen ya está ajustada a **512 MB** (`MaxRAMPercentage=55`, `SerialGC`, hilos de Tomcat limitados). Medido con la base real: unos 275 MB en uso tras un recorrido completo.

## Seguridad

- Solo el herrero inicia sesión; todo lo de `/panel/**` exige su rol. Contraseña con BCrypt, sesión con cookie `Secure` + `HttpOnly`, CSRF activado.
- El cliente accede a su pedido, fotos, chat y PDF **solo con el código secreto** (UUID aleatorio) de su link; las páginas con código no se indexan y no se guardan en caché.
- **Límite de intentos en el login**: 5 fallos desde una misma IP en 15 minutos bloquean esa IP por 15 minutos (y 30 fallos entre todas las IPs bloquean el login general, para frenar ataques repartidos). Mientras dura el bloqueo ni una contraseña correcta entra. El control está dentro de la autenticación, no en un filtro por URL, así que no se esquiva cambiando la ruta. Los valores se pueden cambiar en `application.yml` (`herreria.seguridad.login.*`).
- **IP real del visitante**: detrás de Render se toma de `X-Forwarded-For` con la válvula nativa de Tomcat (`forward-headers-strategy: native`), que usa la entrada más a la derecha no confiable. Lo que un atacante escriba a la izquierda del header no sirve para cambiar su IP.
- **Honeypot** en el formulario de pedido: un campo oculto (fuera de pantalla, fuera del orden de tabulación) que solo completa un bot. Si llega con algo, no se crea el pedido ni se guarda lo que escribió.
- Validación de entrada con Bean Validation y mensajes en español. Las fotos se validan por **firma del archivo** (no por la extensión) y por tamaño.
- Los mensajes del chat se muestran como texto, nunca como HTML.
- El contenedor corre como usuario **no-root** y el endpoint público `/actuator/health` solo dice `UP`/`DOWN`.

## Limitaciones conocidas

- Una sola instancia: el chat usa un *broker* en memoria. Para escalar a varias instancias habría que pasar a un broker externo.
- Un único usuario herrero, definido por variables de entorno (cambiar la contraseña requiere reiniciar).
- Los bloqueos del login viven en memoria: se reinician al reiniciar el servicio (en Render gratuito, cada vez que "despierta"). Con una contraseña larga alcanza.
- Si Render pone más proxies de los habituales delante de la app, la "IP del visitante" podría ser la de un proxy y no la de la persona; en ese caso hay que ajustar `server.tomcat.remoteip.internal-proxies`. El límite global de 30 intentos protege igual.
- El honeypot frena a los bots simples que rellenan todos los campos, no a un atacante dedicado ni a spam hecho a mano. Si hiciera falta algo más fuerte, el siguiente paso es un captcha o un límite de pedidos por IP.
- El PDF se genera al descargarlo: el logo, las condiciones de pago y los días de validez salen de la configuración *actual* del negocio (el cliente, el trabajo y el precio salen de lo guardado en el pedido).
- El logo del PDF solo admite JPG o PNG.

## Tests

`mvn test` ejecuta más de **200 tests**: unitarios de la calculadora, reglas de seguridad del chat, integración con MockMvc y pruebas de punta a punta con un cliente WebSocket real. El flujo completo también se probó en un navegador contra PostgreSQL 16 y dentro del contenedor Docker con límite de 512 MB.

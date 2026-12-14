# OrdenExpress Mueblería — Frontend (Vue.js 3)

Las reglas compartidas (restricciones, backlog, roles, reglas de negocio, errores) están en el `CLAUDE.md` de la carpeta padre. Este archivo tiene solo lo específico del frontend. Si algo choca con el archivo padre, avisa antes de programar. Este proyecto es **solo la vista**: consume la API REST del backend (carpeta `backend/`).

## Comandos
- Instalar: `npm install`
- Ejecutar: `npm run dev` (puerto **5173**, el único origen que el backend permite por CORS; si cambia, hay que avisar)
- Compilar: `npm run build`
- El backend corre en `http://localhost:8080`. Tómalo de la variable de entorno de Vite `VITE_API_URL`, no lo escribas fijo en los componentes.

## Al cerrar una historia
Bloque para la tarjeta de Trello en `docs/trello/`: **Interfaz Humano-Máquina** (componentes Vue que intervienen), **Arquitectura** (endpoint consumido, método y ruta), **Estructura de datos** (JSON enviado y recibido) y **Algoritmo** (paso a paso de la lógica).

## Stack y convenciones
- **Vue 3** con Vite y **Composition API** (`<script setup>`), Vue Router y **Axios** con `async/await` y `try/catch`. Una sola instancia de Axios con interceptor que agrega `Authorization: Bearer <token>`.
- **CSS3 puro** con Flexbox y Grid, con variables CSS para la paleta. **Sin librerías de UI pesadas** (nada de Bootstrap, Tailwind ni Vuetify) y sin gráficos 3D.
- Componentes y archivos en español y PascalCase (`VistaCatalogo.vue`, `TarjetaMueble.vue`).
- Organización: `src/vistas/`, `src/componentes/`, `src/servicios/` (un servicio por módulo: `cuentaServicio.js`, `muebleServicio.js`, `carritoServicio.js`, `pedidoServicio.js`, `resenaServicio.js`), `src/router/`, `src/estado/` (sesión) y `src/estilos/`.
- **Mobile-first y responsive** (Chrome, Firefox, Safari, Edge). Cada tabla debe tener una versión usable en móvil.

## Restricciones del frontend
1. **Nunca calcules bolívares ni totales oficiales:** solo muestra lo que entrega el backend con `Intl.NumberFormat('es-VE')`. Excepción: una vista previa informativa, claramente secundaria, al escribir el precio en el formulario de registro/edición de mueble.
2. **`localStorage` solo para renderizar la interfaz** (token, id, nombre, rol). Ocultar un botón no es seguridad: el backend valida todo y puede responder 401/403.
3. **Valida el 100 % de los campos obligatorios antes de enviar** (vacíos, formatos, rangos) y muestra **modales o alertas claras** ante cualquier error HTTP, leyendo siempre `respuesta.data.mensaje`.
4. No hay subida de archivos: la foto del mueble es una **URL** http/https, con vista previa.
5. Un 401 (sesión vencida o inválida) limpia la sesión y redirige al ingreso. *(En Cambiar Contraseña el backend responde 400 si la clave actual es errónea, así no expulsa al usuario).*

## Pantallas (Sprint 1 + Sprint 2)
Una guarda de ruta redirige al ingreso si no hay sesión y bloquea según el rol.

| Pantalla | Quién | Alcance actualizado (Sprint 2) |
|---|---|---|
| Iniciar sesión (`VistaIngreso.vue`) | pública | Requisito técnico. |
| Crear cuenta (`VistaRegistro.vue`) | pública | Tras el 201 lleva al ingreso (no inicia sesión sola). |
| Mi cuenta / Datos personales (`VistaDatosPersonales.vue`) | **todos** (`ADMIN`, `GESTOR`, `CLIENTE`) | **Consultar Cuenta** desde `GET /api/cuentas/yo` para todos los roles. `ADMIN` y `CLIENTE` pueden editar sus datos (`PUT /api/cuentas/yo`); el `GESTOR` los ve en **solo lectura**. Incluye sección **Cambiar Contraseña** (`PUT /api/cuentas/yo/contrasena`) habilitada para **todos los roles**. |
| Gestión de roles (`VistaGestionRoles.vue`) | `ADMIN` | Lista de cuentas y selector de rol; no puede cambiar el suyo. |
| Catálogo (`VistaCatalogo.vue`) | todos | Cuadrícula, buscador, filtro de categorías, precio en USD y Bs. "Añadir al carrito" solo `CLIENTE`. |
| Detalle de mueble (`VistaDetalleMueble.vue`) | todos | Ficha completa + sección **Reseñas**: promedio de estrellas, listado (`GET /api/resenas?idMueble={id}`), formulario para añadir reseña (`CLIENTE`, múltiples permitidas; mostrar mensaje claro si backend responde `403` por no haberlo comprado), botón Editar en reseñas propias (`CLIENTE`) y botón Eliminar con confirmación en reseñas propias (`CLIENTE`) o en cualquiera (`ADMIN`). |
| Inventario (`VistaInventario.vue`) | `ADMIN`, `GESTOR` | Ven cifra de unidades. Registrar mueble + botón **Editar** (`ADMIN`, `GESTOR`, modal precargado) + botón **Eliminar** con modal de confirmación (**solo `ADMIN`**). |
| Carrito (`VistaCarrito.vue`) | `CLIENTE` | Controles **− / +** por ítem llamando a `PUT /api/carrito/items/{idMueble}` (manejar `409` "Stock insuficiente" sin corromper la vista), eliminar ítem, datos de entrega precargados, descargar Pre-orden y enviar a WhatsApp. |
| Mis pedidos (`VistaMisPedidos.vue`) | `CLIENTE` | Listado cronológico, descarga de Pre-orden, eliminar en `PENDIENTE` y botón **Editar datos de entrega** solo en `PENDIENTE` (`PUT /api/pedidos/{id}`). |
| Pedidos recibidos (`VistaPedidosRecibidos.vue`) | `ADMIN`, `GESTOR` | Bandeja global. `ADMIN` solo lectura. `GESTOR`: aprobar, rechazar, eliminar y **aplicar `ajusteUsd`** en pedidos `PENDIENTE` (`PUT /api/pedidos/{id}`), mostrando el ajuste y los totales recalculados. |

## Contrato de la API (autenticación: `Authorization: Bearer <token>`)

### Endpoints Sprint 1 (activos)
| Método y ruta | Quién | Cuerpo / respuesta |
|---|---|---|
| `POST /api/cuentas/ingresar` | pública | `{correo, clave}` → `{token, id, nombre, apellido, correo, telefono, direccion, rol}` |
| `POST /api/cuentas/registro` | pública | `{nombre, apellido, correo, clave, telefono, direccion?}` → 201 cuenta |
| `PUT /api/cuentas/yo` | ADMIN, CLIENTE | `{nombre, apellido, correo, telefono, direccion?}` → cuenta |
| `GET /api/cuentas` | ADMIN | lista de cuentas |
| `PUT /api/cuentas/{id}/rol` | ADMIN | `{rol: "ADMIN"\|"GESTOR"\|"CLIENTE"}` |
| `POST /api/muebles` | ADMIN, GESTOR | `{nombre, categoria, descripcion, dimensiones:{ancho,alto,profundidad}, material, urlFoto, precioUsd, unidades}` → 201 mueble |
| `GET /api/muebles?busqueda=&categoria=` | todos | lista (`unidades` solo ADMIN/GESTOR) |
| `GET /api/muebles/categorias` | todos | lista de categorías |
| `GET /api/muebles/{id}` | todos | detalle de un mueble (`unidades` solo ADMIN/GESTOR; 404 si no existe) |
| `GET /api/carrito` | CLIENTE | → `{items:[...], cantidadItems, totalUsd, totalBs}` |
| `POST /api/carrito/items` | CLIENTE | `{idMueble, cantidad}` → 201 carrito |
| `DELETE /api/carrito/items/{idMueble}` | CLIENTE | → 200 carrito recalculado |
| `POST /api/pedidos` | CLIENTE | `{nombre, apellido, telefono, direccion}` → 201 pedido con `enlaceWhatsapp` |
| `GET /api/pedidos/{id}/preorden` | CLIENTE (dueño) | → 200 PDF (`responseType: 'blob'`) |
| `GET /api/pedidos` | todos | lista de pedidos (CLIENTE los suyos; ADMIN/GESTOR todos) |
| `GET /api/pedidos/{id}` | todos | detalle del pedido |
| `PUT /api/pedidos/{id}/aprobar` | GESTOR | → pedido `APROBADO` (descuenta stock) |
| `PUT /api/pedidos/{id}/rechazar` | GESTOR | → pedido `RECHAZADO` |
| `DELETE /api/pedidos/{id}` | CLIENTE, GESTOR | → 204 sin cuerpo |

### Endpoints Sprint 2 (nuevos — por consumir)
| Método y ruta | Quién | Cuerpo / respuesta |
|---|---|---|
| `PUT /api/muebles/{id}` | ADMIN, GESTOR | `{nombre, categoria, descripcion, dimensiones:{ancho,alto,profundidad}, material, urlFoto, precioUsd, unidades}` → 200 mueble actualizado |
| `DELETE /api/muebles/{id}` | ADMIN | sin cuerpo → 204 sin cuerpo |
| `PUT /api/carrito/items/{idMueble}` | CLIENTE | `{cantidad}` → 200 carrito recalculado. 409 "Stock insuficiente"; 404 no está en carrito |
| `PUT /api/pedidos/{id}` | CLIENTE, GESTOR | CLIENTE (propio `PENDIENTE`): `{nombre, apellido, telefono, direccion}`. GESTOR (`PENDIENTE`): `{ajusteUsd}` → 200 pedido actualizado (incluye `ajusteUsd`, totales recalculados y nuevo `enlaceWhatsapp`). 409 si ya fue aprobado/rechazado |
| `POST /api/resenas` | CLIENTE | `{idMueble, calificacion, comentario}` → 201 `{id, idMueble, idUsuario, nombreAutor, calificacion, comentario, fechaCreacion, fechaModificacion}`. 403 si no ha comprado el mueble en un pedido `APROBADO` |
| `GET /api/resenas?idMueble={id}` | todos | → 200 `{idMueble, promedioCalificacion, totalResenas, resenas:[...]}` |
| `PUT /api/resenas/{id}` | CLIENTE (autor) | `{calificacion, comentario}` → 200 reseña actualizada |
| `DELETE /api/resenas/{id}` | ADMIN, CLIENTE (autor) | sin cuerpo → 204 sin cuerpo |
| `PUT /api/cuentas/yo/contrasena` | todos | `{claveActual, claveNueva}` → 200 `{"mensaje": "..."}`. 400 clave actual incorrecta o validación |
| `GET /api/cuentas/yo` | todos | → 200 `{id, nombre, apellido, correo, telefono, direccion, rol}` |

## Formato
- El precio y `ajusteUsd` se envían con **punto decimal** (la interfaz acepta coma y la convierte); máximo 2 decimales (`precioUsd > 0`; `ajusteUsd` admite positivo o negativo siempre que el total resultante sea > 0).
- Teléfono: el frontend quita espacios, guiones y paréntesis antes de enviar.
- Dimensiones en **cm** (`ancho`, `alto`, `profundidad`).
- El contador del carrito cuenta **unidades**.
- Estados: `PENDIENTE` amarillo, `APROBADO` verde, `RECHAZADO` rojo.
- La tasa BCV se mantiene fija en el backend; no hacer llamadas a `/api/tasa`.

## Diseño UI/UX
- Fondo `#FAFAFA` / `#FFFFFF`. Acentos nogal `#8D6E63` y `#5D4037`. Texto `#212529`. Textos pequeños en gris con contraste 4.5:1.
- **Verde `#25D366` reservado EXCLUSIVAMENTE para el botón "Enviar Pedido a WhatsApp".**
- Fuente `Inter` (o `Poppins`), tarjetas con `border-radius: 12px`, sombras suaves, maquetación con Grid y Flexbox.
- Cuando un mockup contradiga estos archivos (subida de foto, edición de ítems del pedido, botones de acción de pedido para el ADMIN), **mandan los archivos**.

## Progreso del Frontend

### Sprint 1 (Completado al 100 %)
- [x] Esqueleto base (Vite 5173, Vue Router con guardas, Axios + JWT, sesión en `localStorage`).
- [x] Iniciar sesión (`VistaIngreso.vue`) y Crear cuenta (`VistaRegistro.vue`).
- [x] Datos personales (`VistaDatosPersonales.vue`) y Gestión de roles (`VistaGestionRoles.vue`).
- [x] Catálogo (`VistaCatalogo.vue`, `TarjetaMueble.vue`), Detalle de mueble (`VistaDetalleMueble.vue`) e Inventario / Registrar mueble (`VistaInventario.vue`).
- [x] Carrito (`VistaCarrito.vue`), Pre-orden PDF + WhatsApp, Mis pedidos (`VistaMisPedidos.vue`) y Pedidos recibidos (`VistaPedidosRecibidos.vue`).

### Pendiente (Sprint 2)
- [x] Editar y Eliminar Mueble en `VistaInventario.vue` + `muebleServicio.js` — Jesús
- [ ] Modificar Ítem Carrito (`− / +`) en `VistaCarrito.vue` + `carritoServicio.js` — Guillermo
- [ ] Editar Pedido (`PENDIENTE`: entrega para CLIENTE, `ajusteUsd` para GESTOR) en `VistaMisPedidos.vue` / `VistaPedidosRecibidos.vue` + `pedidoServicio.js` — Guillermo
- [ ] Consultar y Añadir Reseña en `VistaDetalleMueble.vue` + `resenaServicio.js` — Juan
- [x] Modificar Reseña (autor) en `VistaDetalleMueble.vue` + `resenaServicio.js` — Luis
- [x] Eliminar Reseña (autor/ADMIN) en `VistaDetalleMueble.vue` + `resenaServicio.js` — Luis
- [ ] Consultar Cuenta (habilitar ruta para GESTOR en solo lectura) y Cambiar Contraseña (todos los roles) en `VistaDatosPersonales.vue` + `cuentaServicio.js` — Diego
# OrdenExpress Mueblería — Backend (Spring Boot)

Las reglas compartidas (restricciones, backlog, roles, reglas de negocio, errores) están en el `CLAUDE.md` de la carpeta padre. Este archivo tiene solo lo específico del backend. Si algo choca con el archivo padre, avisa antes de programar.

## Comandos (Windows)
- Ejecutar: `.\mvnw.cmd spring-boot:run` (puerto 8080)
- Pruebas: `.\mvnw.cmd test`
- Datos limpios: borrar la carpeta `datos/` y reiniciar (se regenera la semilla).

## Al cerrar una historia
(1) Colección de **Postman** en `docs/pruebas/` (JSON, solo caracteres ASCII, con scripts de verificación; Thunder Client no importa bien los archivos). (2) Bloque para Trello en `docs/trello/`: Interfaz Humano-Máquina, Arquitectura (endpoint y capas), Estructura de datos (nodo JSON exacto) y Algoritmo.

## Stack
Java 25, Maven, **Spring Boot 4.1.2** (Spring Framework 7, Spring Security 7), JJWT 0.12.6 con **`jjwt-gson`** (no `jjwt-jackson`), OpenPDF 1.3.43 (paquete `com.lowagie`) para el PDF.
- **Jackson 3:** los imports son `tools.jackson.*` (por ejemplo `tools.jackson.databind.json.JsonMapper`). Solo las anotaciones siguen en `com.fasterxml.jackson.annotation`. Nunca uses `com.fasterxml.jackson.databind`.
- Entidades y DTO como `record`. Seguridad con DSL de lambdas (sin `.and()`).
- Paquete raíz `com.ordenexpress.orden_express_muebleria`: `configuracion`, `controlador`, `servicio`, `repositorio`, `modelo`, `dto`, `seguridad`, `excepcion`, `util`.
- Prohibido MySQL, PostgreSQL, H2, MongoDB, JPA e Hibernate.

## Convenciones de código
- Nombres de clases en PascalCase y en español (`ServicioArchivoJson`, `CuentaServicio`, `ResenaServicio`).
- Capas: `Controlador` → `Servicio` → `Repositorio` → `ServicioArchivoJson`. El repositorio solo lee y guarda; las reglas de negocio van en el servicio.
- Todo acceso a `datos/*.json` pasa por `ServicioArchivoJson` (candado por archivo, escritura atómica con archivo temporal). Las operaciones "leer y luego escribir" van siempre dentro de `modificarLista`. Si tocan dos archivos (aprobar un pedido y descontar stock, o eliminar un mueble y limpiar carritos), ordena los pasos y compensa si el segundo falla.
- `ServicioArchivoJson` nunca devuelve lista vacía si falla la lectura (lanza `ExcepcionAlmacenamiento`) para no sobrescribir datos reales.
- Validación con `@Valid` y anotaciones en los `record` DTO, con mensajes en español. Errores mediante `ExcepcionNegocio` y `ManejadorGlobalExcepciones`.
- `FiltroAutenticacionJwt` no lleva `@Component` (se instancia en `ConfiguracionSeguridad`).
- Dinero con `BigDecimal`. No uses `stripTrailingZeros` (produce notación científica en el JSON). Para totales, convierte el total en USD, no sumes montos ya redondeados.
- Si falta una propiedad en `application.properties`, la app no arranca: agrégala ahí cuando crees una.

## Seguridad
- Contraseñas con BCrypt (solo procesa 72 bytes: clave de 8 a 64 caracteres y validar `getBytes(UTF_8).length <= 72`).
- JWT HS256, 8 horas, `Authorization: Bearer`, secreto `app.jwt.secreto` (≥ 32 caracteres; variable de entorno `JWT_SECRETO`).
- El filtro **relee el rol desde `usuarios.json` en cada petición**. El `id` de quien actúa sale SIEMPRE del token (`UsuarioAutenticado`), nunca del cuerpo ni de la URL. Permisos con `@PreAuthorize`.
- Rutas públicas (solo POST): `/api/cuentas/ingresar` y `/api/cuentas/registro`. Todo lo demás exige token.
- CORS solo `http://localhost:5173`.
- Cada pedido y cada reseña guardan `timestamp`/`fechaCreacion` e `idUsuario`.

## Reglas técnicas específicas del Sprint 2
- **Tasa BCV fija:** usar directamente `tasa.bcv` de `application.properties` a través de `ConversionMonedaServicio`. No implementar cliente HTTP externo.
- **Eliminar Mueble (`DELETE /api/muebles/{id}`):** solo `ADMIN`. Borra el mueble de `muebles.json` y elimina cualquier ítem con ese `idMueble` en `carritos.json` (sin tocar `pedidos.json`).
- **Editar Pedido (`PUT /api/pedidos/{id}`):** agregar campo `ajusteUsd` en `Pedido` (manejar `null` como `BigDecimal.ZERO` para compatibilidad con pedidos ya guardados en `pedidos.json`). Solo en estado `PENDIENTE` (si no → `409`).
    - `CLIENTE` (dueño): actualiza `entrega` (`nombre`, `apellido`, `telefono`, `direccion`). Ignora/rechaza `ajusteUsd`.
    - `GESTOR`: actualiza `ajusteUsd` (`BigDecimal`, máximo 2 decimales). Recalcula `totalUsd = sumaSubtotalesUsd.add(ajusteUsd)` (si `<= 0` → `400`) y `totalBs = totalUsd.multiply(tasaBcv).setScale(2, HALF_UP)`.
    - Regenerar `enlaceWhatsapp` y reflejar `ajusteUsd` y totales actualizados en `GET /api/pedidos/{id}/preorden`.
- **Reseñas (`datos/resenas.json`):**
    - Entidad `Resena(id, idMueble, idUsuario, nombreAutor, calificacion, comentario, fechaCreacion, fechaModificacion)`.
    - `ResenaRepositorio` usa `ServicioArchivoJson` sobre `"resenas.json"` (asegurar archivo al arrancar).
    - En `POST /api/resenas`, verificar en `MuebleRepositorio` que `idMueble` exista (`404`) y en `PedidoRepositorio` que el `idUsuario` del token tenga al menos un pedido con `estado == EstadoPedido.APROBADO` cuyo listado `items` contenga ese `idMueble` (si no → `403`). Se permiten múltiples reseñas del mismo cliente para el mismo mueble.
    - En `GET /api/resenas?idMueble={id}`, devolver `{idMueble, promedioCalificacion, totalResenas, resenas}` ordenado de más reciente a más antigua (`promedioCalificacion` con 1 o 2 decimales, `0.0` si no hay reseñas).
- **Cambiar Contraseña (`PUT /api/cuentas/yo/contrasena`):** todos los roles. Verificar `claveActual` con `PasswordEncoder.matches`; si no coincide, lanzar `ExcepcionNegocio(HttpStatus.BAD_REQUEST, "La contraseña actual es incorrecta.")` (**NUNCA devolver 401**, porque el frontend cierra la sesión ante un 401). Rechazar si `claveNueva` es igual a `claveActual` (`400`). Guardar nuevo hash BCrypt en `usuarios.json`.
- **Consultar Cuenta (`GET /api/cuentas/yo`):** todos los roles. Lee la cuenta fresca desde `usuarios.json` usando el `id` del token (nunca incluir `hashClave` en la respuesta).

## Datos iniciales
`SemillaServicio` crea el ADMIN y el Gestor si `usuarios.json` está vacío (credenciales en `application.properties`, solo desarrollo; cambiarlas antes de entregar) y, en un sistema nuevo, 6 muebles de ejemplo. Es un requisito técnico, no una historia.

## Endpoints implementados (Sprint 1)
- `POST /api/cuentas/ingresar`, `POST /api/cuentas/registro`, `PUT /api/cuentas/yo`, `GET /api/cuentas`, `PUT /api/cuentas/{id}/rol`
- `POST /api/muebles`, `GET /api/muebles`, `GET /api/muebles/categorias`, `GET /api/muebles/{id}`, `PUT /api/muebles/{id}`, `DELETE /api/muebles/{id}`
- `POST /api/carrito/items`, `GET /api/carrito`, `DELETE /api/carrito/items/{idMueble}`
- `POST /api/pedidos`, `GET /api/pedidos/{id}/preorden`, `GET /api/pedidos`, `GET /api/pedidos/{id}`, `PUT /api/pedidos/{id}/aprobar`, `PUT /api/pedidos/{id}/rechazar`, `DELETE /api/pedidos/{id}`
- `PUT /api/resenas/{id}`, `DELETE /api/resenas/{id}`

## Endpoints por implementar (Sprint 2 — Contrato oficial)
| Método y ruta | Roles (`@PreAuthorize`) | Cuerpo / Respuesta / Errores |
|---|---|---|
| `PUT /api/muebles/{id}` | `ADMIN`, `GESTOR` | `{nombre, categoria, descripcion, dimensiones:{ancho,alto,profundidad}, material, urlFoto, precioUsd, unidades}` → `200` `MuebleRespuesta`. `404` si no existe. |
| `DELETE /api/muebles/{id}` | `ADMIN` | sin cuerpo → `204`. Limpia referencias en `carritos.json`. `404` si no existe; `403` otros roles. |
| `PUT /api/carrito/items/{idMueble}` | `CLIENTE` | `{cantidad}` (≥ 1) → `200` carrito recalculado. `409` "Stock insuficiente"; `404` ítem o mueble inexistente. |
| `PUT /api/pedidos/{id}` | `CLIENTE`, `GESTOR` | `CLIENTE`: `{nombre, apellido, telefono, direccion}` (solo propio `PENDIENTE`). `GESTOR`: `{ajusteUsd}` (cualquier `PENDIENTE`). → `200` pedido actualizado. `409` si no está `PENDIENTE`; `403` ajeno o `ADMIN`; `404` no existe; `400` total ≤ 0 o validación. |
| `POST /api/resenas` | `CLIENTE` | `{idMueble, calificacion, comentario}` → `201` `ResenaRespuesta`. `404` mueble no existe; `403` sin pedido `APROBADO` de ese mueble; `400` validación. |
| `GET /api/resenas?idMueble={id}` | todos | → `200` `{idMueble, promedioCalificacion, totalResenas, resenas:[...]}`. `404` mueble no existe. |
| `PUT /api/resenas/{id}` | `CLIENTE` | `{calificacion, comentario}` → `200` `ResenaRespuesta`. `403` si no es el autor; `404` no existe. |
| `DELETE /api/resenas/{id}` | `ADMIN`, `CLIENTE` | sin cuerpo → `204`. `CLIENTE` solo propias (`403` ajena); `ADMIN` cualquiera; `GESTOR` `403`. `404` no existe. |
| `PUT /api/cuentas/yo/contrasena` | todos | `{claveActual, claveNueva}` → `200` `{"mensaje": "Contraseña actualizada correctamente."}`. `400` clave actual incorrecta, igual a la anterior o inválida (NUNCA `401`). |
| `GET /api/cuentas/yo` | todos | sin cuerpo → `200` `{id, nombre, apellido, correo, telefono, direccion, rol}`. |

## Pendiente (Sprint 2)
- [x] Editar Mueble (`PUT /api/muebles/{id}`) — Jesús
- [x] Eliminar Mueble (`DELETE /api/muebles/{id}`) — Jesús
- [ ] Modificar Ítem Carrito (`PUT /api/carrito/items/{idMueble}`) — Guillermo
- [ ] Editar Pedido (`PUT /api/pedidos/{id}`) — Guillermo
- [ ] Estructura base Reseñas + Añadir Reseña (`POST /api/resenas`) — Juan
- [ ] Consultar Reseña (`GET /api/resenas?idMueble={id}`) — Juan
- [x] Modificar Reseña (`PUT /api/resenas/{id}`) — Luis
- [x] Eliminar Reseña (`DELETE /api/resenas/{id}`) — Luis
- [ ] Cambiar Contraseña (`PUT /api/cuentas/yo/contrasena`) — Diego
- [ ] Consultar Cuenta (`GET /api/cuentas/yo`) — Diego

*Actualiza esta lista y mueve cada endpoint a "Endpoints implementados" al cerrar cada historia.*
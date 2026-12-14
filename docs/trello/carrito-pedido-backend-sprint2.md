# Documentación Trello — Sprint 2: Modificar Ítem Carrito y Editar Pedido (Backend)

---

## Historia 1: Modificar Ítem Carrito

### Interfaz Humano-Máquina (alcance Backend / API REST)
- Endpoint consumido por los controles `− / +` de cada línea en la vista de carrito (`CLIENTE`).
- **Petición:** `PUT /api/carrito/items/{idMueble}` con cabecera `Authorization: Bearer <token>` y cuerpo JSON `{"cantidad": <entero >= 1>}` (`ModificarItemCarritoSolicitud`).
- **Respuestas:**
  - `200 OK`: retorna `CarritoRespuesta` con cantidades, subtotales y totales en USD y Bs. recalculados con precios actuales de `muebles.json` y tasa `tasa.bcv`.
  - `400 Bad Request`: `{"mensaje": "..."}` ante cantidad nula, decimal, cadena, `< 1`, `> 100000` o `idMueble` vacío.
  - `401 Unauthorized` / `403 Forbidden`: sin sesión o rol distinto de `CLIENTE`.
  - `404 Not Found`: `{"mensaje": "El mueble no existe."}` o `{"mensaje": "Este mueble no está en tu carrito."}`.
  - `409 Conflict`: `{"mensaje": "Stock insuficiente"}` si la cantidad solicitada supera `unidades`.

### Arquitectura
- **Endpoint:** `PUT /api/carrito/items/{idMueble}` (`@PreAuthorize("hasRole('CLIENTE')")`).
- **Capas:**
  1. `CarritoControlador.modificarItem(UsuarioAutenticado usuario, String idMueble, ModificarItemCarritoSolicitud solicitud)`
  2. `CarritoServicio.modificarItem(String idUsuario, String idMueble, ModificarItemCarritoSolicitud solicitud)`
  3. `MuebleRepositorio.buscarPorId(String id)`
  4. `CarritoRepositorio.modificarCantidadItem(String idUsuario, String idMueble, int nuevaCantidad)`
  5. `ConversionMonedaServicio.usdABolivares(BigDecimal montoUsd)`
  6. `ServicioArchivoJson.modificarLista("carritos.json", Carrito.class, ...)`

### Estructura de datos (nodo JSON exacto en `backend/datos/carritos.json`)
```json
{
  "idUsuario": "u-cliente-1",
  "items": [
    {
      "idMueble": "62497aee-bc66-40fa-abbe-6f65c136880b",
      "cantidad": 3,
      "fechaAgregado": "2026-12-12T18:30:00Z"
    }
  ],
  "fechaActualizacion": "2026-12-12T22:30:00Z"
}
```
*(El stock en `muebles.json` no se modifica al cambiar la cantidad en el carrito; solo se descuenta al aprobar el pedido).*

### Algoritmo
1. El filtro JWT autentica al usuario a partir del token y `@PreAuthorize("hasRole('CLIENTE')")` restringe el acceso al rol `CLIENTE`.
2. `DeserializadorCantidadEntera` y `@Valid` verifican que `cantidad` sea un entero escrito como número entre `1` y `100000` (si no → `400`).
3. `CarritoServicio.modificarItem` valida `idMueble` y `cantidad` (antes de consultar el stock).
4. Consulta el mueble en `MuebleRepositorio`; si no existe → `404`.
5. Compara `cantidad` contra `mueble.unidades()`; si es mayor → `409 "Stock insuficiente"`.
6. Bajo el candado de escritura de `carritos.json` (`CarritoRepositorio.modificarCantidadItem` → `ServicioArchivoJson.modificarLista`), localiza el carrito del usuario del token y el ítem con `idMueble`. Si no existen → `404`.
7. Actualiza la cantidad del ítem preservando `fechaAgregado` y actualizando `fechaActualizacion`, guarda atómicamente y responde `200 OK` con `CarritoRespuesta` recalculada.

---

## Historia 2: Editar Pedido

### Interfaz Humano-Máquina (alcance Backend / API REST)
- Endpoint consumido desde Mis Pedidos (`CLIENTE`: edición de datos de entrega) y Pedidos Recibidos / Detalle de Pedido (`GESTOR`: aplicación de `ajusteUsd`), únicamente en estado `PENDIENTE`.
- **Petición:** `PUT /api/pedidos/{id}` con cabecera `Authorization: Bearer <token>` y cuerpo `EditarPedidoSolicitud`:
  - `CLIENTE`: `{"nombre": "...", "apellido": "...", "telefono": "...", "direccion": "..."}`
  - `GESTOR`: `{"ajusteUsd": <BigDecimal, max 2 decimales>}`
- **Respuestas:**
  - `200 OK`: retorna `PedidoRespuesta` actualizado (incluye `ajusteUsd`, `totalUsd`, `totalBs` y `enlaceWhatsapp` regenerado).
  - `400 Bad Request`: `{"mensaje": "..."}` por validación de campos o porque `totalUsd <= 0`.
  - `401 Unauthorized` / `403 Forbidden`: sin sesión, `ADMIN`, `CLIENTE` intentando editar pedido ajeno o enviando `ajusteUsd`.
  - `404 Not Found`: `{"mensaje": "El pedido no existe."}`.
  - `409 Conflict`: `{"mensaje": "Solo se puede editar un pedido PENDIENTE. Este pedido ya está ..."}`.

### Arquitectura
- **Endpoint:** `PUT /api/pedidos/{id}` (`@PreAuthorize("hasAnyRole('CLIENTE', 'GESTOR')")`).
- **Capas:**
  1. `PedidoControlador.editar(UsuarioAutenticado usuario, String id, EditarPedidoSolicitud solicitud)`
  2. `PedidoServicio.editar(String idUsuario, Rol rol, String idPedido, EditarPedidoSolicitud solicitud)`
  3. `PedidoRepositorio.actualizar(String id, UnaryOperator<Pedido> cambio)`
  4. `ConversionMonedaServicio.usdABolivares(BigDecimal montoUsd, BigDecimal tasa)`
  5. `PreordenPdfServicio.generar(Pedido pedido)` (refleja `ajusteUsd` y totales al consultar `GET /api/pedidos/{id}/preorden`)
  6. `ServicioArchivoJson.modificarLista("pedidos.json", Pedido.class, ...)`

### Estructura de datos (nodo JSON exacto en `backend/datos/pedidos.json`)
```json
{
  "id": "225ef5da-9ee5-49ce-bc2f-45c7b28dc71c",
  "numero": "OE-0001",
  "idUsuario": "49b0bce5-cd6c-44e7-a77e-d97c0eee7468",
  "items": [
    {
      "idMueble": "62497aee-bc66-40fa-abbe-6f65c136880b",
      "codigo": "M-002",
      "nombre": "Butaca Nido",
      "cantidad": 3,
      "precioUnitarioUsd": 180.00,
      "precioUnitarioBs": 7200.00,
      "subtotalUsd": 540.00,
      "subtotalBs": 21600.00
    }
  ],
  "tasaBcv": 40.00,
  "ajusteUsd": -20.00,
  "totalUsd": 520.00,
  "totalBs": 20800.00,
  "entrega": {
    "nombre": "Guillermo",
    "apellido": "Vivas",
    "telefono": "04241216122",
    "direccion": "Av. La Casa, Caracas"
  },
  "estado": "PENDIENTE",
  "timestamp": "2026-11-12T00:25:31.175008400Z"
}
```
*(Si un pedido previo en `pedidos.json` no posee `ajusteUsd`, se interpreta como `0.00` de forma retrocompatible).*

### Algoritmo
1. El controlador valida el token JWT y exige rol `CLIENTE` o `GESTOR` (`ADMIN` recibe `403`).
2. `PedidoServicio.editar` verifica `id` y que la solicitud no sea nula (`400`).
3. Bajo el candado de escritura de `pedidos.json` (`PedidoRepositorio.actualizar` → `ServicioArchivoJson.modificarLista`), busca el pedido por `id`; si no existe → `404`.
4. Si el usuario es `CLIENTE`, verifica que `idUsuario` del token coincida con `pedido.idUsuario()` (si no → `403`).
5. Verifica que el pedido esté en estado `PENDIENTE`; si está `APROBADO` o `RECHAZADO` → `409`.
6. Según el rol (sin modificar `items`, `tasaBcv` ni `timestamp`):
   - `CLIENTE`: rechaza si `ajusteUsd != null` (`403`); limpia y valida `nombre`, `apellido`, `telefono` y `direccion` (`400`) y actualiza `entrega` conservando `ajusteUsd` y totales.
   - `GESTOR`: valida `ajusteUsd` (no nulo, máximo 2 decimales y 7 enteros → `400`), calcula `totalUsd = sumaSubtotalesUsd + ajusteUsd` (si `totalUsd <= 0` → `400`) y `totalBs = totalUsd × tasaBcv` congelada (2 decimales, `HALF_UP`).
7. Guarda el nodo actualizado atómicamente, regenera `enlaceWhatsapp` y retorna `200 OK` con `PedidoRespuesta` (y `PreordenPdfServicio` refleja el ajuste y totales actualizados al descargar la Pre-orden).

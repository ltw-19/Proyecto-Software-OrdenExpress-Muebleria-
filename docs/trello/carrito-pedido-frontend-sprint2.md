# Documentación Trello — Sprint 2: Modificar Ítem Carrito y Editar Pedido (Frontend)

---

## Historia 1: Modificar Ítem Carrito

### Interfaz Humano-Máquina
- **Componentes Vue que intervienen:**
  - `src/vistas/VistaCarrito.vue`: renderiza cada ítem con botones `−` y `+` sobre la cantidad actual, bloquea temporalmente la fila mientras se procesa (`modificandoId`), muestra el contador reactivo `totalItemsCarrito` y los subtotales/totales en USD y Bs. devueltos por el backend.
  - `src/componentes/AlertaMensaje.vue`: muestra mensajes de confirmación o de error (incluido el `409` `"Stock insuficiente"`) sin limpiar ni corromper la vista del carrito.

### Arquitectura
- **Flujo:** `VistaCarrito.vue` → `carritoServicio.modificarCantidad(idMueble, cantidad)` (`src/servicios/carritoServicio.js`) → instancia Axios (`src/servicios/api.js` con `VITE_API_URL` y cabecera `Authorization: Bearer <token>`) → `PUT /api/carrito/items/{idMueble}` (`CLIENTE`).

### Estructura de datos
- **JSON enviado (`PUT /api/carrito/items/{idMueble}`):**
```json
{
  "cantidad": 3
}
```

- **JSON recibido (`200 OK`):**
```json
{
  "items": [
    {
      "idMueble": "62497aee-bc66-40fa-abbe-6f65c136880b",
      "codigo": "M-002",
      "nombre": "Butaca Nido",
      "urlFoto": "[https://ejemplo.com/butaca.jpg](https://ejemplo.com/butaca.jpg)",
      "cantidad": 3,
      "disponible": true,
      "precioUsd": 180.00,
      "precioBs": 7200.00,
      "subtotalUsd": 540.00,
      "subtotalBs": 21600.00
    }
  ],
  "cantidadItems": 3,
  "totalUsd": 540.00,
  "totalBs": 21600.00
}
```

### Algoritmo
1. El usuario (`CLIENTE`) pulsa el botón `−` (`delta = -1`) o `+` (`delta = +1`) en un ítem de `VistaCarrito.vue`.
2. Se calcula `nuevaCantidad = (item.cantidad ?? 1) + delta`; si `nuevaCantidad < 1`, se detiene la acción.
3. Se asigna `modificandoId.value = item.idMueble` y se limpian `mensajeError` y `mensajeExito`.
4. `carritoServicio.modificarCantidad(idMueble, nuevaCantidad)` envía `PUT /api/carrito/items/{idMueble}` con `{ cantidad: parseInt(cantidad, 10) }` y actualiza `totalItemsCarrito.value` con `respuesta.data?.cantidadItems ?? 0`.
5. Si la respuesta es `200 OK`, se reemplaza `carrito.value` con el carrito recalculado y se muestra un mensaje de éxito.
6. Si ocurre un error (por ejemplo `409` `"Stock insuficiente"`, `400`, `404` o `401` gestionado por el interceptor), se extrae el mensaje con `extraerMensajeError` y se muestra en `AlertaMensaje` conservando los ítems visibles sin romper la vista.

---

## Historia 2: Editar Pedido

### Interfaz Humano-Máquina
- **Componentes Vue que intervienen:**
  - `src/vistas/VistaMisPedidos.vue`: para el rol `CLIENTE` en pedidos `PENDIENTE`, expone el botón **Editar entrega** y abre `VentanaFlotante.vue` con formulario (`nombre`, `apellido`, `telefono`, `direccion`), validaciones y muestra `ajusteUsd` si el pedido tiene ajuste aplicado.
  - `src/vistas/VistaPedidosRecibidos.vue`: para el rol `GESTOR` en pedidos `PENDIENTE`, expone el botón **Ajuste** y abre `VentanaFlotante.vue` con campo `ajusteUsd` (acepta coma o punto decimal, hasta 2 decimales), además de mostrar el ajuste aplicado y los totales recalculados en tabla, fila expandida y tarjeta móvil.
  - `src/componentes/AlertaMensaje.vue` y `src/componentes/VentanaFlotante.vue`.

### Arquitectura
- **Flujo `CLIENTE`:** `VistaMisPedidos.vue` → `pedidoServicio.editarEntrega(id, datosEntrega)` (`src/servicios/pedidoServicio.js`) → instancia Axios (`src/servicios/api.js`) → `PUT /api/pedidos/{id}` (`CLIENTE`, propio `PENDIENTE`).
- **Flujo `GESTOR`:** `VistaPedidosRecibidos.vue` → `pedidoServicio.editarAjuste(id, ajusteUsd)` (`src/servicios/pedidoServicio.js`) → instancia Axios (`src/servicios/api.js`) → `PUT /api/pedidos/{id}` (`GESTOR`, `PENDIENTE`).

### Estructura de datos
- **JSON enviado por `CLIENTE` (`PUT /api/pedidos/{id}`):**
```json
{
  "nombre": "Guillermo",
  "apellido": "Vivas",
  "telefono": "04241216122",
  "direccion": "Av. La Casa, Caracas"
}
```

- **JSON enviado por `GESTOR` (`PUT /api/pedidos/{id}`):**
```json
{
  "ajusteUsd": -20.00
}
```

- **JSON recibido (`200 OK`):**
```json
{
  "id": "225ef5da-9ee5-49ce-bc2f-45c7b28dc71c",
  "numero": "OE-0001",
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
  "enlaceWhatsapp": "[https://wa.me/](https://wa.me/)...",
  "timestamp": "2026-11-12T00:25:31.175008400Z"
}
```

### Algoritmo
- **Edición de entrega (`CLIENTE` en `VistaMisPedidos.vue`):**
  1. Verifica que `pedido.estado === 'PENDIENTE'` y precarga `nombre`, `apellido`, `telefono` y `direccion` en el modal (`VentanaFlotante`).
  2. Al guardar, valida campos obligatorios, longitud de dirección (`<= 200`) y formato de teléfono (`10` a `15` dígitos tras quitar espacios, guiones y paréntesis).
  3. Envía `PUT /api/pedidos/{id}` con los datos limpios; si responde `200`, actualiza el pedido en `pedidos.value` (incluyendo su nuevo `enlaceWhatsapp` y `entrega`) y muestra mensaje de éxito. Si falla, muestra `respuesta.data.mensaje`.
- **Aplicación de ajuste (`GESTOR` en `VistaPedidosRecibidos.vue`):**
  1. Verifica que `sesion.esGestor.value` y `pedido.estado === 'PENDIENTE'`, y abre el modal con el `ajusteUsd` actual.
  2. Normaliza coma a punto decimal y valida que sea un número con hasta 2 decimales (`^-?\d+(\.\d{1,2})?$`).
  3. Envía `PUT /api/pedidos/{id}` con `{ ajusteUsd }`; si responde `200`, actualiza el pedido en `pedidos.value` con `ajusteUsd`, `totalUsd`, `totalBs` y `enlaceWhatsapp` recalculados por el backend. Si el backend responde `400` (por ejemplo `totalUsd <= 0`) o `409`, muestra `respuesta.data.mensaje`.
# Documentación Trello — Sprint 2: Editar y Eliminar Mueble (Frontend)

---

## Historia 1: Editar Mueble (Frontend)

### Interfaz Humano-Máquina
- **Ubicación:** Vista de inventario (`VistaInventario.vue`), accesible únicamente para `ADMIN` y `GESTOR`.
- **Controles:**
  - En cada fila de la tabla de escritorio y en cada tarjeta móvil aparece el botón **Editar**.
  - Al pulsar **Editar**, se abre el modal reutilizable con el título `Editar Mueble (M-XXX)` y todos los campos precargados (`nombre`, `categoria` / `otraCategoria`, `material`, `ancho`, `profundidad`, `alto`, `precioUsd`, `unidades`, `urlFoto` con vista previa en vivo y `descripcion`).
  - El código (`M-XXX`) se muestra como referencia inmutable.
  - Valida el 100 % de los campos antes de enviar (incluyendo precio decimal hasta 2 decimales y stock entero entre `0` y `100.000`) y muestra errores HTTP dentro del modal mediante `AlertaMensaje`.

### Arquitectura
- **Vista:** `VistaInventario.vue` (`abrirModalEdicion`, `guardarMueble`, `validarFormulario`)
- **Servicio:** `muebleServicio.js` → `editarMueble(id, datos)`
- **Endpoint consumido:** `PUT /api/muebles/{id}` (autenticado con JWT vía `api.js`)

### Estructura de datos
- **JSON enviado (`PUT /api/muebles/{id}`):**
```json
{
  "nombre": "Sofá Alba",
  "categoria": "Sala",
  "descripcion": "Sofá de tres puestos tapizado en lino beige.",
  "dimensiones": {
    "ancho": 210,
    "alto": 82,
    "profundidad": 90
  },
  "material": "Lino beige y madera de nogal",
  "urlFoto": "https://ejemplo.com/sofa.jpg",
  "precioUsd": 495.50,
  "unidades": 10
}
```
- **JSON recibido (`MuebleRespuesta`, `200 OK`):** incluye `id`, `codigo`, campos actualizados, `precioBs` recalculado por el backend, `disponible` y `unidades`.

### Algoritmo
1. Al pulsar **Editar** en una fila/tarjeta, `abrirModalEdicion(mueble)` asigna `muebleEditandoId`, carga los valores actuales en `formulario` (manejando categorías nuevas vía opción `OTRA`), limpia errores y enfoca el campo `nombre`.
2. Al enviar, `validarFormulario()` comprueba textos obligatorios, dimensiones `> 0`, URL `http/https`, precio `> 0` (hasta 2 decimales) y stock entero `0..100000`.
3. `guardarMueble()` invoca `muebleServicio.editarMueble(id, payload)` enviando el `PUT` al backend.
4. Si responde `200`, cierra el modal, muestra la alerta de éxito con el código inmutable y recarga categorías e inventario (`cargarCategorias()` y `cargarMuebles()`). Si ocurre error HTTP (`400`/`403`/`404`), extrae `respuesta.data.mensaje` y lo muestra en `AlertaMensaje` dentro del modal.

---

## Historia 2: Eliminar Mueble (Frontend)

### Interfaz Humano-Máquina
- **Ubicación:** Vista de inventario (`VistaInventario.vue`).
- **Control de visibilidad por rol:** El botón **Eliminar** se renderiza **exclusivamente cuando `sesion.esAdmin.value` es verdadero**; el `GESTOR` no ve el botón.
- **Confirmación:** Al pulsar **Eliminar**, se abre el modal de confirmación `VentanaFlotante` indicando el nombre y código del mueble y aclarando que se limpiará de carritos activos sin alterar pedidos históricos, con botones **Cancelar** y **Sí, Eliminar**.

### Arquitectura
- **Vista:** `VistaInventario.vue` (`solicitarEliminacion`, `confirmarEliminacion`, `cerrarConfirmacion`) + componente `VentanaFlotante.vue` + `sesion.js`
- **Servicio:** `muebleServicio.js` → `eliminarMueble(id)`
- **Endpoint consumido:** `DELETE /api/muebles/{id}` (autenticado con JWT vía `api.js`)

### Estructura de datos
- **Petición:** `DELETE /api/muebles/{id}` sin cuerpo JSON.
- **Respuesta:** `204 No Content` sin cuerpo (o `{"mensaje": "..."}` en caso de error `403`/`404`/`500`).

### Algoritmo
1. Al pulsar **Eliminar**, `solicitarEliminacion(mueble)` verifica `sesion.esAdmin.value` y abre `VentanaFlotante` guardando `muebleObjetivo`.
2. Si el usuario cancela o presiona `Escape`, se cierra el modal sin hacer peticiones.
3. Al confirmar, `confirmarEliminacion()` bloquea los botones (`eliminandoId`), llama a `muebleServicio.eliminarMueble(mueble.id)` y espera el `204`.
4. Si tiene éxito, cierra el modal, muestra la confirmación en `AlertaMensaje` y actualiza categorías y listado del inventario. Si falla, muestra el mensaje de error devuelto por el backend.

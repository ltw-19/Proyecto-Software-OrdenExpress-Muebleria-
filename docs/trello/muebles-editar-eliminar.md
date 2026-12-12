# Documentación Trello — Sprint 2: Editar Mueble y Eliminar Mueble (Backend)

---

## Historia 1: Editar Mueble

### Interfaz Humano-Máquina (alcance Backend / API REST)
- Endpoint consumido por la vista administrativa/ventas de inventario en el frontend para `ADMIN` y `GESTOR`.
- **Petición:** `PUT /api/muebles/{id}` con cabecera `Authorization: Bearer <token>` y cuerpo JSON validado (`MuebleSolicitud`).
- **Respuestas:**
  - `200 OK`: retorna el objeto `MuebleRespuesta` actualizado con `precioBs` calculado por el backend y `unidades` visibles.
  - `400 Bad Request`: `{"mensaje": "..."}` ante campos inválidos (`@Valid`).
  - `401 Unauthorized` / `403 Forbidden`: sin sesión o rol distinto de `ADMIN`/`GESTOR`.
  - `404 Not Found`: `{"mensaje": "El mueble no existe."}`.

### Arquitectura
- **Endpoint:** `PUT /api/muebles/{id}` (`@PreAuthorize("hasAnyRole('ADMIN','GESTOR')")`).
- **Capas:**
  1. `MuebleControlador.editar(String id, MuebleSolicitud solicitud)`
  2. `MuebleServicio.editar(String id, MuebleSolicitud solicitud)`
  3. `MuebleRepositorio.modificar(Function<List<Mueble>, R> operacion)`
  4. `ConversionMonedaServicio.usdABolivares(BigDecimal montoUsd)`
  5. `ServicioArchivoJson.modificarLista("muebles.json", Mueble.class, ...)`

### Estructura de datos (nodo JSON exacto en `backend/datos/muebles.json`)
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "codigo": "M-001",
  "nombre": "Sofá Alba Premium",
  "categoria": "Sala",
  "descripcion": "Sofá de tres puestos en lino beige y madera de nogal.",
  "dimensiones": {
    "ancho": 215.5,
    "alto": 85,
    "profundidad": 92
  },
  "material": "Madera de nogal y lino",
  "urlFoto": "https://ejemplo.com/sofa.jpg",
  "precioUsd": 525.56,
  "unidades": 8
}
```
*(Los campos `id` y `codigo` son inmutables; `precioBs` nunca se guarda en el JSON, se calcula al responder).*

### Algoritmo
1. El controlador valida el JWT (`FiltroAutenticacionJwt`), el permiso (`ADMIN` o `GESTOR`) y las anotaciones `@Valid` de `MuebleSolicitud`.
2. `MuebleServicio.editar` verifica que `id` no sea nulo ni vacío (si no → `404`).
3. Bajo el candado de escritura de `muebles.json` (`MuebleRepositorio.modificar`), busca el mueble por `id`.
4. Si no lo encuentra, lanza `ExcepcionNegocio(404, "El mueble no existe.")` y no altera el archivo.
5. Construye el nuevo `Mueble` conservando `id` y `codigo` originales, recortando espacios en textos y redondeando `precioUsd` a 2 decimales (`HALF_UP`).
6. Reemplaza el nodo en la lista y guarda atómicamente mediante archivo temporal en `ServicioArchivoJson`.
7. No modifica `pedidos.json` (los precios congelados de pedidos ya registrados permanecen intactos).
8. Calcula `precioBs` y `disponible` mediante `aRespuesta(actualizado, true)` y responde `200 OK`.

---

## Historia 2: Eliminar Mueble

### Interfaz Humano-Máquina (alcance Backend / API REST)
- Endpoint consumido por la acción de eliminación con confirmación en el inventario del frontend (exclusivo para `ADMIN`).
- **Petición:** `DELETE /api/muebles/{id}` con cabecera `Authorization: Bearer <token>` y sin cuerpo.
- **Respuestas:**
  - `204 No Content`: eliminación exitosa sin cuerpo.
  - `401 Unauthorized` / `403 Forbidden`: si no está autenticado o si el rol es `GESTOR` o `CLIENTE`.
  - `404 Not Found`: `{"mensaje": "El mueble no existe."}`.
  - `500 Internal Server Error`: si falla el acceso al almacenamiento JSON.

### Arquitectura
- **Endpoint:** `DELETE /api/muebles/{id}` (`@PreAuthorize("hasRole('ADMIN')")`).
- **Capas:**
  1. `MuebleControlador.eliminar(String id)`
  2. `MuebleServicio.eliminar(String id)`
  3. `MuebleRepositorio.modificar(Function<List<Mueble>, R> operacion)`
  4. `CarritoRepositorio.eliminarMuebleDeCarritos(String idMueble)`
  5. `ServicioArchivoJson.modificarLista(...)` sobre `muebles.json` y `carritos.json`

### Estructura de datos (nodos JSON afectados)
- En `backend/datos/muebles.json`: se remueve el nodo `Mueble` cuyo `id` coincide con `{id}`.
- En `backend/datos/carritos.json`: de cada nodo `Carrito` que contenía el mueble, se filtran los elementos de `items` con `idMueble == {id}`:
```json
{
  "idUsuario": "u-cliente-1",
  "items": [
    {
      "idMueble": "otro-id-mueble",
      "cantidad": 2,
      "fechaAgregado": "2026-12-12T18:30:00Z"
    }
  ],
  "fechaActualizacion": "2026-12-12T19:00:00Z"
}
```
*(El archivo `backend/datos/pedidos.json` no se modifica para conservar el historial).*

### Algoritmo
1. El controlador valida el JWT y exige rol `ADMIN` mediante `@PreAuthorize("hasRole('ADMIN')")` (cualquier otro rol recibe `403`).
2. `MuebleServicio.eliminar` verifica que `id` no sea nulo ni vacío (si no → `404`).
3. Bajo el candado de `muebles.json`, localiza el mueble por `id`; si no existe → `404`. Si existe, lo extrae de la lista (guardando en memoria el objeto y su posición por si se requiere compensar) y guarda `muebles.json`.
4. Bajo el candado de `carritos.json` (`CarritoRepositorio.eliminarMuebleDeCarritos`), recorre los carritos y elimina cualquier `ItemCarrito` cuyo `idMueble` coincida con el mueble borrado, actualizando solo los carritos modificados.
5. **Compensación:** si el paso 4 falla con `ExcepcionAlmacenamiento`, restaura el mueble eliminado en `muebles.json` y relanza la excepción (`500`).
6. Responde `204 No Content`.

# Documentación Trello — Sprint 2: Modificar Reseña

---

## Historia: Modificar Reseña (Backend + Frontend)

### Interfaz Humano-Máquina
- **Ubicación en Frontend:** Vista de detalle de mueble (`VistaDetalleMueble.vue`), dentro del listado de reseñas de clientes.
- **Quién la ve:** Únicamente el usuario autenticado con rol `CLIENTE` que sea autor de la reseña (`sesion.usuario.value?.id === resena.idUsuario`).
- **Interacción:**
  - En la cabecera de sus reseñas propias aparece el botón **Editar**.
  - Al pulsar **Editar**, la tarjeta de esa reseña abre un formulario en línea precargado con su calificación actual (selector interactivo de `1` a `5` estrellas) y su comentario (`textarea` con contador `0 / 500` caracteres).
  - Permite **Cancelar** (descartando cambios sin llamar al backend) o **Guardar cambios** (validando antes de enviar, mostrando errores en `AlertaMensaje` y recargando la lista y promedio al finalizar).
  - Cuando una reseña fue editada (`fechaModificacion != null`), muestra la etiqueta *(editada)* junto a la fecha.

### Arquitectura
- **Endpoint REST:** `PUT /api/resenas/{id}` (`@PreAuthorize("hasRole('CLIENTE')")`).
- **Capas en Backend:**
  1. `ResenaControlador.modificar(UsuarioAutenticado usuario, String id, ModificarResenaSolicitud solicitud)`
  2. `ResenaServicio.modificar(String idUsuario, String idResena, ModificarResenaSolicitud solicitud)`
  3. `ResenaRepositorio.actualizar(String id, UnaryOperator<Resena> cambio)`
  4. `ServicioArchivoJson.modificarLista("resenas.json", Resena.class, ...)`
- **Capas en Frontend:**
  1. `VistaDetalleMueble.vue` (estado reactivo de edición en línea y validación)
  2. `resenaServicio.js` (`modificar(id, datos)` → `api.put('/api/resenas/' + id, ...)`)
  3. `api.js` (interceptor JWT `Authorization: Bearer <token>`)

### Estructura de datos
- **JSON enviado (Request `PUT /api/resenas/{id}`):**
```json
{
  "calificacion": 5,
  "comentario": "Excelente calidad luego de usarlo varias semanas."
}
```
- **Nodo JSON actualizado en `backend/datos/resenas.json` y devuelto en `ResenaRespuesta` (`200 OK`):**
```json
{
  "id": "e1b8f5a2-4a91-4d2c-9a0b-3b4e7f120001",
  "idMueble": "550e8400-e29b-41d4-a716-446655440000",
  "idUsuario": "c1f2e3a4-5b6c-7d8e-9f0a-1b2c3d4e5f60",
  "nombreAutor": "Luis Terrones",
  "calificacion": 5,
  "comentario": "Excelente calidad luego de usarlo varias semanas.",
  "fechaCreacion": "2026-12-13T14:30:00Z",
  "fechaModificacion": "2026-12-13T20:45:00Z"
}
```
*(Los campos `id`, `idMueble`, `idUsuario`, `nombreAutor` y `fechaCreacion` permanecen inmutables; solo cambian `calificacion`, `comentario` y `fechaModificacion`).*

### Algoritmo
1. **Validación de entrada y seguridad:**
   - El filtro `FiltroAutenticacionJwt` valida el token JWT; si falta o expiró responde `401`.
   - `@PreAuthorize("hasRole('CLIENTE')")` restringe el endpoint al rol `CLIENTE` (`ADMIN` y `GESTOR` reciben `403`).
   - `ModificarResenaSolicitud` valida con `DeserializadorCalificacionEntera` (entero JSON estricto sin decimales ni comillas), `@Min(1)`/`@Max(5)` y `@NotBlank`/`@Size(max = 500)`.
2. **Validación en servicio y persistencia atómica:**
   - `ResenaServicio.modificar` verifica sesión (`401`), `idResena` no vacío (`400`), rango de calificación `1..5` (`400`) y comentario recortado no vacío `<= 500` (`400`).
   - Invoca `ResenaRepositorio.actualizar` bajo el candado de escritura de `resenas.json`.
   - Si no existe ninguna reseña con ese `id`, devuelve vacío y el servicio lanza `404` (`"La reseña indicada no existe."`).
   - Si existe, comprueba `idUsuario.equals(actual.idUsuario())`. Si no coincide (reseña de otro cliente), lanza `403` (`"No tienes permisos para modificar esta reseña."`) y aborta antes de escribir en disco.
   - Construye el nuevo `Resena` conservando `id`, `idMueble`, `idUsuario`, `nombreAutor` y `fechaCreacion`, actualizando `calificacion`, `comentario` y fijando `fechaModificacion = Instant.now()`.
3. **Actualización en Frontend:**
   - Al recibir `200 OK`, `VistaDetalleMueble.vue` cierra el formulario de edición, muestra un mensaje de éxito y vuelve a consultar `GET /api/resenas?idMueble={id}` para reflejar la reseña actualizada y el nuevo promedio de calificaciones.

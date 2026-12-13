# Documentación Trello — Sprint 2: Eliminar Reseña

---

## Historia: Eliminar Reseña (Backend + Frontend)

### Interfaz Humano-Máquina
- **Ubicación en Frontend:** Vista de detalle de mueble (`VistaDetalleMueble.vue`), dentro de cada tarjeta de reseña en el listado.
- **Quién la ve:**
  - El usuario con rol `CLIENTE` **solo** en sus reseñas propias (`sesion.usuario.value?.id === resena.idUsuario`).
  - El usuario con rol `ADMIN` en **cualquier** reseña (moderación).
  - El usuario con rol `GESTOR` no visualiza el botón **Eliminar**.
- **Interacción:**
  - Al pulsar el botón **Eliminar** de una reseña, se abre el modal de confirmación `VentanaFlotante` con los botones **Cancelar** y **Sí, Eliminar** para evitar borrados accidentales.
  - Al confirmar, se deshabilitan los controles mientras se procesa, se muestra una confirmación de éxito en `AlertaMensaje` (o el mensaje de error si falla) y se recarga el listado junto con el promedio actualizado.

### Arquitectura
- **Endpoint REST:** `DELETE /api/resenas/{id}` (`@PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE')")`).
- **Capas en Backend:**
  1. `ResenaControlador.eliminar(UsuarioAutenticado usuario, String id)`
  2. `ResenaServicio.eliminar(String idUsuario, Rol rol, String idResena)`
  3. `ResenaRepositorio.eliminar(String id, Consumer<Resena> validar)`
  4. `ServicioArchivoJson.modificarLista("resenas.json", Resena.class, ...)`
- **Capas en Frontend:**
  1. `VistaDetalleMueble.vue` (modal de confirmación con `VentanaFlotante`, estado `eliminandoResenaId` y recarga del promedio)
  2. `resenaServicio.js` (`eliminar(id)` → `api.delete('/api/resenas/' + id)`)
  3. `api.js` (interceptor JWT `Authorization: Bearer <token>`)

### Estructura de datos
- **Petición:** `DELETE /api/resenas/{id}` sin cuerpo JSON.
- **Respuesta exitosa:** `204 No Content` sin cuerpo.
- **Persistencia (`backend/datos/resenas.json`):** se remueve físicamente el nodo `Resena` correspondiente al `{id}` eliminado:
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

### Algoritmo
1. **Validación de entrada y seguridad:**
   - `FiltroAutenticacionJwt` verifica el JWT y carga el rol actualizado desde `usuarios.json` (`401` si falta o es inválido).
   - `@PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE')")` bloquea al `GESTOR` con `403`.
2. **Validación de autoría/moderación y borrado atómico:**
   - `ResenaServicio.eliminar` valida sesión (`401`) e `idResena` no vacío (`400`).
   - Bajo el candado de escritura de `resenas.json` (`ResenaRepositorio.eliminar`), localiza la reseña por `id`; si no existe retorna vacío y el servicio lanza `404` (`"La reseña indicada no existe."`).
   - Si existe, ejecuta el validador antes de borrar: si el rol es `GESTOR` o si es `CLIENTE` y `!idUsuario.equals(resena.idUsuario())`, lanza `ExcepcionNegocio(403, ...)` abortando el guardado para que el archivo quede intacto.
   - Si es `ADMIN` o el `CLIENTE` autor, remueve la reseña de la lista, guarda atómicamente el archivo JSON y responde `204 No Content`.
3. **Actualización en Frontend:**
   - Al recibir `204`, `VistaDetalleMueble.vue` cancela el modo edición si esa reseña estaba abierta, muestra la confirmación en `AlertaMensaje` y vuelve a consultar `GET /api/resenas?idMueble={id}` para recalcular `totalResenas` y `promedioCalificacion`.

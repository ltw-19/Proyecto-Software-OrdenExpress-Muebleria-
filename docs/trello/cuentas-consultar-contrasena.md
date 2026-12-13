# Documentación Trello — Sprint 2: Consultar Cuenta y Cambiar Contraseña (Cuentas)

---

## Historia 1: Consultar Cuenta (HU 10)

### Interfaz Humano-Máquina
- **Componentes Vue que intervienen:**
  - `BarraNavegacion.vue`: habilita el enlace **Mis Datos** (`/perfil`) para todos los roles autenticados (`ADMIN`, `GESTOR`, `CLIENTE`).
  - `VistaDatosPersonales.vue`: muestra la ficha de datos personales (`nombre`, `apellido`, `correo`, `telefono`, `direccion`, insignia de `rol`).
    - Para `ADMIN` y `CLIENTE`: los campos son editables y muestran el botón **Guardar Cambios** (`PUT /api/cuentas/yo`).
    - Para `GESTOR`: los campos se muestran en **solo lectura** (`fieldset` deshabilitado y `readonly`) sin botón de guardar datos personales, respetando que el `GESTOR` no tiene la historia *Modificar Cuenta*.
- **Petición API:** `GET /api/cuentas/yo` con cabecera `Authorization: Bearer <token>` y sin cuerpo.
- **Respuestas:**
  - `200 OK`: retorna `CuentaRespuesta` (`id`, `nombre`, `apellido`, `correo`, `telefono`, `direccion`, `rol`), nunca `claveHash`.
  - `401 Unauthorized`: `{"mensaje": "Tu sesión no es válida o expiró. Ingresa de nuevo."}` si falta el token o expiró.
  - `404 Not Found`: `{"mensaje": "La cuenta no existe."}` si la cuenta ya no existe en `usuarios.json`.

### Arquitectura
- **Endpoint:** `GET /api/cuentas/yo` (`@PreAuthorize("hasAnyRole('ADMIN','GESTOR','CLIENTE')")`).
- **Capas Backend:**
  1. `CuentaControlador.perfil(UsuarioAutenticado usuario)`
  2. `CuentaServicio.consultarCuenta(String idUsuario)`
  3. `UsuarioRepositorio.buscarPorId(String id)`
  4. `ServicioArchivoJson.leerLista("usuarios.json", Usuario.class)`
- **Capas Frontend:**
  1. `VistaDatosPersonales.vue` (`cargarPerfil()`)
  2. `cuentaServicio.js` (`obtenerPerfil()`)
  3. `api.js` (instancia Axios con interceptor `Authorization: Bearer <token>`)
  4. `sesion.js` (`actualizarDatos(cuenta)`)

### Estructura de datos
- **JSON recibido (`CuentaRespuesta`):**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "nombre": "Ana",
  "apellido": "Pérez",
  "correo": "ana@ordenexpress.com",
  "telefono": "04121234567",
  "direccion": "Av. Principal, Caracas",
  "rol": "CLIENTE"
}
```
- **Nodo JSON en `backend/datos/usuarios.json` (`Usuario`):**
```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "nombre": "Ana",
  "apellido": "Pérez",
  "correo": "ana@ordenexpress.com",
  "claveHash": "$2a$10$...",
  "telefono": "04121234567",
  "direccion": "Av. Principal, Caracas",
  "rol": "CLIENTE",
  "fechaCreacion": "2026-12-12T18:00:00Z"
}
```

### Algoritmo
1. Al montar `VistaDatosPersonales.vue`, se precargan temporalmente los datos de `sesion.usuario` y se llama a `cuentaServicio.obtenerPerfil()` (`GET /api/cuentas/yo`).
2. `FiltroAutenticacionJwt` valida el JWT y extrae el `UsuarioAutenticado` con el rol vigente leído desde `usuarios.json`.
3. `CuentaControlador.perfil` delega `usuario.id()` (nunca un parámetro del cliente) a `CuentaServicio.consultarCuenta`.
4. `CuentaServicio.consultarCuenta` busca el registro actualizado en `UsuarioRepositorio.buscarPorId`, lo proyecta a `CuentaRespuesta` (omitiendo `claveHash`) y lo retorna; si no existe, lanza `ExcepcionNegocio(404)`.
5. El frontend rellena el formulario, actualiza `sesion.actualizarDatos(cuenta)` y aplica modo solo lectura si `sesion.esGestor` es verdadero.

---

## Historia 2: Cambiar Contraseña (HU 9)

### Interfaz Humano-Máquina
- **Componentes Vue que intervienen:**
  - `VistaDatosPersonales.vue`: sección **Cambiar Contraseña** habilitada para **todos los roles** (`ADMIN`, `GESTOR`, `CLIENTE`) con campos `claveActual`, `claveNueva`, `confirmacion`, casilla **Mostrar contraseñas**, contador `0/64 caracteres` y alertas claras (`AlertaMensaje.vue`) para éxito o error.
- **Petición API:** `PUT /api/cuentas/yo/contrasena` con cabecera `Authorization: Bearer <token>`.
- **Respuestas:**
  - `200 OK`: `{"mensaje": "Contraseña actualizada correctamente."}`.
  - `400 Bad Request`: `{"mensaje": "..."}` ante contraseña actual incorrecta (nunca `401`, para no cerrar la sesión), contraseña nueva igual a la actual, longitud fuera de 8–64 caracteres o más de 72 bytes UTF-8.
  - `401 Unauthorized`: sin sesión o token inválido.
  - `404 Not Found`: `{"mensaje": "La cuenta no existe."}`.
  - `409 Conflict`: si la contraseña se modificó en otra sesión concurrentemente.

### Arquitectura
- **Endpoint:** `PUT /api/cuentas/yo/contrasena` (`@PreAuthorize("hasAnyRole('ADMIN','GESTOR','CLIENTE')")`).
- **Capas Backend:**
  1. `CuentaControlador.cambiarContrasena(UsuarioAutenticado usuario, CambioContrasenaSolicitud solicitud)`
  2. `CuentaServicio.cambiarContrasena(String idUsuario, CambioContrasenaSolicitud solicitud)`
  3. `UsuarioRepositorio.actualizarClave(String id, String hashAnterior, String hashNuevo)`
  4. `ServicioArchivoJson.modificarLista("usuarios.json", Usuario.class, ...)`
- **Capas Frontend:**
  1. `VistaDatosPersonales.vue` (`validarClaves()` y `cambiarContrasena()`)
  2. `cuentaServicio.js` (`cambiarContrasena(datos)`)
  3. `api.js` (interceptor `Bearer JWT`)

### Estructura de datos
- **JSON enviado (`CambioContrasenaSolicitud`):**
```json
{
  "claveActual": "ClaveActual123",
  "claveNueva": "ClaveNueva456"
}
```
- **JSON recibido:**
```json
{
  "mensaje": "Contraseña actualizada correctamente."
}
```

### Algoritmo
1. El frontend valida que `claveActual` no esté vacía, `claveNueva` tenga entre 8 y 64 caracteres, no supere 72 bytes UTF-8 (`TextEncoder`), sea distinta de `claveActual` y coincida con `confirmacion`.
2. Envía `PUT /api/cuentas/yo/contrasena` mediante `api.js` con el JWT en `Authorization`.
3. El backend valida `@Valid` en `CambioContrasenaSolicitud` y `CuentaServicio.cambiarContrasena` verifica que `claveNueva` no exceda 72 bytes UTF-8 (límite de BCrypt).
4. Busca la cuenta por `usuario.id()` del token (404 si no existe) y verifica `claveActual` con `PasswordEncoder.matches` (si falla → `ExcepcionNegocio(400, "La contraseña actual es incorrecta.")`, nunca `401`).
5. Rechaza con `400` si `claveNueva` es igual a `claveActual`.
6. Genera el nuevo hash BCrypt con `codificador.encode(claveNueva)` y ejecuta `UsuarioRepositorio.actualizarClave`, que bajo el candado de `ServicioArchivoJson.modificarLista` comprueba que `claveHash` siga coincidiendo con `hashAnterior` y reemplaza únicamente `claveHash`.
7. Responde `200 OK` con `{"mensaje": "Contraseña actualizada correctamente."}` y el frontend limpia el formulario mostrando la alerta de éxito.

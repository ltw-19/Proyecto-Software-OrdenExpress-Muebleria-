# OrdenExpress Mueblería — Reglas compartidas (backend + frontend)

Proyecto universitario de Ingeniería de Software para la mueblería "Galería de Casa". Es **un solo proyecto** con dos carpetas: `backend/` (Spring Boot) y `frontend/` (Vue.js 3). Este archivo tiene lo que aplica a ambas; cada carpeta tiene su propio `CLAUDE.md` con lo específico.

**La profesora penaliza cualquier desviación del alcance, de las restricciones o del Diagrama de Clases**: ante la duda, pregunta antes de programar.

## Cómo debes trabajar
- Responde en **español**. Al terminar, explica de forma sencilla, breve y paso a paso qué hiciste.
- Si lo que te piden contradice el backlog, una restricción o una decisión de estos archivos, **avísalo ANTES de programar** y propón una alternativa que cumpla. Señala los problemas sin halagos.
- No agregues funcionalidades fuera del backlog.
- Antes de modificar un archivo, léelo. Respeta la estructura, el estilo y la trazabilidad 1:1 con el Diagrama de Clases. No inventes clases, atributos ni endpoints: revisa el código y los contratos de estos archivos.
- Trabaja solo en la carpeta y en las historias de usuario que te indiquen. No modifiques el otro proyecto: si hace falta un cambio allá, dilo y deja que el usuario lo decida.

## Reglas de trabajo en equipo (5 desarrolladores en paralelo)
- Rama de integración activa: **`Pruebas`** (cada desarrollador trabaja en su propia rama `feat/...` y hace PR a `Pruebas`).
- **No reformatees ni modifiques archivos fuera de las 2 HU asignadas** (no reordenes imports ni renombres variables de otros módulos).
- En archivos compartidos (`ConfiguracionSeguridad.java`, `ManejadorGlobalExcepciones.java`, `src/router/index.js`, `application.properties`), **solo agrega** tus reglas o rutas nuevas al final del bloque correspondiente sin alterar lo ya existente.

## Restricciones inquebrantables
1. **Persistencia solo en archivos JSON** (los maneja el backend en `backend/datos/`). Prohibido cualquier base de datos.
2. **Sin pasarelas de pago.** El flujo termina con la Pre-orden en PDF y la redirección a WhatsApp con mensaje pre-estructurado.
3. **Todo en español:** interfaz, mensajes, nombres de clases, variables, endpoints y comentarios.
4. **Cero historias extra:** nada de listas de deseos, cupones, chatbots, gráficas ni recuperación de clave por correo.
5. **Tasa BCV fija:** se mantiene configurada en `tasa.bcv` de `application.properties`. No consumir APIs externas de tasa.
6. **Trazabilidad estricta 1:1 con el Diagrama de Clases (`docs/Diagramas del DAS - Diagrama de Clases (2).pdf`):** La profesora auditará que el código coincida exactamente con este diagrama. Antes de crear o modificar cualquier clase, debes revisar ese PDF y respetar de forma exacta:
  - Nombres de paquetes, clases, interfaces, enums y DTOs (`record`).
  - Nombres, tipos y visibilidad (`public`/`private`) de atributos y métodos (incluyendo parámetros y tipos de retorno).
  - Relaciones, dependencias e inyecciones entre clases.
  - **Prohibido** inventar, renombrar o eliminar clases/métodos que contradigan el PDF. Si detectas una inconsistencia técnica inevitable entre el PDF y un requisito de Spring Boot/Vue, **detente y avisa al usuario antes de programar** para decidir si se ajusta el código o se actualiza el diagrama.

## Roles y backlog
Roles: `ADMIN`, `GESTOR` (Gestor de Ventas), `CLIENTE`.

**Sprint 1 (COMPLETADO — no romper):**
- Mueble: *Registrar* (`ADMIN`, `GESTOR`), *Consultar* (`TODOS`).
- Carrito: *Añadir ítem*, *Consultar* y *Eliminar ítem* (`CLIENTE`).
- Pedido: *Registrar* (`CLIENTE`), *Consultar* (`TODOS`), *Eliminar* (`CLIENTE`, `GESTOR`).
- Cuenta: *Crear* (`CLIENTE`), *Modificar* (`ADMIN`, `CLIENTE`; el `ADMIN` además cambia roles). Iniciar sesión es requisito técnico.

**Sprint 2 (ALCANCE ACTUAL — 10 HU, 2 por integrante):**
- **Muebles (Jesús):** *Editar Mueble* (`ADMIN`, `GESTOR`), *Eliminar Mueble* (`ADMIN`). *(Backend listo)*
- **Carrito y Pedidos (Guillermo — Backend listo [x]):** *Modificar Ítem Carrito* (`CLIENTE`), *Editar Pedido* (`CLIENTE`, `GESTOR`).
- **Reseñas — Alta/Lectura (Juan):** *Añadir Reseña* (`CLIENTE`), *Consultar Reseña* (`TODOS`).
- **Reseñas — Edición/Moderación (Luis):** *Modificar Reseña* (`CLIENTE`), *Eliminar Reseña* (`ADMIN`, `CLIENTE`).
- **Cuentas (Diego):** *Cambiar Contraseña* (`TODOS`), *Consultar Cuenta* (`TODOS`).

## Reglas de negocio (valen para los dos lados)
**Bimonetario:** solo se guarda `precioUsd`. Los bolívares (`precioBs`) y los totales los calcula **el backend** (tasa fija `tasa.bcv`, `BigDecimal`, 2 decimales, `HALF_UP`); **el frontend nunca los calcula**, solo los muestra. El pedido **congela** el precio unitario y la tasa del momento de registrarse.

**Integridad:** el backend nunca confía en montos que mande el navegador; calcula todo con los precios de `muebles.json`.

**Cuenta:** `nombre` y `apellido` separados y obligatorios; `correo` único y editable; `telefono` obligatorio (`^\+?[0-9]{10,15}\$`, sin espacios ni guiones); `direccion` opcional (≤ 200); contraseña de 8 a 64 caracteres (≤ 72 bytes UTF-8 por límite de BCrypt). Toda cuenta nueva es `CLIENTE`.
- *Consultar Cuenta* y *Cambiar Contraseña* aplican a **todos los roles** (`ADMIN`, `GESTOR`, `CLIENTE`).
- El `GESTOR` **no tiene** *Modificar Cuenta* (ve sus datos en solo lectura y sí puede cambiar su contraseña).
- El `ADMIN` lista cuentas y cambia el rol de otras, **nunca el suyo**.

**Mueble:** `codigo` (`M-001`...) e `id` (UUID) los genera el servidor y son inmutables al editar. Dimensiones en **cm**. `urlFoto` es una URL http/https a una imagen directa (no hay subida de archivos). `descripcion` obligatoria (≤ 500). `unidades` de 0 a 100000.
- *Editar Mueble* (`ADMIN`, `GESTOR`): permite actualizar todos los campos editables (incluyendo `precioUsd` y `unidades`). No altera precios congelados de pedidos ya registrados.
- *Eliminar Mueble* (`ADMIN`): elimina el mueble de `muebles.json` y limpia cualquier ítem huérfano con ese `idMueble` en `carritos.json`. No altera pedidos históricos en `pedidos.json`.

**Stock:** `unidades` se fija al registrar y puede ajustarse al editar. Añadir al carrito, modificar cantidad en carrito y registrar pedido rechazan cantidad mayor al stock (**409 "Stock insuficiente"**). Se **descuenta cuando el GESTOR aprueba** (todo el pedido o nada). Rechazar o eliminar pedido **no devuelve** stock. Solo `ADMIN` y `GESTOR` ven la cifra `unidades`; el `CLIENTE` ve solo `disponible` / "Agotado".

**Carrito:** la cantidad se elige al añadir y ahora **se puede modificar con controles − / +** (*Modificar Ítem Carrito*, Sprint 2) validando entero ≥ 1 y stock disponible (si excede → **409 "Stock insuficiente"**). Si el mueble ya está en el carrito al usar *Añadir* → **409** ("Este mueble ya está en tu carrito. Modifica la cantidad desde tu carrito.").

**Pedido:** estados `PENDIENTE`, `APROBADO`, `RECHAZADO`; número legible `OE-0001`...; datos de entrega = nombre, apellido, teléfono y dirección (obligatoria, ≤ 200); un solo número de WhatsApp (`app.whatsapp.numero`). Los ítems salen del carrito guardado y el carrito se vacía al registrar. Primero se registra (`POST /api/pedidos`) y luego se descarga la Pre-orden (`GET /api/pedidos/{id}/preorden`) las veces que se quiera.
- **Aprobar/Rechazar:** solo el `GESTOR`, solo desde `PENDIENTE`. El `ADMIN` solo consulta.
- **Eliminar Pedido:** el `CLIENTE` solo sus pedidos en `PENDIENTE` (si no, 403); el `GESTOR` cualquiera; el `ADMIN` no.
- **Editar Pedido (Sprint 2):** permitido **únicamente en estado `PENDIENTE`** (si está `APROBADO` o `RECHAZADO` → **409**). **No se editan ítems.**
    - `CLIENTE` (solo sus pedidos): corrige datos de entrega (`nombre`, `apellido`, `telefono`, `direccion`).
    - `GESTOR` (cualquier pedido `PENDIENTE`): aplica `ajusteUsd` (positivo para recargo/envío o negativo para descuento; el `totalUsd` final debe ser estrictamente `> 0`, si no → **400**). Recalcula `totalUsd` y `totalBs` usando la `tasaBcv` congelada del pedido.
    - Al editar, se actualiza `enlaceWhatsapp` y la Pre-orden en PDF refleja los valores vigentes.

**Reseñas (Sprint 2):** persisten en `backend/datos/resenas.json`.
- *Añadir Reseña* (`CLIENTE`): `calificacion` entera de `1` a `5` y `comentario` obligatorio (≤ 500). **Un cliente puede dejar más de una reseña por mueble**, siempre que **haya comprado ese mueble** (tenga al menos un pedido en estado `APROBADO` en `pedidos.json` que incluya ese `idMueble`; si no → **403**).
- *Consultar Reseña* (`TODOS`): muestra el listado de reseñas de un mueble (más recientes primero) junto al `promedioCalificacion` y `totalResenas`.
- *Modificar Reseña* (`CLIENTE`): solo el autor de la reseña puede editar su `calificacion` y `comentario` (si es de otro cliente → **403**).
- *Eliminar Reseña* (`ADMIN`, `CLIENTE`): el `CLIENTE` solo puede eliminar sus propias reseñas (si es ajena → **403**); el `ADMIN` puede eliminar cualquier reseña por moderación. El `GESTOR` no puede eliminar (**403**).

## Errores de la API
Siempre `{"mensaje": "..."}`: 400 validación o contraseña actual incorrecta, 401 sin sesión o token inválido, 403 sin permiso, 404 no existe, 409 conflicto, 500 falla de almacenamiento.

## Documentación por historia (tarjeta de Trello)
Al cerrar cada historia se entrega: **Interfaz Humano-Máquina**, **Arquitectura**, **Estructura de datos** y **Algoritmo**. Backend y frontend documentan cada uno su parte.

## Pendiente (global — Sprint 2)
Implementar y probar las historias restantes del Sprint 2 en backend y frontend, manteniendo trazabilidad 1:1 con el Diagrama de Clases. Ya completado en backend: Muebles (Jesús) y Carrito y Pedidos (Guillermo). *Actualiza esta sección al cerrar cada historia.*
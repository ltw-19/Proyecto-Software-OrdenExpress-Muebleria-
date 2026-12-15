<script setup>
import { ref, computed, onMounted } from 'vue'
import { sesion } from '../estado/sesion.js'
import { cuentaServicio, extraerMensajeError } from '../servicios/cuentaServicio.js'
import AlertaMensaje from '../componentes/AlertaMensaje.vue'

// ---------------------------------------------------------------
// Consultar Cuenta (todos) y Modificar Cuenta (ADMIN y CLIENTE)
// ---------------------------------------------------------------
const formulario = ref({
  nombre: '',
  apellido: '',
  correo: '',
  telefono: '',
  direccion: ''
})

const guardando = ref(false)
const cargandoPerfil = ref(false)
const mensajeError = ref('')
const mensajeExito = ref('')

// El GESTOR no tiene "Modificar Cuenta": ve sus datos en solo lectura.
const esSoloLectura = computed(() => sesion.esGestor.value)

const erroresValidacion = ref({
  nombre: '',
  apellido: '',
  correo: '',
  telefono: '',
  direccion: ''
})

function llenarFormulario(datos) {
  formulario.value = {
    nombre: datos?.nombre || '',
    apellido: datos?.apellido || '',
    correo: datos?.correo || '',
    telefono: datos?.telefono || '',
    direccion: datos?.direccion || ''
  }
}

/**
 * Consultar Cuenta: pide los datos frescos al backend (GET /api/cuentas/yo).
 * Mientras responde se muestran los de la sesión para no dejar la pantalla vacía.
 */
async function cargarPerfil() {
  llenarFormulario(sesion.usuario.value)
  cargandoPerfil.value = true
  mensajeError.value = ''
  try {
    const cuenta = await cuentaServicio.obtenerPerfil()
    llenarFormulario(cuenta)
    // Mantiene la sesión al día (por ejemplo, si el ADMIN le cambió el rol).
    sesion.actualizarDatos(cuenta)
  } catch (error) {
    mensajeError.value = extraerMensajeError(error, 'No se pudieron cargar los datos de tu cuenta.')
  } finally {
    cargandoPerfil.value = false
  }
}

onMounted(cargarPerfil)

function limpiarTelefono(tel) {
  return tel.replace(/[\s\-\(\)]/g, '')
}

function validarCampos() {
  let valido = true
  erroresValidacion.value = {
    nombre: '',
    apellido: '',
    correo: '',
    telefono: '',
    direccion: ''
  }
  mensajeError.value = ''
  mensajeExito.value = ''

  if (!formulario.value.nombre.trim()) {
    erroresValidacion.value.nombre = 'El nombre es obligatorio.'
    valido = false
  }

  if (!formulario.value.apellido.trim()) {
    erroresValidacion.value.apellido = 'El apellido es obligatorio.'
    valido = false
  }

  const correoLimpio = formulario.value.correo.trim()
  if (!correoLimpio) {
    erroresValidacion.value.correo = 'El correo electrónico es obligatorio.'
    valido = false
  } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(correoLimpio)) {
    erroresValidacion.value.correo = 'Ingresa un formato de correo válido.'
    valido = false
  }

  const telLimpio = limpiarTelefono(formulario.value.telefono)
  if (!telLimpio) {
    erroresValidacion.value.telefono = 'El teléfono es obligatorio.'
    valido = false
  } else if (!/^\+?[0-9]{10,15}$/.test(telLimpio)) {
    erroresValidacion.value.telefono = 'El teléfono debe tener entre 10 y 15 dígitos.'
    valido = false
  }

  if (formulario.value.direccion && formulario.value.direccion.length > 200) {
    erroresValidacion.value.direccion = 'La dirección no puede exceder los 200 caracteres.'
    valido = false
  }

  return valido
}

async function guardarCambios() {
  if (esSoloLectura.value) return
  if (!validarCampos()) return

  guardando.value = true
  mensajeError.value = ''
  mensajeExito.value = ''

  try {
    const telLimpio = limpiarTelefono(formulario.value.telefono)
    const payload = {
      nombre: formulario.value.nombre.trim(),
      apellido: formulario.value.apellido.trim(),
      correo: formulario.value.correo.trim(),
      telefono: telLimpio,
      direccion: formulario.value.direccion.trim()
    }

    const respuesta = await cuentaServicio.modificarMisDatos(payload)

    // Actualizar estado de sesión en memoria y localStorage
    sesion.actualizarDatos(respuesta)

    mensajeExito.value = 'Tus datos personales se han actualizado correctamente.'
  } catch (error) {
    mensajeError.value = extraerMensajeError(error, 'Error al actualizar los datos personales.')
  } finally {
    guardando.value = false
  }
}

// ---------------------------------------------------------------
// Cambiar Contraseña (todos los roles)
// ---------------------------------------------------------------
const formularioClave = ref({ claveActual: '', claveNueva: '', confirmacion: '' })
const erroresClave = ref({ claveActual: '', claveNueva: '', confirmacion: '' })
const cambiandoClave = ref(false)
const mostrarClaves = ref(false)
const mensajeErrorClave = ref('')
const mensajeExitoClave = ref('')

/** BCrypt solo procesa 72 bytes: una "ñ" o una tilde ocupan 2 bytes en UTF-8. */
function bytesUtf8(texto) {
  return new TextEncoder().encode(texto).length
}

function validarClaves() {
  const { claveActual, claveNueva, confirmacion } = formularioClave.value
  erroresClave.value = { claveActual: '', claveNueva: '', confirmacion: '' }
  mensajeErrorClave.value = ''
  mensajeExitoClave.value = ''
  let valido = true

  if (!claveActual) {
    erroresClave.value.claveActual = 'La contraseña actual es obligatoria.'
    valido = false
  }

  if (!claveNueva.trim()) {
    erroresClave.value.claveNueva = 'La nueva contraseña es obligatoria.'
    valido = false
  } else if (claveNueva.length < 8 || claveNueva.length > 64) {
    erroresClave.value.claveNueva = 'La nueva contraseña debe tener entre 8 y 64 caracteres.'
    valido = false
  } else if (bytesUtf8(claveNueva) > 72) {
    erroresClave.value.claveNueva = 'La nueva contraseña es demasiado larga. Usa una más corta o con menos caracteres especiales.'
    valido = false
  } else if (claveNueva === claveActual) {
    erroresClave.value.claveNueva = 'La nueva contraseña debe ser distinta a la actual.'
    valido = false
  }

  if (!confirmacion) {
    erroresClave.value.confirmacion = 'Confirma la nueva contraseña.'
    valido = false
  } else if (confirmacion !== claveNueva) {
    erroresClave.value.confirmacion = 'Las contraseñas no coinciden.'
    valido = false
  }

  return valido
}

async function cambiarContrasena() {
  if (!validarClaves()) return

  cambiandoClave.value = true
  try {
    const respuesta = await cuentaServicio.cambiarContrasena({
      claveActual: formularioClave.value.claveActual,
      claveNueva: formularioClave.value.claveNueva
    })
    mensajeExitoClave.value = respuesta?.mensaje || 'Contraseña actualizada correctamente.'
    formularioClave.value = { claveActual: '', claveNueva: '', confirmacion: '' }
    mostrarClaves.value = false
  } catch (error) {
    // 400 = clave actual incorrecta o inválida: la sesión sigue abierta.
    mensajeErrorClave.value = extraerMensajeError(error, 'No se pudo cambiar la contraseña.')
  } finally {
    cambiandoClave.value = false
  }
}
</script>

<template>
  <div class="contenedor">
    <div class="tarjeta tarjeta-perfil">
      <div class="encabezado-perfil">
        <div class="titulo-con-rol">
          <h1>Mis Datos Personales</h1>
          <span :class="['insignia', `insignia-${sesion.rolActual.value?.toLowerCase()}`]">
            {{ sesion.rolActual.value }}
          </span>
        </div>
        <p class="subtitulo">
          <template v-if="esSoloLectura">
            Consulta tu información de cuenta. Tu rol no permite modificar estos datos.
          </template>
          <template v-else>
            Consulta y actualiza tu información de contacto y entrega.
          </template>
        </p>
        <p v-if="cargandoPerfil" class="texto-ayuda">Cargando datos de tu cuenta...</p>
      </div>

      <AlertaMensaje
        v-if="mensajeError"
        tipo="error"
        :mensaje="mensajeError"
        @cerrar="mensajeError = ''"
      />

      <AlertaMensaje
        v-if="mensajeExito"
        tipo="exito"
        :mensaje="mensajeExito"
        @cerrar="mensajeExito = ''"
      />

      <form class="formulario" @submit.prevent="guardarCambios" novalidate>
        <fieldset class="grupo-datos" :disabled="esSoloLectura || cargandoPerfil">
          <div class="fila-doble">
            <div class="grupo-campo">
              <label for="nombre" class="etiqueta">
                Nombre <span v-if="!esSoloLectura" class="requerido">*</span>
              </label>
              <input
                id="nombre"
                v-model="formulario.nombre"
                type="text"
                class="campo-texto"
                :class="{ 'con-error': erroresValidacion.nombre }"
                :readonly="esSoloLectura"
                required
              />
              <span v-if="erroresValidacion.nombre" class="texto-error">
                {{ erroresValidacion.nombre }}
              </span>
            </div>

            <div class="grupo-campo">
              <label for="apellido" class="etiqueta">
                Apellido <span v-if="!esSoloLectura" class="requerido">*</span>
              </label>
              <input
                id="apellido"
                v-model="formulario.apellido"
                type="text"
                class="campo-texto"
                :class="{ 'con-error': erroresValidacion.apellido }"
                :readonly="esSoloLectura"
                required
              />
              <span v-if="erroresValidacion.apellido" class="texto-error">
                {{ erroresValidacion.apellido }}
              </span>
            </div>
          </div>

          <div class="fila-doble">
            <div class="grupo-campo">
              <label for="correo" class="etiqueta">
                Correo Electrónico<template v-if="!esSoloLectura"> (Editable) <span class="requerido">*</span></template>
              </label>
              <input
                id="correo"
                v-model="formulario.correo"
                type="email"
                class="campo-texto"
                :class="{ 'con-error': erroresValidacion.correo }"
                :readonly="esSoloLectura"
                required
              />
              <span v-if="erroresValidacion.correo" class="texto-error">
                {{ erroresValidacion.correo }}
              </span>
            </div>

            <div class="grupo-campo">
              <label for="telefono" class="etiqueta">
                Teléfono de Contacto <span v-if="!esSoloLectura" class="requerido">*</span>
              </label>
              <input
                id="telefono"
                v-model="formulario.telefono"
                type="tel"
                class="campo-texto"
                :class="{ 'con-error': erroresValidacion.telefono }"
                :readonly="esSoloLectura"
                :placeholder="esSoloLectura ? 'Sin teléfono registrado' : ''"
                required
              />
              <span v-if="erroresValidacion.telefono" class="texto-error">
                {{ erroresValidacion.telefono }}
              </span>
            </div>
          </div>

          <div class="grupo-campo">
            <label for="direccion" class="etiqueta">
              Dirección Habitual de Entrega
            </label>
            <textarea
              id="direccion"
              v-model="formulario.direccion"
              rows="3"
              class="campo-area"
              :class="{ 'con-error': erroresValidacion.direccion }"
              :readonly="esSoloLectura"
              maxlength="200"
              :placeholder="esSoloLectura ? 'Sin dirección registrada' : 'Dirección para precargar en tus pedidos'"
            ></textarea>
            <span v-if="erroresValidacion.direccion" class="texto-error">
              {{ erroresValidacion.direccion }}
            </span>
            <span v-if="!esSoloLectura" class="texto-ayuda">{{ formulario.direccion.length }}/200 caracteres</span>
          </div>
        </fieldset>

        <div v-if="!esSoloLectura" class="acciones-formulario">
          <button type="submit" class="btn btn-primario" :disabled="guardando || cargandoPerfil">
            <span v-if="guardando">Guardando cambios...</span>
            <span v-else>Guardar Cambios</span>
          </button>
        </div>
      </form>
    </div>

    <!-- Cambiar Contraseña: disponible para ADMIN, GESTOR y CLIENTE -->
    <div class="tarjeta tarjeta-perfil">
      <div class="encabezado-perfil">
        <h2>Cambiar Contraseña</h2>
        <p class="subtitulo">
          Debe tener entre 8 y 64 caracteres. Por seguridad, primero confirma tu contraseña actual.
        </p>
      </div>

      <AlertaMensaje
        v-if="mensajeErrorClave"
        tipo="error"
        :mensaje="mensajeErrorClave"
        @cerrar="mensajeErrorClave = ''"
      />

      <AlertaMensaje
        v-if="mensajeExitoClave"
        tipo="exito"
        :mensaje="mensajeExitoClave"
        @cerrar="mensajeExitoClave = ''"
      />

      <form class="formulario" @submit.prevent="cambiarContrasena" novalidate>
        <div class="grupo-campo">
          <label for="claveActual" class="etiqueta">
            Contraseña Actual <span class="requerido">*</span>
          </label>
          <input
            id="claveActual"
            v-model="formularioClave.claveActual"
            :type="mostrarClaves ? 'text' : 'password'"
            class="campo-texto"
            :class="{ 'con-error': erroresClave.claveActual }"
            autocomplete="current-password"
            required
          />
          <span v-if="erroresClave.claveActual" class="texto-error">
            {{ erroresClave.claveActual }}
          </span>
        </div>

        <div class="fila-doble">
          <div class="grupo-campo">
            <label for="claveNueva" class="etiqueta">
              Nueva Contraseña <span class="requerido">*</span>
            </label>
            <input
              id="claveNueva"
              v-model="formularioClave.claveNueva"
              :type="mostrarClaves ? 'text' : 'password'"
              class="campo-texto"
              :class="{ 'con-error': erroresClave.claveNueva }"
              autocomplete="new-password"
              maxlength="64"
              required
            />
            <span v-if="erroresClave.claveNueva" class="texto-error">
              {{ erroresClave.claveNueva }}
            </span>
            <span v-else class="texto-ayuda">{{ formularioClave.claveNueva.length }}/64 caracteres</span>
          </div>

          <div class="grupo-campo">
            <label for="confirmacion" class="etiqueta">
              Confirmar Nueva Contraseña <span class="requerido">*</span>
            </label>
            <input
              id="confirmacion"
              v-model="formularioClave.confirmacion"
              :type="mostrarClaves ? 'text' : 'password'"
              class="campo-texto"
              :class="{ 'con-error': erroresClave.confirmacion }"
              autocomplete="new-password"
              maxlength="64"
              required
            />
            <span v-if="erroresClave.confirmacion" class="texto-error">
              {{ erroresClave.confirmacion }}
            </span>
          </div>
        </div>

        <label class="opcion-mostrar">
          <input v-model="mostrarClaves" type="checkbox" />
          Mostrar contraseñas
        </label>

        <div class="acciones-formulario">
          <button type="submit" class="btn btn-primario" :disabled="cambiandoClave">
            <span v-if="cambiandoClave">Actualizando...</span>
            <span v-else>Cambiar Contraseña</span>
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<style scoped>
.tarjeta-perfil {
  max-width: 720px;
  margin: 1.5rem auto;
}

.encabezado-perfil {
  margin-bottom: 1.5rem;
  border-bottom: 1px solid var(--color-borde);
  padding-bottom: 1rem;
}

.titulo-con-rol {
  display: flex;
  align-items: center;
  gap: 1rem;
  flex-wrap: wrap;
}

.grupo-datos {
  display: flex;
  flex-direction: column;
  gap: 1.1rem;
  border: none;
  padding: 0;
  margin: 0;
  min-width: 0;
}

.fila-doble {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1.25rem;
}

.opcion-mostrar {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.9rem;
  cursor: pointer;
}

.acciones-formulario {
  display: flex;
  justify-content: flex-end;
  margin-top: 1rem;
}

@media (max-width: 640px) {
  .fila-doble {
    grid-template-columns: 1fr;
  }
}
</style>

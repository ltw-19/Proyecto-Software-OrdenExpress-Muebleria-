<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { sesion } from '../estado/sesion.js'
import { muebleServicio, extraerMensajeError } from '../servicios/muebleServicio.js'
import { carritoServicio } from '../servicios/carritoServicio.js'
import { resenaServicio } from '../servicios/resenaServicio.js'
import AlertaMensaje from '../componentes/AlertaMensaje.vue'
import VentanaFlotante from '../componentes/VentanaFlotante.vue'

const route = useRoute()

const mueble = ref(null)
const cargando = ref(false)
const agregando = ref(false)
const cantidad = ref(1)
const imagenConError = ref(false)
const mensajeError = ref('')
const mensajeExito = ref('')

// Estado de reseñas (Consultar y Añadir Reseña)
const resenas = ref([])
const promedioCalificacion = ref(0)
const totalResenas = ref(0)
const cargandoResenas = ref(false)
const errorResenas = ref('')
const ordenResenas = ref('recientes')

const calificacionNueva = ref(0)
const calificacionHover = ref(0)
const comentarioNuevo = ref('')
const enviandoResena = ref(false)
const errorFormularioResena = ref('')
const exitoFormularioResena = ref('')

// Estado de edición de reseña propia (Modificar Reseña)
const resenaEditandoId = ref(null)
const calificacionEditada = ref(0)
const calificacionEditadaHover = ref(0)
const comentarioEditado = ref('')
const guardandoEdicionResena = ref(false)
const errorEdicionResena = ref('')
const exitoListadoResena = ref('')

// Estado de eliminación de reseña (Eliminar Reseña)
const eliminandoResenaId = ref(null)
const errorListadoResena = ref('')

let secuenciaCargaMueble = 0
let secuenciaCargaResenas = 0

onMounted(async () => {
  await cargarMueble()
})

watch(
  () => route.params.id,
  (nuevoId) => {
    if (nuevoId) {
      cantidad.value = 1
      mensajeExito.value = ''
      resenas.value = []
      promedioCalificacion.value = 0
      totalResenas.value = 0
      errorResenas.value = ''
      ordenResenas.value = 'recientes'
      errorFormularioResena.value = ''
      exitoFormularioResena.value = ''
      calificacionNueva.value = 0
      calificacionHover.value = 0
      comentarioNuevo.value = ''
      resenaEditandoId.value = null
      calificacionEditada.value = 0
      calificacionEditadaHover.value = 0
      comentarioEditado.value = ''
      errorEdicionResena.value = ''
      exitoListadoResena.value = ''
      errorListadoResena.value = ''
      eliminandoResenaId.value = null
      cargarMueble()
    }
  }
)

async function cargarMueble() {
  const secuenciaActual = ++secuenciaCargaMueble
  cargando.value = true
  mensajeError.value = ''
  imagenConError.value = false

  try {
    const detalle = await muebleServicio.obtenerPorId(route.params.id)
    if (secuenciaActual !== secuenciaCargaMueble) return
    mueble.value = detalle
    if (detalle?.id) {
      cargarResenas(detalle.id)
    }
  } catch (error) {
    if (secuenciaActual !== secuenciaCargaMueble) return
    mensajeError.value = extraerMensajeError(error, 'No se pudo encontrar el mueble solicitado.')
    mueble.value = null
    resenas.value = []
    promedioCalificacion.value = 0
    totalResenas.value = 0
  } finally {
    if (secuenciaActual === secuenciaCargaMueble) {
      cargando.value = false
    }
  }
}

async function cargarResenas(idMueble) {
  const secuenciaActual = ++secuenciaCargaResenas
  cargandoResenas.value = true
  errorResenas.value = ''

  try {
    const datos = await resenaServicio.consultarPorMueble(idMueble)
    if (secuenciaActual !== secuenciaCargaResenas) return
    promedioCalificacion.value = Number(datos.promedioCalificacion ?? 0)
    totalResenas.value = Number(datos.totalResenas ?? 0)
    resenas.value = Array.isArray(datos.resenas) ? datos.resenas : []
  } catch (error) {
    if (secuenciaActual !== secuenciaCargaResenas) return
    errorResenas.value = extraerMensajeError(error, 'No se pudieron cargar las reseñas de este mueble.')
    resenas.value = []
    promedioCalificacion.value = 0
    totalResenas.value = 0
  } finally {
    if (secuenciaActual === secuenciaCargaResenas) {
      cargandoResenas.value = false
    }
  }
}

const promedioFormateado = computed(() => {
  return new Intl.NumberFormat('es-VE', {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1
  }).format(Number(promedioCalificacion.value || 0))
})

const resenasOrdenadas = computed(() => {
  if (ordenResenas.value === 'recientes') {
    return resenas.value
  }
  const factor = ordenResenas.value === 'altas' ? -1 : 1
  return [...resenas.value].sort((a, b) => {
    const difCalificacion = (Number(a.calificacion || 0) - Number(b.calificacion || 0)) * factor
    if (difCalificacion !== 0) return difCalificacion
    const fechaA = a.fechaCreacion ? new Date(a.fechaCreacion).getTime() : 0
    const fechaB = b.fechaCreacion ? new Date(b.fechaCreacion).getTime() : 0
    return fechaB - fechaA
  })
})

function formatearFechaResena(fechaIso) {
  if (!fechaIso) return ''
  const fecha = new Date(fechaIso)
  if (Number.isNaN(fecha.getTime())) return ''
  return new Intl.DateTimeFormat('es-VE', {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(fecha)
}

function validarCamposResena(calificacion, comentario) {
  if (!Number.isInteger(calificacion) || calificacion < 1 || calificacion > 5) {
    return { valido: false, error: 'Selecciona una calificación entre 1 y 5 estrellas.' }
  }
  const comentarioLimpio = (comentario || '').trim()
  if (!comentarioLimpio) {
    return { valido: false, error: 'Escribe un comentario para tu reseña.' }
  }
  if (comentarioLimpio.length > 500) {
    return { valido: false, error: 'El comentario admite máximo 500 caracteres.' }
  }
  return { valido: true, comentarioLimpio }
}

async function enviarResena() {
  if (!mueble.value || enviandoResena.value) return

  errorFormularioResena.value = ''
  exitoFormularioResena.value = ''
  exitoListadoResena.value = ''

  const validacion = validarCamposResena(calificacionNueva.value, comentarioNuevo.value)
  if (!validacion.valido) {
    errorFormularioResena.value = validacion.error
    return
  }
  const comentarioLimpio = validacion.comentarioLimpio

  enviandoResena.value = true
  try {
    await resenaServicio.anadir({
      idMueble: mueble.value.id,
      calificacion: calificacionNueva.value,
      comentario: comentarioLimpio
    })
    calificacionNueva.value = 0
    calificacionHover.value = 0
    comentarioNuevo.value = ''
    exitoFormularioResena.value = '¡Tu reseña se publicó correctamente!'
    await cargarResenas(mueble.value.id)
  } catch (error) {
    const mensaje = extraerMensajeError(error, 'No se pudo publicar tu reseña.')
    if (error.response?.status === 403) {
      ventanaFlotante.value = {
        mostrar: true,
        titulo: 'Compra requerida',
        mensaje,
        tipo: 'error',
        textoBoton: 'Entendido',
        accionPendiente: null
      }
    } else {
      errorFormularioResena.value = mensaje
    }
  } finally {
    enviandoResena.value = false
  }
}

function esAutorResena(resena) {
  return sesion.esCliente.value
    && Boolean(sesion.usuario.value?.id)
    && sesion.usuario.value.id === resena.idUsuario
}

function iniciarEdicionResena(resena) {
  resenaEditandoId.value = resena.id
  calificacionEditada.value = Number(resena.calificacion) || 0
  calificacionEditadaHover.value = 0
  comentarioEditado.value = resena.comentario || ''
  errorEdicionResena.value = ''
  exitoListadoResena.value = ''
}

function cancelarEdicionResena() {
  resenaEditandoId.value = null
  calificacionEditada.value = 0
  calificacionEditadaHover.value = 0
  comentarioEditado.value = ''
  errorEdicionResena.value = ''
}

async function guardarEdicionResena(resena) {
  if (!mueble.value || guardandoEdicionResena.value) return

  errorEdicionResena.value = ''
  exitoListadoResena.value = ''

  const validacion = validarCamposResena(calificacionEditada.value, comentarioEditado.value)
  if (!validacion.valido) {
    errorEdicionResena.value = validacion.error
    return
  }

  guardandoEdicionResena.value = true
  try {
    await resenaServicio.modificar(resena.id, {
      calificacion: calificacionEditada.value,
      comentario: validacion.comentarioLimpio
    })
    cancelarEdicionResena()
    exitoListadoResena.value = '¡Tu reseña se actualizó correctamente!'
    await cargarResenas(mueble.value.id)
  } catch (error) {
    errorEdicionResena.value = extraerMensajeError(error, 'No se pudo actualizar tu reseña.')
  } finally {
    guardandoEdicionResena.value = false
  }
}

function puedeEliminarResena(resena) {
  return sesion.esAdmin.value || esAutorResena(resena)
}

function solicitarEliminacionResena(resena) {
  errorListadoResena.value = ''
  exitoListadoResena.value = ''

  ventanaFlotante.value = {
    mostrar: true,
    titulo: 'Eliminar Reseña',
    mensaje: `¿Eliminar la reseña de ${resena.nombreAutor || 'este cliente'} (${resena.calificacion}/5 estrellas)? Esta acción no se puede deshacer.`,
    tipo: 'error',
    textoBoton: 'Sí, Eliminar',
    accionPendiente: () => ejecutarEliminacionResena(resena)
  }
}

async function ejecutarEliminacionResena(resena) {
  if (!mueble.value || eliminandoResenaId.value) return

  eliminandoResenaId.value = resena.id
  errorListadoResena.value = ''
  exitoListadoResena.value = ''

  try {
    await resenaServicio.eliminar(resena.id)
    if (resenaEditandoId.value === resena.id) {
      cancelarEdicionResena()
    }
    exitoListadoResena.value = 'La reseña ha sido eliminada correctamente.'
    await cargarResenas(mueble.value.id)
  } catch (error) {
    errorListadoResena.value = extraerMensajeError(error, 'No se pudo eliminar la reseña.')
  } finally {
    eliminandoResenaId.value = null
  }
}

const precioUsdFormateado = computed(() => {
  if (!mueble.value || mueble.value.precioUsd == null || isNaN(mueble.value.precioUsd)) {
    return '$ 0,00'
  }
  return '$ ' + new Intl.NumberFormat('es-VE', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  }).format(mueble.value.precioUsd)
})

const precioBsFormateado = computed(() => {
  if (!mueble.value || mueble.value.precioBs == null || isNaN(mueble.value.precioBs)) {
    return 'Bs. —'
  }
  return 'Bs. ' + new Intl.NumberFormat('es-VE', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  }).format(mueble.value.precioBs)
})

const dimensionesFormateadas = computed(() => {
  const d = mueble.value?.dimensiones
  if (!d) return ''
  if (typeof d === 'string') return d
  const ancho = d.ancho ?? '—'
  const prof = d.profundidad ?? '—'
  const alto = d.alto ?? '—'
  return `${ancho} × ${prof} × ${alto} cm`
})

const estaDisponible = computed(() => {
  if (!mueble.value) return false
  if (mueble.value.disponible !== undefined) {
    return Boolean(mueble.value.disponible)
  }
  if (mueble.value.unidades !== undefined && mueble.value.unidades !== null) {
    return mueble.value.unidades > 0
  }
  return true
})

const maximoCantidad = computed(() => {
  if (mueble.value?.unidades !== undefined && mueble.value.unidades !== null && mueble.value.unidades > 0) {
    return mueble.value.unidades
  }
  return 99
})

// Ventana flotante para mostrar advertencias y errores (p. ej. stock insuficiente)
const ventanaFlotante = ref({
  mostrar: false,
  titulo: 'Stock Insuficiente',
  mensaje: '',
  tipo: 'error',
  textoBoton: 'Entendido',
  accionPendiente: null
})

function cerrarVentanaFlotante() {
  ventanaFlotante.value.mostrar = false
  ventanaFlotante.value.accionPendiente = null
}

async function confirmarVentanaFlotante() {
  const accion = ventanaFlotante.value.accionPendiente
  cerrarVentanaFlotante()
  if (accion) await accion()
}

async function anadirAlCarrito() {
  if (!mueble.value || !estaDisponible.value) return

  const num = Number(cantidad.value)
  if (!Number.isInteger(num) || num < 1) {
    mensajeError.value = 'Ingresa una cantidad entera válida (mínimo 1 unidad).'
    return
  }
  if (num > maximoCantidad.value) {
    ventanaFlotante.value = {
      mostrar: true,
      titulo: 'Stock Insuficiente',
      mensaje: `No hay suficiente stock disponible para añadir ${num} unidad(es) de «${mueble.value.nombre}» a tu carrito. La cantidad máxima permitida es de ${maximoCantidad.value} unidad(es).`,
      tipo: 'error',
      textoBoton: 'Entendido',
      accionPendiente: null
    }
    return
  }

  agregando.value = true
  mensajeError.value = ''
  mensajeExito.value = ''

  try {
    await carritoServicio.agregarItem(mueble.value.id, num)
    mensajeExito.value = `¡Se agregó "${mueble.value.nombre}" (${num} unid.) a tu carrito!`
  } catch (error) {
    const errorMsg = extraerMensajeError(error, 'No se pudo añadir el mueble al carrito.')
    const esStockInsuficiente = errorMsg.toLowerCase().includes('stock')

    if (esStockInsuficiente) {
      ventanaFlotante.value = {
        mostrar: true,
        titulo: 'Stock Insuficiente',
        mensaje: errorMsg === 'Stock insuficiente'
          ? `No hay suficiente stock disponible para añadir ${num} unidad(es) de «${mueble.value.nombre}» a tu carrito. Por favor, selecciona una cantidad menor.`
          : errorMsg,
        tipo: 'error',
        textoBoton: 'Entendido',
        accionPendiente: null
      }
    } else if (error.response?.status === 409) {
      ventanaFlotante.value = {
        mostrar: true,
        titulo: 'Mueble ya en el carrito',
        mensaje: errorMsg,
        tipo: 'aviso',
        textoBoton: 'Entendido',
        accionPendiente: null
      }
    } else {
      mensajeError.value = errorMsg
    }
  } finally {
    agregando.value = false
  }
}
</script>

<template>
  <div class="contenedor vista-detalle-mueble">
    <div class="barra-superior">
      <router-link to="/catalogo" class="btn btn-outline btn-sm">
        ← Volver al Catálogo
      </router-link>

      <nav v-if="mueble" class="miga-pan" aria-label="Ruta de navegación">
        <router-link to="/catalogo">Catálogo</router-link>
        <span class="separador">/</span>
        <span>{{ mueble.categoria }}</span>
        <span class="separador">/</span>
        <span class="actual">{{ mueble.nombre }}</span>
      </nav>
    </div>

    <!-- Ventana Flotante para Notificaciones, Errores y Confirmación -->
    <VentanaFlotante
      :mostrar="ventanaFlotante.mostrar"
      :titulo="ventanaFlotante.titulo"
      :mensaje="ventanaFlotante.mensaje"
      :tipo="ventanaFlotante.tipo"
      :texto-boton="ventanaFlotante.textoBoton || 'Entendido'"
      @cerrar="cerrarVentanaFlotante"
    >
      <template v-if="ventanaFlotante.accionPendiente" #acciones>
        <div class="acciones-modal-confirmacion">
          <button
            type="button"
            class="btn btn-outline"
            :disabled="Boolean(eliminandoResenaId)"
            @click="cerrarVentanaFlotante"
          >
            Cancelar
          </button>
          <button
            type="button"
            class="btn btn-peligro-solido"
            :disabled="Boolean(eliminandoResenaId)"
            @click="confirmarVentanaFlotante"
          >
            {{ ventanaFlotante.textoBoton || 'Sí, Eliminar' }}
          </button>
        </div>
      </template>
    </VentanaFlotante>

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

    <!-- Estado de Carga -->
    <div v-if="cargando" class="estado-carga">
      <div class="spinner" aria-hidden="true"></div>
      <p>Cargando información del mueble...</p>
    </div>

    <!-- Estado No Encontrado -->
    <div v-else-if="!mueble" class="tarjeta estado-vacio">
      <div class="icono-vacio">🪑</div>
      <h2>Mueble no encontrado</h2>
      <p>La pieza que buscas no existe o ya no forma parte del catálogo.</p>
      <router-link to="/catalogo" class="btn btn-primario">
        Explorar el Catálogo
      </router-link>
    </div>

    <!-- Ficha Completa del Mueble + Sección de Reseñas -->
    <template v-else>
      <article class="tarjeta ficha-mueble">
      <div class="cuadricula-ficha">
        <!-- Columna Izquierda: Imagen Ampliada -->
        <div class="columna-imagen">
          <div class="marco-imagen">
            <img
              v-if="mueble.urlFoto && !imagenConError"
              :src="mueble.urlFoto"
              :alt="mueble.nombre"
              class="imagen-grande"
              @error="imagenConError = true"
            />
            <div v-else class="imagen-respaldo">
              <svg
                class="icono-mueble"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.5"
                stroke-linecap="round"
                stroke-linejoin="round"
              >
                <path d="M7 11V7a5 5 0 0 1 10 0v4" />
                <path d="M4 11h16a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z" />
                <line x1="6" y1="21" x2="6" y2="23" />
                <line x1="18" y1="21" x2="18" y2="23" />
              </svg>
              <span>Galería de Casa</span>
            </div>

            <span class="insignia-codigo">{{ mueble.codigo || 'M-000' }}</span>

            <div class="insignia-estado-flotante">
              <span
                v-if="sesion.esAdmin.value || sesion.esGestor.value"
                :class="[
                  'insignia-stock',
                  mueble.unidades > 0 ? 'stock-disponible' : 'stock-agotado'
                ]"
              >
                Stock: {{ mueble.unidades ?? (estaDisponible ? 'Disponible' : 0) }} uds.
              </span>
              <span
                v-else
                :class="[
                  'insignia-disponibilidad',
                  estaDisponible ? 'disponible' : 'agotado'
                ]"
              >
                {{ estaDisponible ? 'Disponible' : 'Agotado' }}
              </span>
            </div>
          </div>
        </div>

        <!-- Columna Derecha: Información Detallada -->
        <div class="columna-detalles">
          <span class="etiqueta-categoria">{{ mueble.categoria }}</span>
          <h1 class="titulo-mueble">{{ mueble.nombre }}</h1>

          <p class="descripcion-completa">{{ mueble.descripcion }}</p>

          <!-- Especificaciones Técnicas -->
          <div class="bloque-especificaciones">
            <h3>Especificaciones</h3>
            <div class="lista-specs">
              <div class="fila-spec">
                <span class="label-spec">Código de referencia:</span>
                <strong>{{ mueble.codigo }}</strong>
              </div>
              <div v-if="mueble.material" class="fila-spec">
                <span class="label-spec">Materiales:</span>
                <strong>{{ mueble.material }}</strong>
              </div>
              <div v-if="dimensionesFormateadas" class="fila-spec">
                <span class="label-spec">Dimensiones (Ancho × Prof. × Alto):</span>
                <strong>{{ dimensionesFormateadas }}</strong>
              </div>
              <div class="fila-spec">
                <span class="label-spec">Estado:</span>
                <strong v-if="sesion.esAdmin.value || sesion.esGestor.value">
                  {{ mueble.unidades }} unidad(es) en inventario
                </strong>
                <strong v-else>
                  {{ estaDisponible ? 'Disponible para entrega' : 'Temporalmente agotado' }}
                </strong>
              </div>
            </div>
          </div>

          <!-- Bloque Bimonetario -->
          <div class="bloque-precios">
            <div class="precio-principal">
              <span class="cifra-usd">{{ precioUsdFormateado }}</span>
              <span class="moneda-usd">USD</span>
            </div>
            <div class="precio-secundario">
              <span class="cifra-bs">{{ precioBsFormateado }}</span>
              <span class="nota-bcv">Calculado a tasa oficial del BCV</span>
            </div>
          </div>

          <!-- Acciones para CLIENTE -->
          <div v-if="sesion.esCliente.value" class="zona-compra-cliente">
            <div class="control-cantidad">
              <label for="cantidad-detalle" class="etiqueta">Cantidad:</label>
              <input
                id="cantidad-detalle"
                v-model.number="cantidad"
                type="number"
                min="1"
                :max="maximoCantidad"
                class="campo-texto input-cantidad"
                :disabled="!estaDisponible || agregando"
              />
            </div>

            <button
              type="button"
              class="btn btn-primario btn-agregar-grande"
              :disabled="!estaDisponible || agregando"
              @click="anadirAlCarrito"
            >
              <span v-if="agregando">Añadiendo...</span>
              <span v-else-if="estaDisponible">Añadir al carrito</span>
              <span v-else>Agotado</span>
            </button>
          </div>

          <div v-if="mensajeExito && sesion.esCliente.value" class="acceso-rapido-carrito">
            <router-link to="/carrito" class="btn btn-secundario btn-sm">
              🛒 Ir a mi Carrito
            </router-link>
          </div>

          <!-- Acciones para ADMIN / GESTOR -->
          <div v-else-if="sesion.esAdmin.value || sesion.esGestor.value" class="zona-admin">
            <p class="nota-admin">
              Vista de consulta administrativa. Puedes gestionar el registro y unidades desde el Inventario.
            </p>
            <router-link to="/inventario" class="btn btn-secundario btn-sm">
              📦 Ir al Inventario
            </router-link>
          </div>
        </div>
      </div>
      </article>

      <!-- Sección de Reseñas (Consultar y Añadir Reseña) -->
      <section class="tarjeta seccion-resenas" aria-labelledby="titulo-resenas">
        <div class="encabezado-resenas">
          <div>
            <h2 id="titulo-resenas" class="titulo-resenas">Reseñas de clientes</h2>
            <p class="subtitulo-resenas">
              <span v-if="totalResenas === 0">Sin reseñas aún</span>
              <span v-else-if="totalResenas === 1">1 reseña registrada</span>
              <span v-else>{{ totalResenas }} reseñas registradas</span>
            </p>
          </div>

          <div class="resumen-calificacion" aria-label="Calificación promedio">
            <span class="cifra-promedio">{{ promedioFormateado }}</span>
            <div class="grupo-estrellas">
              <div class="estrellas-lectura" :aria-label="`Promedio ${promedioFormateado} de 5 estrellas`">
                <span
                  v-for="estrella in 5"
                  :key="estrella"
                  :class="['estrella-icono', estrella <= Math.round(promedioCalificacion) ? 'activa' : 'inactiva']"
                  aria-hidden="true"
                >
                  ★
                </span>
              </div>
              <span class="etiqueta-promedio">de 5 estrellas</span>
            </div>
          </div>
        </div>

        <!-- Formulario para Añadir Reseña (solo CLIENTE) -->
        <form
          v-if="sesion.esCliente.value"
          class="formulario-resena"
          novalidate
          @submit.prevent="enviarResena"
        >
          <h3 class="titulo-formulario-resena">Deja tu reseña</h3>
          <p class="ayuda-compra-resena">
            Disponible para clientes que hayan adquirido este mueble en un pedido aprobado.
          </p>

          <AlertaMensaje
            v-if="errorFormularioResena"
            tipo="error"
            :mensaje="errorFormularioResena"
            @cerrar="errorFormularioResena = ''"
          />

          <AlertaMensaje
            v-if="exitoFormularioResena"
            tipo="exito"
            :mensaje="exitoFormularioResena"
            @cerrar="exitoFormularioResena = ''"
          />

          <div class="campo-grupo">
            <span class="etiqueta">Calificación *</span>
            <div class="selector-estrellas" role="radiogroup" aria-label="Calificación del mueble">
              <button
                v-for="estrella in 5"
                :key="estrella"
                type="button"
                role="radio"
                :aria-checked="calificacionNueva === estrella"
                :aria-label="`${estrella} ${estrella === 1 ? 'estrella' : 'estrellas'}`"
                :class="[
                  'btn-estrella',
                  estrella <= (calificacionHover || calificacionNueva) ? 'seleccionada' : ''
                ]"
                :disabled="enviandoResena"
                @mouseenter="calificacionHover = estrella"
                @mouseleave="calificacionHover = 0"
                @click="calificacionNueva = estrella"
              >
                ★
              </button>
              <span class="texto-calificacion-seleccionada">
                {{ calificacionNueva > 0 ? `${calificacionNueva} / 5` : 'Selecciona una puntuación' }}
              </span>
            </div>
          </div>

          <div class="campo-grupo">
            <label for="comentario-resena" class="etiqueta">Comentario *</label>
            <textarea
              id="comentario-resena"
              v-model="comentarioNuevo"
              rows="3"
              maxlength="500"
              class="campo-texto textarea-resena"
              placeholder="Cuéntanos sobre la calidad, acabados y comodidad de este mueble..."
              :disabled="enviandoResena"
            ></textarea>
            <div class="pie-comentario">
              <span class="contador-caracteres">{{ comentarioNuevo.length }} / 500</span>
            </div>
          </div>

          <div class="acciones-formulario-resena">
            <button
              type="submit"
              class="btn btn-primario"
              :disabled="enviandoResena"
            >
              {{ enviandoResena ? 'Publicando...' : 'Publicar reseña' }}
            </button>
          </div>
        </form>

        <!-- Listado de Reseñas (todos los roles) -->
        <div class="bloque-lista-resenas">
          <AlertaMensaje
            v-if="errorListadoResena"
            tipo="error"
            :mensaje="errorListadoResena"
            @cerrar="errorListadoResena = ''"
          />

          <AlertaMensaje
            v-if="exitoListadoResena"
            tipo="exito"
            :mensaje="exitoListadoResena"
            @cerrar="exitoListadoResena = ''"
          />

          <div v-if="cargandoResenas" class="estado-carga-resenas">
            <div class="spinner" aria-hidden="true"></div>
            <p>Cargando reseñas...</p>
          </div>

          <AlertaMensaje
            v-else-if="errorResenas"
            tipo="error"
            :mensaje="errorResenas"
            @cerrar="errorResenas = ''"
          />

          <div v-else-if="resenas.length === 0" class="estado-vacio-resenas">
            <p>Este mueble todavía no tiene reseñas. ¡Anímate a compartir tu experiencia cuando recibas tu pedido!</p>
          </div>

          <template v-else>
            <div class="barra-orden-resenas">
              <label for="orden-resenas" class="etiqueta">Ordenar por:</label>
              <select
                id="orden-resenas"
                v-model="ordenResenas"
                class="campo-texto select-orden-resenas"
              >
                <option value="recientes">Más recientes</option>
                <option value="altas">Calificación más alta primero</option>
                <option value="bajas">Calificación más baja primero</option>
              </select>
            </div>

            <ul class="lista-resenas">
              <li v-for="resena in resenasOrdenadas" :key="resena.id" class="tarjeta-resena">
                <div class="cabecera-tarjeta-resena">
                  <div class="autor-y-estrellas">
                    <strong class="nombre-autor">{{ resena.nombreAutor || 'Cliente' }}</strong>
                    <div class="estrellas-lectura" :aria-label="`${resena.calificacion} de 5 estrellas`">
                      <span
                        v-for="estrella in 5"
                        :key="estrella"
                        :class="['estrella-icono', estrella <= resena.calificacion ? 'activa' : 'inactiva']"
                        aria-hidden="true"
                      >
                        ★
                      </span>
                    </div>
                  </div>
                  <div class="cabecera-meta-resena">
                    <div class="fechas-resena">
                      <time v-if="resena.fechaCreacion" class="fecha-resena" :datetime="resena.fechaCreacion">
                        {{ formatearFechaResena(resena.fechaCreacion) }}
                      </time>
                      <span
                        v-if="resena.fechaModificacion"
                        class="insignia-editada"
                        :title="`Editada el ${formatearFechaResena(resena.fechaModificacion)}`"
                      >
                        (editada)
                      </span>
                    </div>
                    <button
                      v-if="esAutorResena(resena) && resenaEditandoId !== resena.id"
                      type="button"
                      class="btn btn-outline btn-xs"
                      :disabled="eliminandoResenaId === resena.id"
                      @click="iniciarEdicionResena(resena)"
                    >
                      Editar
                    </button>
                    <button
                      v-if="puedeEliminarResena(resena) && resenaEditandoId !== resena.id"
                      type="button"
                      class="btn btn-outline btn-xs btn-peligro"
                      :disabled="eliminandoResenaId === resena.id"
                      @click="solicitarEliminacionResena(resena)"
                    >
                      {{ eliminandoResenaId === resena.id ? 'Eliminando...' : 'Eliminar' }}
                    </button>
                  </div>
                </div>

                <form
                  v-if="resenaEditandoId === resena.id"
                  class="formulario-edicion-resena"
                  novalidate
                  @submit.prevent="guardarEdicionResena(resena)"
                >
                  <AlertaMensaje
                    v-if="errorEdicionResena"
                    tipo="error"
                    :mensaje="errorEdicionResena"
                    @cerrar="errorEdicionResena = ''"
                  />

                  <div class="campo-grupo">
                    <span class="etiqueta">Nueva calificación *</span>
                    <div class="selector-estrellas" role="radiogroup" aria-label="Editar calificación del mueble">
                      <button
                        v-for="estrella in 5"
                        :key="estrella"
                        type="button"
                        role="radio"
                        :aria-checked="calificacionEditada === estrella"
                        :aria-label="`${estrella} ${estrella === 1 ? 'estrella' : 'estrellas'}`"
                        :class="[
                          'btn-estrella',
                          estrella <= (calificacionEditadaHover || calificacionEditada) ? 'seleccionada' : ''
                        ]"
                        :disabled="guardandoEdicionResena"
                        @mouseenter="calificacionEditadaHover = estrella"
                        @mouseleave="calificacionEditadaHover = 0"
                        @click="calificacionEditada = estrella"
                      >
                        ★
                      </button>
                      <span class="texto-calificacion-seleccionada">
                        {{ calificacionEditada > 0 ? `${calificacionEditada} / 5` : 'Selecciona una puntuación' }}
                      </span>
                    </div>
                  </div>

                  <div class="campo-grupo">
                    <label :for="`editar-comentario-${resena.id}`" class="etiqueta">Comentario *</label>
                    <textarea
                      :id="`editar-comentario-${resena.id}`"
                      v-model="comentarioEditado"
                      rows="3"
                      maxlength="500"
                      class="campo-texto textarea-resena"
                      :disabled="guardandoEdicionResena"
                    ></textarea>
                    <div class="pie-comentario">
                      <span class="contador-caracteres">{{ comentarioEditado.length }} / 500</span>
                    </div>
                  </div>

                  <div class="acciones-edicion-resena">
                    <button
                      type="button"
                      class="btn btn-outline btn-sm"
                      :disabled="guardandoEdicionResena"
                      @click="cancelarEdicionResena"
                    >
                      Cancelar
                    </button>
                    <button
                      type="submit"
                      class="btn btn-primario btn-sm"
                      :disabled="guardandoEdicionResena"
                    >
                      {{ guardandoEdicionResena ? 'Guardando...' : 'Guardar cambios' }}
                    </button>
                  </div>
                </form>

                <p v-else class="comentario-resena">{{ resena.comentario }}</p>
              </li>
            </ul>
          </template>
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.vista-detalle-mueble {
  padding-top: 1.5rem;
  padding-bottom: 3rem;
}

.btn-sm {
  padding: 0.45rem 0.9rem;
  font-size: 0.85rem;
}

.btn:hover {
  text-decoration: none;
}

.barra-superior {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 1rem;
  margin-bottom: 1.5rem;
}

.miga-pan {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.875rem;
  color: var(--color-texto-mutado);
}

.miga-pan .separador {
  color: var(--color-borde);
}

.miga-pan .actual {
  color: var(--color-nogal-primario);
  font-weight: 600;
}

.estado-carga, .estado-vacio {
  text-align: center;
  padding: 4rem 1.5rem;
  color: var(--color-texto-secundario);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1rem;
}

.spinner {
  width: 40px;
  height: 40px;
  border: 3px solid var(--color-borde);
  border-top-color: var(--color-nogal-primario);
  border-radius: 50%;
  animation: girar 0.8s linear infinite;
}

@keyframes girar {
  to { transform: rotate(360deg); }
}

.icono-vacio {
  font-size: 3.5rem;
}

.ficha-mueble {
  padding: 2rem;
}

.cuadricula-ficha {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  gap: 2.5rem;
  align-items: start;
}

.marco-imagen {
  position: relative;
  width: 100%;
  aspect-ratio: 4 / 3;
  background-color: var(--color-nogal-fondo);
  border-radius: var(--radio-tarjeta);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--color-borde);
}

.imagen-grande {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.imagen-respaldo {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.5rem;
  color: var(--color-nogal-secundario);
}

.icono-mueble {
  width: 64px;
  height: 64px;
}

.insignia-codigo {
  position: absolute;
  top: 1rem;
  left: 1rem;
  background-color: rgba(33, 37, 41, 0.8);
  color: #FFFFFF;
  padding: 0.3rem 0.75rem;
  border-radius: 6px;
  font-size: 0.85rem;
  font-weight: 700;
  backdrop-filter: blur(4px);
}

.insignia-estado-flotante {
  position: absolute;
  top: 1rem;
  right: 1rem;
}

.insignia-stock,
.insignia-disponibilidad {
  display: inline-block;
  padding: 0.35rem 0.75rem;
  border-radius: 6px;
  font-size: 0.8rem;
  font-weight: 600;
  backdrop-filter: blur(4px);
}

.stock-disponible, .disponible {
  background-color: rgba(46, 125, 50, 0.92);
  color: #FFFFFF;
}

.stock-agotado, .agotado {
  background-color: rgba(198, 40, 40, 0.92);
  color: #FFFFFF;
}

.etiqueta-categoria {
  display: inline-block;
  font-size: 0.8rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.6px;
  color: var(--color-nogal-secundario);
  margin-bottom: 0.35rem;
}

.titulo-mueble {
  font-size: 2rem;
  color: var(--color-nogal-primario);
  margin-bottom: 1rem;
}

.descripcion-completa {
  font-size: 1rem;
  line-height: 1.7;
  color: var(--color-texto-principal);
  margin-bottom: 1.5rem;
}

.bloque-especificaciones {
  background-color: #FAFAFA;
  border: 1px solid var(--color-borde);
  border-radius: var(--radio-control);
  padding: 1.15rem;
  margin-bottom: 1.5rem;
}

.bloque-especificaciones h3 {
  font-size: 0.95rem;
  margin-bottom: 0.75rem;
  color: var(--color-nogal-primario);
}

.lista-specs {
  display: flex;
  flex-direction: column;
  gap: 0.6rem;
}

.fila-spec {
  display: flex;
  justify-content: space-between;
  gap: 1rem;
  font-size: 0.9rem;
  border-bottom: 1px dashed var(--color-borde);
  padding-bottom: 0.4rem;
}

.fila-spec:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.label-spec {
  color: var(--color-texto-secundario);
}

.bloque-precios {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 1rem;
  background-color: var(--color-nogal-fondo);
  padding: 1.15rem 1.35rem;
  border-radius: var(--radio-control);
  margin-bottom: 1.5rem;
}

.precio-principal {
  display: flex;
  align-items: baseline;
  gap: 0.4rem;
}

.cifra-usd {
  font-size: 2rem;
  font-weight: 800;
  color: var(--color-nogal-primario);
}

.moneda-usd {
  font-size: 0.9rem;
  font-weight: 700;
  color: var(--color-nogal-secundario);
}

.precio-secundario {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
}

.cifra-bs {
  font-size: 1.25rem;
  font-weight: 700;
  color: var(--color-texto-principal);
}

.nota-bcv {
  font-size: 0.75rem;
  color: var(--color-texto-mutado);
}

.zona-compra-cliente {
  display: flex;
  align-items: center;
  gap: 1rem;
}

.control-cantidad {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.input-cantidad {
  width: 75px;
  text-align: center;
  font-weight: 700;
}

.btn-agregar-grande {
  flex: 1;
  padding: 0.85rem 1.5rem;
  font-size: 1rem;
}

.acceso-rapido-carrito {
  margin-top: 1rem;
  display: flex;
  justify-content: flex-end;
}

.zona-admin {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 1rem;
  padding-top: 1rem;
  border-top: 1px solid var(--color-borde);
}

.nota-admin {
  font-size: 0.85rem;
  color: var(--color-texto-mutado);
  margin-bottom: 0;
  flex: 1;
}

/* Sección de Reseñas */
.seccion-resenas {
  margin-top: 1.75rem;
  padding: 2rem;
}

.encabezado-resenas {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 1.25rem;
  padding-bottom: 1.25rem;
  border-bottom: 1px solid var(--color-borde);
  margin-bottom: 1.5rem;
}

.titulo-resenas {
  font-size: 1.45rem;
  color: var(--color-nogal-primario);
  margin-bottom: 0.25rem;
}

.subtitulo-resenas {
  font-size: 0.9rem;
  color: var(--color-texto-secundario);
  margin-bottom: 0;
}

.resumen-calificacion {
  display: flex;
  align-items: center;
  gap: 0.85rem;
  background-color: var(--color-nogal-fondo);
  padding: 0.75rem 1.15rem;
  border-radius: var(--radio-control);
}

.cifra-promedio {
  font-size: 2rem;
  font-weight: 800;
  color: var(--color-nogal-primario);
  line-height: 1;
}

.grupo-estrellas {
  display: flex;
  flex-direction: column;
  gap: 0.15rem;
}

.estrellas-lectura {
  display: inline-flex;
  gap: 0.15rem;
}

.estrella-icono {
  font-size: 1.1rem;
  line-height: 1;
}

.estrella-icono.activa {
  color: #D97706;
}

.estrella-icono.inactiva {
  color: var(--color-nogal-claro);
}

.etiqueta-promedio {
  font-size: 0.78rem;
  color: var(--color-texto-secundario);
}

.formulario-resena {
  background-color: var(--color-fondo);
  border: 1px solid var(--color-borde);
  border-radius: var(--radio-control);
  padding: 1.35rem;
  margin-bottom: 1.75rem;
}

.titulo-formulario-resena {
  font-size: 1.1rem;
  color: var(--color-nogal-primario);
  margin-bottom: 0.25rem;
}

.ayuda-compra-resena {
  font-size: 0.85rem;
  color: var(--color-texto-secundario);
  margin-bottom: 1rem;
}

.campo-grupo {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  margin-bottom: 1rem;
}

.selector-estrellas {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.35rem;
}

.btn-estrella {
  background: none;
  border: 1px solid var(--color-borde);
  border-radius: 6px;
  padding: 0.3rem 0.55rem;
  font-size: 1.35rem;
  line-height: 1;
  color: var(--color-nogal-claro);
  cursor: pointer;
  transition: transform 0.12s ease, color 0.15s ease, border-color 0.15s ease;
}

.btn-estrella:hover:not(:disabled) {
  transform: scale(1.06);
  border-color: var(--color-nogal-secundario);
}

.btn-estrella.seleccionada {
  color: #D97706;
  border-color: #D97706;
  background-color: #FFFBEB;
}

.btn-estrella:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.texto-calificacion-seleccionada {
  font-size: 0.85rem;
  color: var(--color-texto-secundario);
  margin-left: 0.35rem;
}

.textarea-resena {
  width: 100%;
  resize: vertical;
  min-height: 88px;
  font-family: inherit;
}

.pie-comentario {
  display: flex;
  justify-content: flex-end;
}

.contador-caracteres {
  font-size: 0.78rem;
  color: var(--color-texto-mutado);
}

.acciones-formulario-resena {
  display: flex;
  justify-content: flex-end;
}

.estado-carga-resenas {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.75rem;
  padding: 2rem 1rem;
  color: var(--color-texto-secundario);
}

.estado-vacio-resenas {
  text-align: center;
  padding: 2rem 1rem;
  color: var(--color-texto-secundario);
  background-color: var(--color-fondo);
  border-radius: var(--radio-control);
  border: 1px dashed var(--color-borde);
}

.estado-vacio-resenas p {
  margin-bottom: 0;
}

.barra-orden-resenas {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 0.6rem;
  margin-bottom: 1rem;
}

.select-orden-resenas {
  width: auto;
  min-width: 220px;
}

.lista-resenas {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.tarjeta-resena {
  border: 1px solid var(--color-borde);
  border-radius: var(--radio-control);
  padding: 1.1rem 1.25rem;
  background-color: var(--color-superficie);
}

.cabecera-tarjeta-resena {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  flex-wrap: wrap;
  gap: 0.5rem 1rem;
  margin-bottom: 0.6rem;
}

.autor-y-estrellas {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.65rem;
}

.nombre-autor {
  color: var(--color-nogal-primario);
  font-size: 0.98rem;
}

.fecha-resena {
  font-size: 0.8rem;
  color: var(--color-texto-mutado);
}

.cabecera-meta-resena {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.65rem;
}

.fechas-resena {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.35rem;
}

.insignia-editada {
  font-size: 0.78rem;
  color: var(--color-texto-secundario);
  font-style: italic;
}

.btn-xs {
  padding: 0.25rem 0.65rem;
  font-size: 0.8rem;
}

.btn-peligro {
  background-color: transparent;
  color: #B71C1C;
  border-color: #E5A9A9;
}

.btn-peligro:hover:not(:disabled) {
  background-color: #FDECEA;
  color: #B71C1C;
  border-color: #C62828;
}

.acciones-modal-confirmacion {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 0.75rem;
  width: 100%;
}

.btn-peligro-solido {
  background-color: #C62828;
  color: #FFFFFF;
  border: 1px solid #C62828;
}

.btn-peligro-solido:hover:not(:disabled) {
  background-color: #A61B1B;
}

.formulario-edicion-resena {
  margin-top: 0.75rem;
  padding: 1rem;
  background-color: var(--color-fondo);
  border: 1px solid var(--color-borde);
  border-radius: var(--radio-control);
}

.acciones-edicion-resena {
  display: flex;
  justify-content: flex-end;
  gap: 0.65rem;
}

.comentario-resena {
  margin-bottom: 0;
  color: var(--color-texto-principal);
  line-height: 1.6;
  white-space: pre-line;
  word-break: break-word;
}

@media (max-width: 860px) {
  .ficha-mueble {
    padding: 1.25rem;
  }

  .seccion-resenas {
    padding: 1.25rem;
  }

  .cuadricula-ficha {
    grid-template-columns: 1fr;
    gap: 1.5rem;
  }

  .titulo-mueble {
    font-size: 1.65rem;
  }

  .zona-compra-cliente {
    flex-direction: column;
    align-items: stretch;
  }

  .acciones-formulario-resena .btn {
    width: 100%;
  }

  .barra-orden-resenas {
    flex-direction: column;
    align-items: stretch;
  }

  .select-orden-resenas {
    width: 100%;
  }

  .acciones-edicion-resena {
    flex-direction: column-reverse;
  }

  .acciones-edicion-resena .btn {
    width: 100%;
  }
}
</style>
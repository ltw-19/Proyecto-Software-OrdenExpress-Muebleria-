<script setup>
import { ref, onMounted } from 'vue'
import { pedidoServicio, extraerMensajeError } from '../servicios/pedidoServicio.js'
import AlertaMensaje from '../componentes/AlertaMensaje.vue'
import VentanaFlotante from '../componentes/VentanaFlotante.vue'

const pedidos = ref([])
const cargando = ref(false)
const eliminandoId = ref(null)
const guardandoEntrega = ref(false)
const mensajeError = ref('')
const mensajeExito = ref('')

// Estado para editar datos de entrega de un pedido PENDIENTE
const pedidoEditando = ref(null)
const formularioEntrega = ref({
  nombre: '',
  apellido: '',
  telefono: '',
  direccion: ''
})
const erroresEntrega = ref({
  nombre: '',
  apellido: '',
  telefono: '',
  direccion: ''
})
const errorEdicionEntrega = ref('')

// Ventana flotante para confirmar eliminación y mostrar resultados
const ventana = ref({
  mostrar: false,
  tipo: 'error',
  titulo: '',
  mensaje: '',
  textoBoton: 'Entendido',
  accionPendiente: null
})

function cerrarVentana() {
  ventana.value.mostrar = false
  ventana.value.accionPendiente = null
}

async function confirmarVentana() {
  const accion = ventana.value.accionPendiente
  cerrarVentana()
  if (accion) await accion()
}

onMounted(async () => {
  await cargarPedidos()
})

async function cargarPedidos() {
  cargando.value = true
  mensajeError.value = ''
  try {
    const res = await pedidoServicio.consultar()
    pedidos.value = Array.isArray(res) ? res : []
  } catch (error) {
    mensajeError.value = extraerMensajeError(error, 'No se pudieron cargar tus pedidos.')
    pedidos.value = []
  } finally {
    cargando.value = false
  }
}

function limpiarTelefono(tel) {
  return (tel || '').replace(/[\s\-\(\)]/g, '')
}

function abrirEdicionEntrega(pedido) {
  if (pedido.estado !== 'PENDIENTE') {
    mensajeError.value = 'Solo puedes editar los datos de entrega de pedidos en estado PENDIENTE.'
    return
  }
  pedidoEditando.value = pedido
  formularioEntrega.value = {
    nombre: pedido.entrega?.nombre || '',
    apellido: pedido.entrega?.apellido || '',
    telefono: pedido.entrega?.telefono || '',
    direccion: pedido.entrega?.direccion || ''
  }
  erroresEntrega.value = { nombre: '', apellido: '', telefono: '', direccion: '' }
  errorEdicionEntrega.value = ''
  mensajeError.value = ''
  mensajeExito.value = ''
}

function cancelarEdicionEntrega() {
  pedidoEditando.value = null
  erroresEntrega.value = { nombre: '', apellido: '', telefono: '', direccion: '' }
  errorEdicionEntrega.value = ''
}

function validarFormularioEntrega() {
  let valido = true
  erroresEntrega.value = { nombre: '', apellido: '', telefono: '', direccion: '' }

  if (!formularioEntrega.value.nombre.trim()) {
    erroresEntrega.value.nombre = 'El nombre es obligatorio.'
    valido = false
  }

  if (!formularioEntrega.value.apellido.trim()) {
    erroresEntrega.value.apellido = 'El apellido es obligatorio.'
    valido = false
  }

  const telLimpio = limpiarTelefono(formularioEntrega.value.telefono)
  if (!telLimpio) {
    erroresEntrega.value.telefono = 'El teléfono es obligatorio.'
    valido = false
  } else if (!/^\+?[0-9]{10,15}$/.test(telLimpio)) {
    erroresEntrega.value.telefono = 'El teléfono debe tener entre 10 y 15 dígitos.'
    valido = false
  }

  if (!formularioEntrega.value.direccion.trim()) {
    erroresEntrega.value.direccion = 'La dirección de entrega es obligatoria.'
    valido = false
  } else if (formularioEntrega.value.direccion.trim().length > 200) {
    erroresEntrega.value.direccion = 'La dirección no puede exceder los 200 caracteres.'
    valido = false
  }

  return valido
}

async function guardarEdicionEntrega() {
  if (!pedidoEditando.value || !validarFormularioEntrega()) return

  guardandoEntrega.value = true
  errorEdicionEntrega.value = ''
  mensajeError.value = ''
  mensajeExito.value = ''

  try {
    const payload = {
      nombre: formularioEntrega.value.nombre.trim(),
      apellido: formularioEntrega.value.apellido.trim(),
      telefono: limpiarTelefono(formularioEntrega.value.telefono),
      direccion: formularioEntrega.value.direccion.trim()
    }
    const actualizado = await pedidoServicio.editarEntrega(pedidoEditando.value.id, payload)
    const idx = pedidos.value.findIndex((p) => p.id === pedidoEditando.value.id)
    if (idx !== -1) {
      pedidos.value[idx] = actualizado
    }
    const numeroPedido = pedidoEditando.value.numero
    pedidoEditando.value = null
    mensajeExito.value = `Datos de entrega del pedido ${numeroPedido} actualizados correctamente.`
  } catch (error) {
    errorEdicionEntrega.value = extraerMensajeError(error, 'No se pudieron actualizar los datos de entrega.')
  } finally {
    guardandoEntrega.value = false
  }
}

async function eliminarPedido(pedido) {
  if (pedido.estado !== 'PENDIENTE') {
    mensajeError.value = 'Solo puedes eliminar pedidos en estado PENDIENTE.'
    return
  }

  ventana.value = {
    mostrar: true,
    tipo: 'error',
    titulo: 'Eliminar Pedido',
    mensaje: `¿Estás seguro de que deseas eliminar el pedido ${pedido.numero}? Esta acción no se puede deshacer.`,
    textoBoton: 'Sí, Eliminar',
    accionPendiente: () => ejecutarEliminacion(pedido)
  }
}

async function ejecutarEliminacion(pedido) {
  eliminandoId.value = pedido.id
  mensajeError.value = ''
  mensajeExito.value = ''

  try {
    await pedidoServicio.eliminar(pedido.id)
    ventana.value = {
      mostrar: true,
      tipo: 'exito',
      titulo: 'Pedido Eliminado',
      mensaje: `El pedido ${pedido.numero} ha sido eliminado exitosamente.`,
      textoBoton: 'Entendido',
      accionPendiente: null
    }
    await cargarPedidos()
  } catch (error) {
    const errorMsg = extraerMensajeError(error, 'Error al eliminar el pedido.')
    ventana.value = {
      mostrar: true,
      tipo: 'error',
      titulo: 'Error al Eliminar',
      mensaje: errorMsg,
      textoBoton: 'Entendido',
      accionPendiente: null
    }
  } finally {
    eliminandoId.value = null
  }
}

async function descargarPdf(pedido) {
  try {
    await pedidoServicio.descargarPreorden(pedido.id, pedido.numero)
  } catch (error) {
    mensajeError.value = extraerMensajeError(error, 'Error al descargar el PDF de la pre-orden.')
  }
}

function abrirWhatsapp(enlace) {
  if (enlace) {
    window.open(enlace, '_blank')
  }
}

function formatoMoneda(valor) {
  if (valor == null || isNaN(valor)) return '0,00'
  return new Intl.NumberFormat('es-VE', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  }).format(valor)
}

function formatearFecha(isoString) {
  if (!isoString) return ''
  try {
    const fecha = new Date(isoString)
    return new Intl.DateTimeFormat('es-VE', {
      dateStyle: 'medium',
      timeStyle: 'short'
    }).format(fecha)
  } catch {
    return isoString
  }
}
</script>

<template>
  <div class="contenedor vista-pedidos">
    <header class="encabezado-pedidos">
      <div>
        <h1>Mis Pedidos</h1>
        <p>Historial y seguimiento de tus pre-ordenes de muebles en Galería de Casa.</p>
      </div>
      <button class="btn btn-outline" :disabled="cargando" @click="cargarPedidos">
        ↻ Actualizar
      </button>
    </header>

    <!-- Ventana Flotante para confirmar eliminación y mostrar resultados -->
    <VentanaFlotante
      :mostrar="ventana.mostrar"
      :tipo="ventana.tipo"
      :titulo="ventana.titulo"
      :mensaje="ventana.mensaje"
      :texto-boton="ventana.textoBoton"
      :cerrar-al-fondo="!ventana.accionPendiente"
      :cerrar-con-escape="true"
      @cerrar="cerrarVentana"
    >
      <template v-if="ventana.accionPendiente" #acciones>
        <div class="acciones-confirmacion">
          <button type="button" class="btn btn-secundario" @click="cerrarVentana">
            Cancelar
          </button>
          <button type="button" class="btn btn-peligro" @click="confirmarVentana">
            {{ ventana.textoBoton }}
          </button>
        </div>
      </template>
    </VentanaFlotante>

    <!-- Modal / Ventana para editar datos de entrega en pedidos PENDIENTE -->
    <VentanaFlotante
      :mostrar="!!pedidoEditando"
      tipo="info"
      :titulo="`Editar Datos de Entrega — ${pedidoEditando?.numero || ''}`"
      mensaje="Solo se pueden modificar los datos de entrega mientras el pedido esté en estado PENDIENTE."
      :cerrar-al-fondo="false"
      :cerrar-con-escape="!guardandoEntrega"
      @cerrar="cancelarEdicionEntrega"
    >
      <form class="formulario-edicion-entrega" @submit.prevent="guardarEdicionEntrega" novalidate>
        <AlertaMensaje
          v-if="errorEdicionEntrega"
          tipo="error"
          :mensaje="errorEdicionEntrega"
          @cerrar="errorEdicionEntrega = ''"
        />
        <div class="grupo-campo">
          <label for="edit-entrega-nombre" class="etiqueta">
            Nombre <span class="requerido">*</span>
          </label>
          <input
            id="edit-entrega-nombre"
            v-model="formularioEntrega.nombre"
            type="text"
            class="campo-texto"
            :class="{ 'con-error': erroresEntrega.nombre }"
            required
          />
          <span v-if="erroresEntrega.nombre" class="texto-error">
            {{ erroresEntrega.nombre }}
          </span>
        </div>

        <div class="grupo-campo">
          <label for="edit-entrega-apellido" class="etiqueta">
            Apellido <span class="requerido">*</span>
          </label>
          <input
            id="edit-entrega-apellido"
            v-model="formularioEntrega.apellido"
            type="text"
            class="campo-texto"
            :class="{ 'con-error': erroresEntrega.apellido }"
            required
          />
          <span v-if="erroresEntrega.apellido" class="texto-error">
            {{ erroresEntrega.apellido }}
          </span>
        </div>

        <div class="grupo-campo">
          <label for="edit-entrega-telefono" class="etiqueta">
            Teléfono <span class="requerido">*</span>
          </label>
          <input
            id="edit-entrega-telefono"
            v-model="formularioEntrega.telefono"
            type="tel"
            class="campo-texto"
            :class="{ 'con-error': erroresEntrega.telefono }"
            required
          />
          <span v-if="erroresEntrega.telefono" class="texto-error">
            {{ erroresEntrega.telefono }}
          </span>
        </div>

        <div class="grupo-campo">
          <label for="edit-entrega-direccion" class="etiqueta">
            Dirección <span class="requerido">*</span>
          </label>
          <textarea
            id="edit-entrega-direccion"
            v-model="formularioEntrega.direccion"
            rows="2"
            maxlength="200"
            class="campo-area"
            :class="{ 'con-error': erroresEntrega.direccion }"
            required
          ></textarea>
          <span v-if="erroresEntrega.direccion" class="texto-error">
            {{ erroresEntrega.direccion }}
          </span>
        </div>
      </form>

      <template #acciones>
        <div class="acciones-confirmacion">
          <button
            type="button"
            class="btn btn-secundario"
            :disabled="guardandoEntrega"
            @click="cancelarEdicionEntrega"
          >
            Cancelar
          </button>
          <button
            type="button"
            class="btn btn-primario"
            :disabled="guardandoEntrega"
            @click="guardarEdicionEntrega"
          >
            {{ guardandoEntrega ? 'Guardando...' : 'Guardar Cambios' }}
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

    <div v-if="cargando" class="cargando">
      Cargando tus pedidos...
    </div>

    <div v-else-if="pedidos.length === 0" class="tarjeta estado-vacio">
      <div class="icono-vacio">📦</div>
      <h2>No tienes pedidos registrados</h2>
      <p>Cuando armes tu pre-orden desde el carrito, podrás darle seguimiento aquí.</p>
      <router-link to="/catalogo" class="btn btn-primario">
        Ir al Catálogo
      </router-link>
    </div>

    <div v-else class="lista-pedidos">
      <article
        v-for="pedido in pedidos"
        :key="pedido.id"
        class="tarjeta tarjeta-pedido"
      >
        <!-- Cabecera de la tarjeta del pedido -->
        <div class="cabecera-pedido">
          <div class="identificacion-pedido">
            <h2 class="numero-pedido">{{ pedido.numero }}</h2>
            <span class="fecha-pedido">{{ formatearFecha(pedido.timestamp) }}</span>
          </div>

          <div class="estado-pedido-contenedor">
            <span
              :class="[
                'insignia-estado',
                `estado-${pedido.estado?.toLowerCase()}`
              ]"
            >
              {{ pedido.estado }}
            </span>
          </div>
        </div>

        <!-- Tabla de ítems del pedido -->
        <div class="contenedor-items-pedido">
          <table class="tabla-items-pedido">
            <thead>
              <tr>
                <th>Código</th>
                <th>Mueble</th>
                <th>Cant.</th>
                <th>Precio Unit.</th>
                <th>Subtotal</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in pedido.items" :key="item.idMueble">
                <td class="codigo-td">{{ item.codigo }}</td>
                <td class="nombre-td">{{ item.nombre }}</td>
                <td class="cant-td">{{ item.cantidad }}</td>
                <td class="precio-td">
                  $ {{ formatoMoneda(item.precioUnitarioUsd) }}
                </td>
                <td class="subtotal-td">
                  <strong>$ {{ formatoMoneda(item.subtotalUsd) }}</strong>
                  <br />
                  <small>Bs. {{ formatoMoneda(item.subtotalBs) }}</small>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- Sección de Entrega y Totales -->
        <div class="detalles-entrega-totales">
          <div class="info-entrega">
            <h4>Datos de Entrega:</h4>
            <p><strong>Destinatario:</strong> {{ pedido.entrega?.nombre }} {{ pedido.entrega?.apellido }}</p>
            <p><strong>Teléfono:</strong> {{ pedido.entrega?.telefono }}</p>
            <p><strong>Dirección:</strong> {{ pedido.entrega?.direccion }}</p>
          </div>

          <div class="bloque-totales">
            <div v-if="pedido.ajusteUsd != null && Number(pedido.ajusteUsd) !== 0" class="fila-ajuste-usd">
              <span>Ajuste USD:</span>
              <strong>
                {{ Number(pedido.ajusteUsd) > 0 ? '+' : '' }}$ {{ formatoMoneda(pedido.ajusteUsd) }}
              </strong>
            </div>
            <div class="fila-total-usd">
              <span>Total USD:</span>
              <strong>$ {{ formatoMoneda(pedido.totalUsd) }}</strong>
            </div>
            <div class="fila-total-bs">
              <span>Total en Bs:</span>
              <strong>Bs. {{ formatoMoneda(pedido.totalBs) }}</strong>
            </div>
            <small class="tasa-congelada">
              Tasa congelada: 1 USD = Bs. {{ formatoMoneda(pedido.tasaBcv) }}
            </small>
          </div>
        </div>

        <!-- Acciones del Pedido -->
        <div class="pie-acciones-pedido">
          <div class="acciones-documento">
            <button
              type="button"
              class="btn btn-outline btn-sm"
              @click="descargarPdf(pedido)"
            >
              📄 Pre-orden PDF
            </button>
            <button
              type="button"
              class="btn btn-whatsapp btn-sm"
              @click="abrirWhatsapp(pedido.enlaceWhatsapp)"
            >
              📱 Enviar a WhatsApp
            </button>
          </div>

          <div v-if="pedido.estado === 'PENDIENTE'" class="acciones-pendiente-cliente">
            <button
              type="button"
              class="btn btn-outline btn-sm"
              :disabled="eliminandoId === pedido.id"
              @click="abrirEdicionEntrega(pedido)"
            >
              ✏️ Editar entrega
            </button>
            <button
              type="button"
              class="btn btn-outline btn-sm btn-peligro-outline"
              :disabled="eliminandoId === pedido.id"
              @click="eliminarPedido(pedido)"
            >
              🗑️ Eliminar Pedido
            </button>
          </div>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.vista-pedidos {
  padding-top: 1.5rem;
  padding-bottom: 3rem;
}

.encabezado-pedidos {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 1.5rem;
  flex-wrap: wrap;
  gap: 1rem;
}

.cargando {
  text-align: center;
  padding: 3rem;
  color: var(--color-texto-secundario);
}

.estado-vacio {
  text-align: center;
  padding: 3.5rem 1.5rem;
  max-width: 500px;
  margin: 2rem auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1rem;
}

.icono-vacio {
  font-size: 3.5rem;
}

.lista-pedidos {
  display: flex;
  flex-direction: column;
  gap: 1.5rem;
}

.tarjeta-pedido {
  padding: 1.5rem;
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.cabecera-pedido {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid var(--color-borde);
  padding-bottom: 0.85rem;
  flex-wrap: wrap;
  gap: 0.5rem;
}

.identificacion-pedido {
  display: flex;
  align-items: baseline;
  gap: 0.85rem;
}

.numero-pedido {
  font-size: 1.35rem;
  color: var(--color-nogal-primario);
  margin-bottom: 0;
}

.fecha-pedido {
  font-size: 0.85rem;
  color: var(--color-texto-mutado);
}

.insignia-estado {
  display: inline-block;
  padding: 0.35rem 0.85rem;
  border-radius: 999px;
  font-size: 0.8rem;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.estado-pendiente {
  background-color: var(--color-estado-pendiente-fondo);
  color: var(--color-estado-pendiente);
  border: 1px solid #FFE082;
}

.estado-aprobado {
  background-color: var(--color-estado-aprobado-fondo);
  color: var(--color-estado-aprobado);
  border: 1px solid #A5D6A7;
}

.estado-rechazado {
  background-color: var(--color-estado-rechazado-fondo);
  color: var(--color-estado-rechazado);
  border: 1px solid #EF9A9A;
}

.contenedor-items-pedido {
  overflow-x: auto;
}

.tabla-items-pedido {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.9rem;
}

.tabla-items-pedido th {
  background-color: var(--color-nogal-fondo);
  color: var(--color-nogal-primario);
  padding: 0.65rem 0.85rem;
  text-align: left;
  font-weight: 600;
}

.tabla-items-pedido td {
  padding: 0.65rem 0.85rem;
  border-bottom: 1px solid var(--color-borde);
}

.codigo-td {
  font-weight: 600;
  color: var(--color-nogal-secundario);
}

.subtotal-td {
  text-align: right;
}

.detalles-entrega-totales {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 1.5rem;
  align-items: flex-start;
  background-color: #FAFAFA;
  padding: 1rem;
  border-radius: var(--radio-control);
}

.info-entrega h4 {
  font-size: 0.9rem;
  margin-bottom: 0.4rem;
  color: var(--color-nogal-primario);
}

.info-entrega p {
  margin-bottom: 0.2rem;
  font-size: 0.85rem;
}

.bloque-totales {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 0.25rem;
}

.fila-ajuste-usd {
  display: flex;
  gap: 0.6rem;
  align-items: baseline;
  font-size: 0.9rem;
  color: var(--color-nogal-secundario);
}

.fila-total-usd {
  display: flex;
  gap: 0.75rem;
  align-items: baseline;
  font-size: 1.15rem;
}

.fila-total-usd strong {
  color: var(--color-nogal-primario);
  font-size: 1.35rem;
}

.fila-total-bs {
  display: flex;
  gap: 0.75rem;
  font-size: 0.95rem;
  color: var(--color-texto-principal);
}

.tasa-congelada {
  font-size: 0.75rem;
  color: var(--color-texto-mutado);
}

.pie-acciones-pedido {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.75rem;
  border-top: 1px solid var(--color-borde);
  padding-top: 0.85rem;
}

.acciones-documento,
.acciones-pendiente-cliente {
  display: flex;
  gap: 0.6rem;
  flex-wrap: wrap;
}

.btn-sm {
  padding: 0.45rem 0.85rem;
  font-size: 0.85rem;
}

.btn-peligro-outline {
  background-color: transparent;
  color: #B71C1C;
  border-color: #E5A9A9;
}

.btn-peligro-outline:hover:not(:disabled) {
  background-color: #FDECEA;
  color: #B71C1C;
  border-color: #C62828;
}

.formulario-edicion-entrega {
  text-align: left;
  margin-top: 0.75rem;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
}

@media (max-width: 768px) {
  .detalles-entrega-totales {
    grid-template-columns: 1fr;
  }

  .bloque-totales {
    align-items: flex-start;
  }
}

.acciones-confirmacion {
  display: flex;
  gap: 0.75rem;
  width: 100%;
}

.acciones-confirmacion .btn {
  flex: 1;
}
</style>
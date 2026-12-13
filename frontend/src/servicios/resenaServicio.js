import api from './api.js'
import { extraerMensajeError } from './cuentaServicio.js'

/**
 * Servicio para el módulo de reseñas de muebles.
 */
export const resenaServicio = {
  /**
   * Consultar las reseñas de un mueble junto con su promedio y total.
   * GET /api/resenas?idMueble={id}
   * @param {string} idMueble
   * @returns {Promise<{idMueble: string, promedioCalificacion: number, totalResenas: number, resenas: Array<{id: string, idMueble: string, idUsuario: string, nombreAutor: string, calificacion: number, comentario: string, fechaCreacion: string, fechaModificacion: string|null}>}>}
   */
  async consultarPorMueble(idMueble) {
    const respuesta = await api.get('/api/resenas', {
      params: { idMueble }
    })
    return respuesta.data
  },

  /**
   * Añadir una nueva reseña para un mueble comprado (solo CLIENTE con pedido aprobado).
   * POST /api/resenas
   * @param {{idMueble: string, calificacion: number, comentario: string}} datos
   * @returns {Promise<{id: string, idMueble: string, idUsuario: string, nombreAutor: string, calificacion: number, comentario: string, fechaCreacion: string, fechaModificacion: string|null}>}
   */
  async anadir(datos) {
    const respuesta = await api.post('/api/resenas', {
      idMueble: datos.idMueble,
      calificacion: datos.calificacion,
      comentario: datos.comentario
    })
    return respuesta.data
  }
}

export { extraerMensajeError }

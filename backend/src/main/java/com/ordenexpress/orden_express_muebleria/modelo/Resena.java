package com.ordenexpress.orden_express_muebleria.modelo;

import java.time.Instant;

/**
 * Entidad guardada en {@code datos/resenas.json}.
 *
 * id                : identificador único (UUID) generado por el servidor.
 * idMueble          : mueble al que pertenece la reseña.
 * idUsuario         : cliente autor de la reseña (obtenido siempre del token JWT).
 * nombreAutor       : nombre completo del cliente al momento de crear la reseña.
 * calificacion      : puntuación entera de 1 a 5.
 * comentario        : texto obligatorio de hasta 500 caracteres.
 * fechaCreacion     : momento de creación.
 * fechaModificacion : momento de última edición; inicia en {@code null}.
 */
public record Resena(
        String id,
        String idMueble,
        String idUsuario,
        String nombreAutor,
        int calificacion,
        String comentario,
        Instant fechaCreacion,
        Instant fechaModificacion) {
}

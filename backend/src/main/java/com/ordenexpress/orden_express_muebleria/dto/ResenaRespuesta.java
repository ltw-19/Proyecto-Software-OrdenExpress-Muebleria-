package com.ordenexpress.orden_express_muebleria.dto;

import com.ordenexpress.orden_express_muebleria.modelo.Resena;

import java.time.Instant;

/**
 * Representación de una reseña devuelta al cliente HTTP.
 */
public record ResenaRespuesta(
        String id,
        String idMueble,
        String idUsuario,
        String nombreAutor,
        int calificacion,
        String comentario,
        Instant fechaCreacion,
        Instant fechaModificacion) {

    /** Convierte una entidad {@link Resena} en su DTO de respuesta. */
    public static ResenaRespuesta desde(Resena resena) {
        return new ResenaRespuesta(
                resena.id(),
                resena.idMueble(),
                resena.idUsuario(),
                resena.nombreAutor(),
                resena.calificacion(),
                resena.comentario(),
                resena.fechaCreacion(),
                resena.fechaModificacion());
    }
}

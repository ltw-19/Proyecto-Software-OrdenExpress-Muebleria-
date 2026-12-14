package com.ordenexpress.orden_express_muebleria.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * Cuerpo de {@code PUT /api/resenas/{id}} (historia "Modificar Reseña").
 */
public record ModificarResenaSolicitud(
        @JsonDeserialize(using = CrearResenaSolicitud.DeserializadorCalificacionEntera.class)
        @NotNull(message = "La calificación es obligatoria.")
        @Min(value = 1, message = "La calificación debe estar entre 1 y 5.")
        @Max(value = 5, message = "La calificación debe estar entre 1 y 5.")
        Integer calificacion,

        @NotBlank(message = "El comentario es obligatorio.")
        @Size(max = 500, message = "El comentario admite máximo 500 caracteres.")
        String comentario) {
}

package com.ordenexpress.orden_express_muebleria.dto;

import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * Cuerpo de {@code POST /api/resenas} (historia "Añadir Reseña").
 */
public record CrearResenaSolicitud(
        @NotBlank(message = "El id del mueble es obligatorio.")
        String idMueble,

        @JsonDeserialize(using = CrearResenaSolicitud.DeserializadorCalificacionEntera.class)
        @NotNull(message = "La calificación es obligatoria.")
        @Min(value = 1, message = "La calificación debe estar entre 1 y 5.")
        @Max(value = 5, message = "La calificación debe estar entre 1 y 5.")
        Integer calificacion,

        @NotBlank(message = "El comentario es obligatorio.")
        @Size(max = 500, message = "El comentario admite máximo 500 caracteres.")
        String comentario) {

    /** Exige que la calificación sea un número entero JSON (rechaza 4.9, "5", 1e1, true). */
    public static class DeserializadorCalificacionEntera extends ValueDeserializer<Integer> {

        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext contexto) {
            if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
                throw new ExcepcionNegocio(
                        HttpStatus.BAD_REQUEST,
                        "La calificación debe ser un número entero entre 1 y 5, sin decimales ni comillas.");
            }
            if (parser.getNumberType() != JsonParser.NumberType.INT) {
                throw new ExcepcionNegocio(
                        HttpStatus.BAD_REQUEST,
                        "La calificación debe estar entre 1 y 5.");
            }
            return parser.getIntValue();
        }
    }
}

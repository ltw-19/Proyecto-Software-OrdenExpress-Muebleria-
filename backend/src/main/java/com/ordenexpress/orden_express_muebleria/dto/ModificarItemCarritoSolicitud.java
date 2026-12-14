package com.ordenexpress.orden_express_muebleria.dto;

import com.ordenexpress.orden_express_muebleria.util.DeserializadorCantidadEntera;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * Cuerpo de PUT /api/carrito/items/{idMueble} (historia "Modificar ítem del Carrito").
 *
 * El dueño del carrito sale del token y el id del mueble viene en la URL.
 */
public record ModificarItemCarritoSolicitud(
        // Formato: solo enteros escritos como número (1.5, "2" o 1e2 → 400).
        // Valor: obligatorio y positivo (null, 0 o -1 → 400), con el mismo tope de unidades.
        @JsonDeserialize(using = DeserializadorCantidadEntera.class)
        @NotNull(message = "La cantidad es obligatoria.")
        @Min(value = 1, message = "La cantidad debe ser al menos 1.")
        @Max(value = 100000, message = "La cantidad admite máximo 100000.")
        Integer cantidad) {
}

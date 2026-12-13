package com.ordenexpress.orden_express_muebleria.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Cuerpo de PUT /api/pedidos/{id} (historia "Editar Pedido").
 *
 * Solo aplica sobre pedidos en estado PENDIENTE y nunca modifica ítems:
 *  - CLIENTE (dueño): envía datos de entrega (nombre, apellido, teléfono, dirección).
 *  - GESTOR: envía ajusteUsd (positivo para recargo/envío o negativo para descuento).
 */
public record EditarPedidoSolicitud(
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.") String nombre,

        @Size(max = 100, message = "El apellido admite máximo 100 caracteres.") String apellido,

        @Pattern(regexp = "^$|^\\+?[0-9]{10,15}$",
                message = "El teléfono debe tener entre 10 y 15 dígitos (puede iniciar con +).")
        String telefono,

        @Size(max = 200, message = "La dirección admite máximo 200 caracteres.") String direccion,

        @Digits(integer = 7, fraction = 2, message = "El ajuste en USD admite máximo 2 decimales y 7 enteros.")
        BigDecimal ajusteUsd) {
}

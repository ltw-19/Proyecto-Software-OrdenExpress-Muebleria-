package com.ordenexpress.orden_express_muebleria.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de PUT /api/cuentas/yo/contrasena (historia "Cambiar Contraseña", Sprint 2).
 *
 * No lleva id: la cuenta sale SIEMPRE del token. La clave actual solo se exige (no se le
 * aplica el rango 8-64) para que cualquier cuenta pueda cambiarla aunque se haya creado
 * con reglas anteriores; la nueva sí debe cumplir el rango. El tope de 72 bytes UTF-8
 * (límite de BCrypt) lo valida CuentaServicio.
 */
public record CambioContrasenaSolicitud(
        @NotBlank(message = "La contraseña actual es obligatoria.") String claveActual,

        @NotBlank(message = "La nueva contraseña es obligatoria.")
        @Size(min = 8, max = 64, message = "La nueva contraseña debe tener entre 8 y 64 caracteres.")
        String claveNueva) {
}

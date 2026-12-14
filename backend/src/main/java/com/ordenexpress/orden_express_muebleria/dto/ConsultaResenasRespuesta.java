package com.ordenexpress.orden_express_muebleria.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Respuesta de {@code GET /api/resenas?idMueble={id}} (historia "Consultar Reseña").
 */
public record ConsultaResenasRespuesta(
        String idMueble,
        BigDecimal promedioCalificacion,
        int totalResenas,
        List<ResenaRespuesta> resenas) {
}

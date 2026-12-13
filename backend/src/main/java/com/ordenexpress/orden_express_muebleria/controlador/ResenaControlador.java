package com.ordenexpress.orden_express_muebleria.controlador;

import com.ordenexpress.orden_express_muebleria.dto.ConsultaResenasRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.CrearResenaSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.ModificarResenaSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.ResenaRespuesta;
import com.ordenexpress.orden_express_muebleria.seguridad.UsuarioAutenticado;
import com.ordenexpress.orden_express_muebleria.servicio.ResenaServicio;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints de Reseñas (Sprint 2): Añadir Reseña y Consultar Reseña.
 */
@RestController
@RequestMapping("/api/resenas")
public class ResenaControlador {

    private final ResenaServicio resenaServicio;

    public ResenaControlador(ResenaServicio resenaServicio) {
        this.resenaServicio = resenaServicio;
    }

    /** POST /api/resenas → 201 con la reseña creada. Solo CLIENTE con compra aprobada. */
    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public ResponseEntity<ResenaRespuesta> anadir(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                                  @Valid @RequestBody CrearResenaSolicitud solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(resenaServicio.anadir(usuario.id(), solicitud));
    }

    /** GET /api/resenas?idMueble={id} → 200 con promedio, total y lista de reseñas. Todos los roles. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTOR', 'CLIENTE')")
    public ConsultaResenasRespuesta consultar(@RequestParam(name = "idMueble", required = false) String idMueble) {
        return resenaServicio.consultarPorMueble(idMueble);
    }

    /** PUT /api/resenas/{id} → 200 con la reseña actualizada. Solo el CLIENTE autor. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public ResenaRespuesta modificar(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                     @PathVariable String id,
                                     @Valid @RequestBody ModificarResenaSolicitud solicitud) {
        return resenaServicio.modificar(usuario.id(), id, solicitud);
    }

    /** DELETE /api/resenas/{id} → 204 sin cuerpo. CLIENTE (solo propias) y ADMIN (cualquiera). */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CLIENTE')")
    public ResponseEntity<Void> eliminar(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                         @PathVariable String id) {
        resenaServicio.eliminar(usuario.id(), usuario.rol(), id);
        return ResponseEntity.noContent().build();
    }
}

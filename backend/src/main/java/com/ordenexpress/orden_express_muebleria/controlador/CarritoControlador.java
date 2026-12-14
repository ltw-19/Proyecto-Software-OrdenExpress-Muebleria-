package com.ordenexpress.orden_express_muebleria.controlador;

import com.ordenexpress.orden_express_muebleria.dto.AgregarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.CarritoRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.ModificarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.seguridad.UsuarioAutenticado;
import com.ordenexpress.orden_express_muebleria.servicio.CarritoServicio;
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
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de Gestionar Carrito: Añadir ítem, Consultar, Modificar ítem y Eliminar ítem. */
@RestController
@RequestMapping("/api/carrito")
public class CarritoControlador {

    private final CarritoServicio carritoServicio;

    public CarritoControlador(CarritoServicio carritoServicio) {
        this.carritoServicio = carritoServicio;
    }

    /**
     * GET /api/carrito → 200 con el carrito del cliente (vacío si aún no añadió nada). Solo CLIENTE.
     * El carrito que se devuelve es SIEMPRE el del token: no hay forma de pedir el de otra persona.
     */
    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public CarritoRespuesta consultar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return carritoServicio.consultar(usuario.id());
    }

    /**
     * POST /api/carrito/items → 201 con el carrito actualizado. Solo CLIENTE.
     * El dueño del carrito sale del token, nunca del cuerpo ni de la URL.
     */
    @PostMapping("/items")
    @PreAuthorize("hasRole('CLIENTE')")
    public ResponseEntity<CarritoRespuesta> agregarItem(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                                        @Valid @RequestBody AgregarItemCarritoSolicitud solicitud) {
        return ResponseEntity.status(HttpStatus.CREATED).body(carritoServicio.agregarItem(usuario.id(), solicitud));
    }

    /**
     * PUT /api/carrito/items/{idMueble} → 200 con el carrito actualizado y totales recalculados.
     * Solo CLIENTE. 409 "Stock insuficiente"; 404 si el mueble o ítem no existe.
     */
    @PutMapping("/items/{idMueble}")
    @PreAuthorize("hasRole('CLIENTE')")
    public CarritoRespuesta modificarItem(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                          @PathVariable String idMueble,
                                          @Valid @RequestBody ModificarItemCarritoSolicitud solicitud) {
        return carritoServicio.modificarItem(usuario.id(), idMueble, solicitud);
    }

    /**
     * DELETE /api/carrito/items/{idMueble} → 200 con el carrito actualizado y sus totales recalculados.
     * Solo CLIENTE. 404 si ese mueble no está en su carrito. El carrito es SIEMPRE el del token.
     */
    @DeleteMapping("/items/{idMueble}")
    @PreAuthorize("hasRole('CLIENTE')")
    public CarritoRespuesta eliminarItem(@AuthenticationPrincipal UsuarioAutenticado usuario,
                                         @PathVariable String idMueble) {
        return carritoServicio.eliminarItem(usuario.id(), idMueble);
    }
}

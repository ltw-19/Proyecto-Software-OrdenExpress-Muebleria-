package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.ConsultaResenasRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.CrearResenaSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.ModificarResenaSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.ResenaRespuesta;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.EstadoPedido;
import com.ordenexpress.orden_express_muebleria.modelo.Pedido;
import com.ordenexpress.orden_express_muebleria.modelo.Resena;
import com.ordenexpress.orden_express_muebleria.modelo.Rol;
import com.ordenexpress.orden_express_muebleria.modelo.Usuario;
import com.ordenexpress.orden_express_muebleria.repositorio.MuebleRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.PedidoRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.ResenaRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.UsuarioRepositorio;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Lógica de negocio para Añadir Reseña y Consultar Reseña (Sprint 2).
 */
@Service
public class ResenaServicio {

    private static final BigDecimal PROMEDIO_VACIO = new BigDecimal("0.0");

    private final ResenaRepositorio resenaRepositorio;
    private final MuebleRepositorio muebleRepositorio;
    private final PedidoRepositorio pedidoRepositorio;
    private final UsuarioRepositorio usuarioRepositorio;

    public ResenaServicio(ResenaRepositorio resenaRepositorio,
                          MuebleRepositorio muebleRepositorio,
                          PedidoRepositorio pedidoRepositorio,
                          UsuarioRepositorio usuarioRepositorio) {
        this.resenaRepositorio = resenaRepositorio;
        this.muebleRepositorio = muebleRepositorio;
        this.pedidoRepositorio = pedidoRepositorio;
        this.usuarioRepositorio = usuarioRepositorio;
    }

    /**
     * Registra una nueva reseña para un mueble. Solo puede hacerlo un CLIENTE que tenga
     * al menos un pedido {@link EstadoPedido#APROBADO} que incluya ese mueble.
     */
    public ResenaRespuesta anadir(String idUsuario, CrearResenaSolicitud solicitud) {
        exigirUsuarioAutenticado(idUsuario);
        if (solicitud == null) {
            throw new ExcepcionNegocio(HttpStatus.BAD_REQUEST, "Los datos de la reseña son obligatorios.");
        }
        String idMuebleLimpio = validarTextoObligatorio(
                solicitud.idMueble(), "El id del mueble es obligatorio.");
        int calificacion = validarCalificacion(solicitud.calificacion());
        String comentarioLimpio = validarComentario(solicitud.comentario());

        muebleRepositorio.buscarPorId(idMuebleLimpio)
                .orElseThrow(() -> new ExcepcionNegocio(
                        HttpStatus.NOT_FOUND, "El mueble indicado no existe."));

        boolean comproMuebleAprobado = pedidoRepositorio.listar().stream()
                .anyMatch(p -> idUsuario.equals(p.idUsuario())
                        && p.estado() == EstadoPedido.APROBADO
                        && contieneMueble(p, idMuebleLimpio));
        if (!comproMuebleAprobado) {
            throw new ExcepcionNegocio(HttpStatus.FORBIDDEN,
                    "Solo puedes reseñar muebles que hayas comprado en un pedido aprobado.");
        }

        Usuario autor = usuarioRepositorio.buscarPorId(idUsuario)
                .orElseThrow(() -> new ExcepcionNegocio(
                        HttpStatus.UNAUTHORIZED, "Tu sesión no es válida o expiró. Ingresa de nuevo."));

        String nombreAutor = (textoSeguro(autor.nombre()) + " " + textoSeguro(autor.apellido())).trim();
        Resena nueva = new Resena(
                UUID.randomUUID().toString(),
                idMuebleLimpio,
                idUsuario,
                nombreAutor,
                calificacion,
                comentarioLimpio,
                Instant.now(),
                null);

        Resena guardada = resenaRepositorio.guardar(nueva);
        return ResenaRespuesta.desde(guardada);
    }

    /**
     * Actualiza la calificación y comentario de una reseña existente.
     * Solo el CLIENTE autor de la reseña puede modificarla; conserva su fecha de creación
     * original y registra {@code fechaModificacion}.
     */
    public ResenaRespuesta modificar(String idUsuario, String idResena, ModificarResenaSolicitud solicitud) {
        exigirUsuarioAutenticado(idUsuario);
        String idLimpio = validarTextoObligatorio(idResena, "El id de la reseña es obligatorio.");
        if (solicitud == null) {
            throw new ExcepcionNegocio(HttpStatus.BAD_REQUEST, "Los datos de la reseña son obligatorios.");
        }
        int calificacion = validarCalificacion(solicitud.calificacion());
        String comentarioLimpio = validarComentario(solicitud.comentario());

        Resena actualizada = resenaRepositorio.actualizar(idLimpio, actual -> {
            if (!idUsuario.equals(actual.idUsuario())) {
                throw new ExcepcionNegocio(HttpStatus.FORBIDDEN,
                        "No tienes permisos para modificar esta reseña.");
            }
            return new Resena(
                    actual.id(),
                    actual.idMueble(),
                    actual.idUsuario(),
                    actual.nombreAutor(),
                    calificacion,
                    comentarioLimpio,
                    actual.fechaCreacion(),
                    Instant.now());
        }).orElseThrow(() -> new ExcepcionNegocio(
                HttpStatus.NOT_FOUND, "La reseña indicada no existe."));

        return ResenaRespuesta.desde(actualizada);
    }

    /**
     * Elimina una reseña existente. El CLIENTE solo puede eliminar sus propias reseñas;
     * el ADMIN puede eliminar cualquiera por moderación; el GESTOR no tiene permisos.
     */
    public void eliminar(String idUsuario, Rol rol, String idResena) {
        exigirUsuarioAutenticado(idUsuario);
        if (rol == null) {
            throw new ExcepcionNegocio(
                    HttpStatus.UNAUTHORIZED, "Tu sesión no es válida o expiró. Ingresa de nuevo.");
        }
        if (rol != Rol.ADMIN && rol != Rol.CLIENTE) {
            throw new ExcepcionNegocio(HttpStatus.FORBIDDEN,
                    "No tienes permisos para eliminar reseñas.");
        }
        String idLimpio = validarTextoObligatorio(idResena, "El id de la reseña es obligatorio.");

        resenaRepositorio.eliminar(idLimpio, resena -> {
            if (rol == Rol.CLIENTE && !idUsuario.equals(resena.idUsuario())) {
                throw new ExcepcionNegocio(HttpStatus.FORBIDDEN,
                        "No tienes permisos para eliminar esta reseña.");
            }
        }).orElseThrow(() -> new ExcepcionNegocio(
                HttpStatus.NOT_FOUND, "La reseña indicada no existe."));
    }

    /**
     * Consulta las reseñas de un mueble ordenadas de más reciente a más antigua,
     * junto con su promedio de calificación y total de reseñas.
     */
    public ConsultaResenasRespuesta consultarPorMueble(String idMueble) {
        if (idMueble == null || idMueble.isBlank()) {
            throw new ExcepcionNegocio(
                    HttpStatus.BAD_REQUEST, "Debes indicar el id del mueble (idMueble).");
        }
        String idMuebleLimpio = idMueble.trim();

        muebleRepositorio.buscarPorId(idMuebleLimpio)
                .orElseThrow(() -> new ExcepcionNegocio(
                        HttpStatus.NOT_FOUND, "El mueble indicado no existe."));

        List<Resena> resenas = new ArrayList<>(resenaRepositorio.listarPorMueble(idMuebleLimpio));
        resenas.sort(Comparator.comparing(
                Resena::fechaCreacion,
                Comparator.nullsLast(Comparator.reverseOrder())));

        int totalResenas = resenas.size();
        BigDecimal promedioCalificacion = calcularPromedio(resenas, totalResenas);
        List<ResenaRespuesta> respuestas = resenas.stream()
                .map(ResenaRespuesta::desde)
                .toList();

        return new ConsultaResenasRespuesta(idMuebleLimpio, promedioCalificacion, totalResenas, respuestas);
    }

    private static BigDecimal calcularPromedio(List<Resena> resenas, int totalResenas) {
        if (totalResenas == 0) {
            return PROMEDIO_VACIO;
        }
        BigDecimal suma = BigDecimal.ZERO;
        for (Resena resena : resenas) {
            suma = suma.add(BigDecimal.valueOf(resena.calificacion()));
        }
        return suma.divide(BigDecimal.valueOf(totalResenas), 1, RoundingMode.HALF_UP);
    }

    private static boolean contieneMueble(Pedido pedido, String idMueble) {
        return pedido.items() != null
                && pedido.items().stream().anyMatch(item -> idMueble.equals(item.idMueble()));
    }

    private static void exigirUsuarioAutenticado(String idUsuario) {
        if (idUsuario == null || idUsuario.isBlank()) {
            throw new ExcepcionNegocio(
                    HttpStatus.UNAUTHORIZED, "Tu sesión no es válida o expiró. Ingresa de nuevo.");
        }
    }

    private static int validarCalificacion(Integer calificacion) {
        if (calificacion == null || calificacion < 1 || calificacion > 5) {
            throw new ExcepcionNegocio(HttpStatus.BAD_REQUEST, "La calificación debe estar entre 1 y 5.");
        }
        return calificacion;
    }

    private static String validarComentario(String comentario) {
        String comentarioLimpio = validarTextoObligatorio(comentario, "El comentario es obligatorio.");
        if (comentarioLimpio.length() > 500) {
            throw new ExcepcionNegocio(HttpStatus.BAD_REQUEST, "El comentario admite máximo 500 caracteres.");
        }
        return comentarioLimpio;
    }

    private static String validarTextoObligatorio(String valor, String mensajeError) {
        if (valor == null || valor.isBlank()) {
            throw new ExcepcionNegocio(HttpStatus.BAD_REQUEST, mensajeError);
        }
        return valor.trim();
    }

    private static String textoSeguro(String valor) {
        return valor == null ? "" : valor.trim();
    }
}

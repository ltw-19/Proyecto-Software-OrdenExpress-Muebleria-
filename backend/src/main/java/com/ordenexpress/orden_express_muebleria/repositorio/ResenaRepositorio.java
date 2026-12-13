package com.ordenexpress.orden_express_muebleria.repositorio;

import com.ordenexpress.orden_express_muebleria.modelo.Resena;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Acceso a {@code resenas.json}. Solo sabe leer y guardar reseñas;
 * las reglas de negocio están en {@code ResenaServicio}.
 */
@Repository
public class ResenaRepositorio {

    private static final String ARCHIVO = "resenas.json";

    private final ServicioArchivoJson archivos;

    public ResenaRepositorio(ServicioArchivoJson archivos) {
        this.archivos = archivos;
    }

    /** Lista todas las reseñas registradas en {@code resenas.json}. */
    public List<Resena> listar() {
        return archivos.leerLista(ARCHIVO, Resena.class);
    }

    /** Lista todas las reseñas pertenecientes a un mueble específico. */
    public List<Resena> listarPorMueble(String idMueble) {
        return listar().stream()
                .filter(r -> idMueble != null && idMueble.equals(r.idMueble()))
                .collect(Collectors.toList());
    }

    /** Busca una reseña por su identificador único. */
    public Optional<Resena> buscarPorId(String id) {
        return listar().stream()
                .filter(r -> id != null && id.equals(r.id()))
                .findFirst();
    }

    /** Agrega una reseña nueva bajo el candado de {@code resenas.json}. */
    public Resena guardar(Resena nueva) {
        return archivos.modificarLista(ARCHIVO, Resena.class, lista -> {
            lista.add(nueva);
            return nueva;
        });
    }

    /**
     * Reemplaza una reseña existente por su versión modificada bajo el candado de {@code resenas.json}.
     * Si {@code cambio} lanza una excepción (por ejemplo, por falta de permisos), el archivo no cambia.
     *
     * @return la reseña actualizada, o vacío si no existe ninguna reseña con ese id.
     */
    public Optional<Resena> actualizar(String id, UnaryOperator<Resena> cambio) {
        return archivos.modificarLista(ARCHIVO, Resena.class, lista -> {
            for (int i = 0; i < lista.size(); i++) {
                if (id != null && id.equals(lista.get(i).id())) {
                    Resena actualizada = cambio.apply(lista.get(i));
                    lista.set(i, actualizada);
                    return Optional.of(actualizada);
                }
            }
            return Optional.empty();
        });
    }

    /**
     * Elimina una reseña de {@code resenas.json} luego de validar permisos bajo el mismo candado.
     * Si {@code validar} lanza una excepción, el archivo no se modifica.
     *
     * @return la reseña eliminada, o vacío si no existe ninguna reseña con ese id.
     */
    public Optional<Resena> eliminar(String id, Consumer<Resena> validar) {
        return archivos.modificarLista(ARCHIVO, Resena.class, lista -> {
            for (int i = 0; i < lista.size(); i++) {
                if (id != null && id.equals(lista.get(i).id())) {
                    Resena encontrada = lista.get(i);
                    validar.accept(encontrada);
                    lista.remove(i);
                    return Optional.of(encontrada);
                }
            }
            return Optional.empty();
        });
    }
}

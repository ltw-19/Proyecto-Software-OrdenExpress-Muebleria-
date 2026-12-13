package com.ordenexpress.orden_express_muebleria.repositorio;

import com.ordenexpress.orden_express_muebleria.modelo.Resena;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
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
}

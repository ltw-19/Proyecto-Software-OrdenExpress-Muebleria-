package com.ordenexpress.orden_express_muebleria.repositorio;

import com.ordenexpress.orden_express_muebleria.modelo.Carrito;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Acceso a carritos.json. Solo sabe leer y guardar carritos; las reglas de negocio están en CarritoServicio. */
@Repository
public class CarritoRepositorio {

    private static final String ARCHIVO = "carritos.json";

    private final ServicioArchivoJson archivos;

    public CarritoRepositorio(ServicioArchivoJson archivos) {
        this.archivos = archivos;
    }

    /** Resultado de intentar añadir un ítem. */
    public record ResultadoAgregar(Estado estado, Carrito carrito) {
        public enum Estado { AGREGADO, YA_EXISTE }
    }

    /**
     * Devuelve el carrito del usuario, o vacío si todavía no tiene uno.
     * Solo LEE el archivo: consultar nunca crea ni modifica carritos.
     */
    public Optional<Carrito> buscarPorUsuario(String idUsuario) {
        return archivos.leerLista(ARCHIVO, Carrito.class).stream()
                .filter(c -> idUsuario.equals(c.idUsuario()))
                .findFirst();
    }

    /**
     * Añade un ítem al carrito del usuario SOLO si ese mueble todavía no está en él.
     * Si el usuario aún no tiene carrito, se le crea uno.
     *
     * La comprobación y el guardado ocurren bajo el mismo candado: si el cliente hace doble clic
     * en "Añadir", solo la primera petición guarda el ítem y la segunda recibe YA_EXISTE.
     *
     * @return AGREGADO con el carrito actualizado, o YA_EXISTE con el carrito sin cambios
     *         (en ese caso el archivo se reescribe con el mismo contenido).
     */
    public ResultadoAgregar agregarItemSiNoExiste(String idUsuario, Carrito.ItemCarrito nuevoItem) {
        return archivos.modificarLista(ARCHIVO, Carrito.class, lista -> {
            int posicion = posicionDe(lista, idUsuario);
            Carrito actual = posicion >= 0 ? lista.get(posicion) : null;

            // Copia limpia de los ítems: sin null (por si alguien editó el JSON a mano).
            List<Carrito.ItemCarrito> items = new ArrayList<>();
            if (actual != null && actual.items() != null) {
                for (Carrito.ItemCarrito item : actual.items()) {
                    if (item != null && item.idMueble() != null) {
                        items.add(item);
                    }
                }
            }

            boolean yaEsta = items.stream().anyMatch(i -> i.idMueble().equals(nuevoItem.idMueble()));
            if (yaEsta) {
                return new ResultadoAgregar(ResultadoAgregar.Estado.YA_EXISTE, actual);
            }

            items.add(nuevoItem);
            Carrito actualizado = new Carrito(idUsuario, items, Instant.now());
            if (posicion >= 0) {
                lista.set(posicion, actualizado);
            } else {
                lista.add(actualizado);
            }
            return new ResultadoAgregar(ResultadoAgregar.Estado.AGREGADO, actualizado);
        });
    }

    /**
     * Quita del carrito del usuario el ítem de ese mueble. Lo usa "Eliminar ítem del Carrito".
     *
     * La búsqueda y el guardado ocurren bajo el mismo candado: si el cliente hace doble clic
     * en "Eliminar", la primera petición quita el ítem y la segunda ya no lo encuentra.
     * El carrito guardado queda limpio: sin ítems null y con items [] (nunca null) si se vacía.
     *
     * @return el carrito actualizado, o vacío si el usuario no tiene carrito o ese mueble no estaba
     *         en él (en ese caso el archivo se reescribe con el mismo contenido).
     */
    public Optional<Carrito> eliminarItem(String idUsuario, String idMueble) {
        return archivos.modificarLista(ARCHIVO, Carrito.class, lista -> {
            int posicion = posicionDe(lista, idUsuario);
            if (posicion < 0 || lista.get(posicion).items() == null) {
                return Optional.<Carrito>empty();
            }

            // Copia limpia sin el mueble a eliminar ni ítems null (por si alguien editó el JSON a mano).
            List<Carrito.ItemCarrito> restantes = new ArrayList<>();
            boolean estaba = false;
            for (Carrito.ItemCarrito item : lista.get(posicion).items()) {
                if (item == null || item.idMueble() == null) {
                    continue;
                }
                if (item.idMueble().equals(idMueble)) {
                    estaba = true;
                } else {
                    restantes.add(item);
                }
            }
            if (!estaba) {
                return Optional.<Carrito>empty();
            }

            Carrito actualizado = new Carrito(idUsuario, restantes, Instant.now());
            lista.set(posicion, actualizado);
            return Optional.of(actualizado);
        });
    }

    /**
     * Actualiza la cantidad de un mueble existente en el carrito del usuario bajo el candado
     * de carritos.json. Lo usa "Modificar ítem del Carrito".
     *
     * Conserva el orden y la fechaAgregado original del ítem y limpia cualquier ítem null dañado.
     *
     * @return el carrito actualizado, o vacío si el usuario no tiene carrito o ese mueble no está en él.
     */
    public Optional<Carrito> modificarCantidadItem(String idUsuario, String idMueble, int nuevaCantidad) {
        return archivos.modificarLista(ARCHIVO, Carrito.class, lista -> {
            int posicion = posicionDe(lista, idUsuario);
            if (posicion < 0 || lista.get(posicion).items() == null) {
                return Optional.<Carrito>empty();
            }

            List<Carrito.ItemCarrito> actualizados = new ArrayList<>();
            boolean encontrado = false;
            for (Carrito.ItemCarrito item : lista.get(posicion).items()) {
                if (item == null || item.idMueble() == null) {
                    continue;
                }
                if (item.idMueble().equals(idMueble)) {
                    encontrado = true;
                    actualizados.add(new Carrito.ItemCarrito(
                            item.idMueble(),
                            nuevaCantidad,
                            item.fechaAgregado() != null ? item.fechaAgregado() : Instant.now()));
                } else {
                    actualizados.add(item);
                }
            }
            if (!encontrado) {
                return Optional.<Carrito>empty();
            }

            Carrito actualizado = new Carrito(idUsuario, actualizados, Instant.now());
            lista.set(posicion, actualizado);
            return Optional.of(actualizado);
        });
    }

    /**
     * Entrega los ítems del carrito del usuario a {@code procesar} y, SOLO si este termina sin error,
     * deja el carrito vacío (items [] y nunca null). Lo usa "Registrar Pedido".
     *
     * Todo ocurre bajo el candado de carritos.json: si el cliente hace doble clic en
     * "Registrar pedido", la segunda petición espera, encuentra el carrito ya vacío y no duplica el pedido.
     * Si {@code procesar} lanza una excepción (stock insuficiente, carrito vacío...), el archivo no se toca.
     *
     * @param procesar recibe una copia de los ítems (sin null) y devuelve el resultado (por ejemplo, el pedido).
     */
    public <R> R procesarItemsYVaciar(String idUsuario, Function<List<Carrito.ItemCarrito>, R> procesar) {
        return archivos.modificarLista(ARCHIVO, Carrito.class, lista -> {
            int posicion = posicionDe(lista, idUsuario);

            List<Carrito.ItemCarrito> items = new ArrayList<>();
            if (posicion >= 0 && lista.get(posicion).items() != null) {
                for (Carrito.ItemCarrito item : lista.get(posicion).items()) {
                    if (item != null && item.idMueble() != null) {
                        items.add(item);
                    }
                }
            }

            R resultado = procesar.apply(List.copyOf(items));

            if (posicion >= 0) {
                lista.set(posicion, new Carrito(idUsuario, new ArrayList<>(), Instant.now()));
            }
            return resultado;
        });
    }

    /**
     * Quita cualquier ítem asociado a {@code idMueble} de todos los carritos guardados en carritos.json.
     * Lo usa "Eliminar Mueble" para no dejar referencias huérfanas tras borrar un mueble del catálogo.
     *
     * Todo ocurre bajo el candado de carritos.json y solo actualiza los carritos que realmente
     * contenían ese mueble (o tenían ítems null dañados).
     */
    public void eliminarMuebleDeCarritos(String idMueble) {
        archivos.modificarLista(ARCHIVO, Carrito.class, lista -> {
            for (int i = 0; i < lista.size(); i++) {
                Carrito carrito = lista.get(i);
                if (carrito == null || carrito.items() == null) {
                    continue;
                }
                List<Carrito.ItemCarrito> restantes = new ArrayList<>();
                boolean modificado = false;
                for (Carrito.ItemCarrito item : carrito.items()) {
                    if (item == null || item.idMueble() == null) {
                        modificado = true;
                        continue;
                    }
                    if (item.idMueble().equals(idMueble)) {
                        modificado = true;
                    } else {
                        restantes.add(item);
                    }
                }
                if (modificado) {
                    lista.set(i, new Carrito(carrito.idUsuario(), restantes, Instant.now()));
                }
            }
            return null;
        });
    }

    private static int posicionDe(List<Carrito> lista, String idUsuario) {
        for (int i = 0; i < lista.size(); i++) {
            if (idUsuario.equals(lista.get(i).idUsuario())) {
                return i;
            }
        }
        return -1;
    }
}

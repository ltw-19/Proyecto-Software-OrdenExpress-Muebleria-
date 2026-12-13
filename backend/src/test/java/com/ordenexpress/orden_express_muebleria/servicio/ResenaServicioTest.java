package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.AgregarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.ConsultaResenasRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.CrearResenaSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.PedidoRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.RegistrarPedidoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.ResenaRespuesta;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.Mueble;
import com.ordenexpress.orden_express_muebleria.modelo.Resena;
import com.ordenexpress.orden_express_muebleria.modelo.Rol;
import com.ordenexpress.orden_express_muebleria.modelo.Usuario;
import com.ordenexpress.orden_express_muebleria.repositorio.CarritoRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.MuebleRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.PedidoRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.ResenaRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.UsuarioRepositorio;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias de Añadir Reseña y Consultar Reseña con archivos JSON reales en carpeta temporal.
 */
class ResenaServicioTest {

    @TempDir
    Path carpeta;

    private MuebleRepositorio muebles;
    private CarritoRepositorio carritos;
    private PedidoRepositorio pedidos;
    private UsuarioRepositorio usuarios;
    private ResenaRepositorio resenas;
    private CarritoServicio carritoServicio;
    private PedidoServicio pedidoServicio;
    private ResenaServicio resenaServicio;

    @BeforeEach
    void preparar() {
        ServicioArchivoJson archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();

        muebles = new MuebleRepositorio(archivos);
        muebles.guardarTodos(List.of(
                new Mueble("m1", "M-001", "Sofá Alba", "Sala", "Sofá de tres puestos",
                        new Mueble.Dimensiones(new BigDecimal("210"), new BigDecimal("82"), new BigDecimal("90")),
                        "Lino beige y nogal", "https://x/a.png", new BigDecimal("480.00"), 10),
                new Mueble("m2", "M-002", "Silla Roble", "Comedor", "Silla clásica",
                        new Mueble.Dimensiones(new BigDecimal("45"), new BigDecimal("90"), new BigDecimal("48")),
                        "Madera de roble", "https://x/b.png", new BigDecimal("50.00"), 10)));

        usuarios = new UsuarioRepositorio(archivos);
        usuarios.guardarTodos(List.of(
                new Usuario("c1", "Ana", "Pérez", "ana@correo.com", "hash1",
                        "04121234567", "Av. Principal", Rol.CLIENTE, Instant.now()),
                new Usuario("c2", "Luis", "Gómez", "luis@correo.com", "hash2",
                        "04141234567", "Calle 5", Rol.CLIENTE, Instant.now())));

        carritos = new CarritoRepositorio(archivos);
        pedidos = new PedidoRepositorio(archivos);
        resenas = new ResenaRepositorio(archivos);
        ConversionMonedaServicio conversion = new ConversionMonedaServicio(new BigDecimal("40.00"));
        carritoServicio = new CarritoServicio(carritos, muebles, conversion);
        pedidoServicio = new PedidoServicio(pedidos, carritos, muebles, conversion,
                new PreordenPdfServicio(), "584120000000");
        resenaServicio = new ResenaServicio(resenas, muebles, pedidos, usuarios);
    }

    private PedidoRespuesta registrarPedido(String idCliente, String idMueble) {
        carritoServicio.agregarItem(idCliente, new AgregarItemCarritoSolicitud(idMueble, 1));
        return pedidoServicio.registrar(idCliente,
                new RegistrarPedidoSolicitud("Ana", "Pérez", "04121234567", "Av. Principal"));
    }

    @Test
    void clienteConPedidoAprobadoPuedeAnadirVariasResenasYSePersisten() {
        PedidoRespuesta pedido = registrarPedido("c1", "m1");
        pedidoServicio.aprobar(pedido.id());

        ResenaRespuesta primera = resenaServicio.anadir("c1",
                new CrearResenaSolicitud("m1", 5, "  Excelente sofá, muy cómodo.  "));
        ResenaRespuesta segunda = resenaServicio.anadir("c1",
                new CrearResenaSolicitud("m1", 4, "Muy buena tela después de un mes."));

        assertNotNull(primera.id());
        assertEquals("m1", primera.idMueble());
        assertEquals("c1", primera.idUsuario());
        assertEquals("Ana Pérez", primera.nombreAutor());
        assertEquals(5, primera.calificacion());
        assertEquals("Excelente sofá, muy cómodo.", primera.comentario());
        assertNotNull(primera.fechaCreacion());
        assertNull(primera.fechaModificacion());

        assertEquals(2, resenas.listarPorMueble("m1").size());
        assertEquals(4, segunda.calificacion());
    }

    @Test
    void anadirYConsultarMuebleInexistenteResponden404() {
        ExcepcionNegocio errorAnadir = assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("no-existe", 5, "Bueno")));
        assertEquals(HttpStatus.NOT_FOUND, errorAnadir.getEstado());

        ExcepcionNegocio errorConsultar = assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.consultarPorMueble("no-existe"));
        assertEquals(HttpStatus.NOT_FOUND, errorConsultar.getEstado());
    }

    @Test
    void anadirSinPedidoAprobadoResponde403() {
        // Sin pedidos
        ExcepcionNegocio sinPedidos = assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 5, "Sin compra")));
        assertEquals(HttpStatus.FORBIDDEN, sinPedidos.getEstado());

        // Pedido PENDIENTE del mismo cliente
        PedidoRespuesta pendiente = registrarPedido("c1", "m1");
        ExcepcionNegocio conPendiente = assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 5, "Aún pendiente")));
        assertEquals(HttpStatus.FORBIDDEN, conPendiente.getEstado());

        // Pedido RECHAZADO del mismo cliente
        pedidoServicio.rechazar(pendiente.id());
        ExcepcionNegocio conRechazado = assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 5, "Rechazado")));
        assertEquals(HttpStatus.FORBIDDEN, conRechazado.getEstado());

        // Pedido APROBADO de otro cliente o de otro mueble
        PedidoRespuesta aprobadoOtroCliente = registrarPedido("c2", "m1");
        pedidoServicio.aprobar(aprobadoOtroCliente.id());
        PedidoRespuesta aprobadoOtroMueble = registrarPedido("c1", "m2");
        pedidoServicio.aprobar(aprobadoOtroMueble.id());

        ExcepcionNegocio otroMueble = assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 5, "Compré otro")));
        assertEquals(HttpStatus.FORBIDDEN, otroMueble.getEstado());
    }

    @Test
    void anadirYConsultarValidanCamposCon400() {
        PedidoRespuesta pedido = registrarPedido("c1", "m1");
        pedidoServicio.aprobar(pedido.id());

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 0, "Mal"))).getEstado());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 6, "Mal"))).getEstado());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 4, "   "))).getEstado());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("c1", new CrearResenaSolicitud("m1", 4, "a".repeat(501)))).getEstado());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.consultarPorMueble("   ")).getEstado());
    }

    @Test
    void consultarMuebleSinResenasDevuelveCeroYListaVacia() {
        ConsultaResenasRespuesta respuesta = resenaServicio.consultarPorMueble("m1");

        assertEquals("m1", respuesta.idMueble());
        assertEquals(new BigDecimal("0.0"), respuesta.promedioCalificacion());
        assertEquals(0, respuesta.totalResenas());
        assertTrue(respuesta.resenas().isEmpty());
    }

    @Test
    void consultarOrdenaMasRecientesPrimeroYCalculaPromedioExacto() {
        Instant t1 = Instant.parse("2026-01-10T10:00:00Z");
        Instant t2 = Instant.parse("2026-01-11T10:00:00Z");
        Instant t3 = Instant.parse("2026-01-12T10:00:00Z");

        resenas.guardar(new Resena("r1", "m1", "c1", "Ana Pérez", 5, "Antigua", t1, null));
        resenas.guardar(new Resena("r2", "m1", "c2", "Luis Gómez", 4, "Más reciente", t3, null));
        resenas.guardar(new Resena("r3", "m1", "c1", "Ana Pérez", 4, "Intermedia", t2, null));
        // Reseña de otro mueble no debe mezclarse
        resenas.guardar(new Resena("r4", "m2", "c1", "Ana Pérez", 1, "Otro mueble", t3, null));

        ConsultaResenasRespuesta respuesta = resenaServicio.consultarPorMueble("m1");

        assertEquals("m1", respuesta.idMueble());
        assertEquals(3, respuesta.totalResenas());
        // (5 + 4 + 4) / 3 = 4.333... -> 4.3
        assertEquals(new BigDecimal("4.3"), respuesta.promedioCalificacion());
        assertEquals(List.of("r2", "r3", "r1"),
                respuesta.resenas().stream().map(ResenaRespuesta::id).toList());
    }

    @Test
    void anadirSinUsuarioValidoResponde401() {
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir(null, new CrearResenaSolicitud("m1", 5, "Bueno"))).getEstado());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ExcepcionNegocio.class,
                () -> resenaServicio.anadir("   ", new CrearResenaSolicitud("m1", 5, "Bueno"))).getEstado());
    }

    @Test
    void anadirConcurrenteNoPierdeNiCorrompeResenas() throws Exception {
        PedidoRespuesta pedido = registrarPedido("c1", "m1");
        pedidoServicio.aprobar(pedido.id());

        int hilos = 20;
        CountDownLatch inicio = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        List<Future<ResenaRespuesta>> futuros = new ArrayList<>();

        try {
            for (int i = 0; i < hilos; i++) {
                final int indice = i;
                futuros.add(pool.submit(() -> {
                    inicio.await(5, TimeUnit.SECONDS);
                    return resenaServicio.anadir("c1",
                            new CrearResenaSolicitud("m1", 5, "Reseña concurrente #" + indice));
                }));
            }
            inicio.countDown();

            for (Future<ResenaRespuesta> futuro : futuros) {
                assertNotNull(futuro.get(10, TimeUnit.SECONDS).id());
            }
        } finally {
            pool.shutdownNow();
        }

        ConsultaResenasRespuesta consulta = resenaServicio.consultarPorMueble("m1");
        assertEquals(hilos, consulta.totalResenas());
        assertEquals(hilos, consulta.resenas().size());
        assertEquals(new BigDecimal("5.0"), consulta.promedioCalificacion());
    }
}

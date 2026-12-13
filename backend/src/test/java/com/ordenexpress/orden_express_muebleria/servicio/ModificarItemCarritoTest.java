package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.AgregarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.CarritoRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.ModificarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.Carrito;
import com.ordenexpress.orden_express_muebleria.modelo.Mueble;
import com.ordenexpress.orden_express_muebleria.repositorio.CarritoRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.MuebleRepositorio;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Historia "Modificar ítem del Carrito", probada con archivos JSON reales en una carpeta temporal.
 * Tasa BCV de prueba: 40.00. Stock de prueba: m1 = 5, m2 = 3.
 */
class ModificarItemCarritoTest {

    @TempDir
    Path carpeta;

    private ServicioArchivoJson archivos;
    private MuebleRepositorio muebles;
    private CarritoServicio servicio;

    @BeforeEach
    void preparar() {
        archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();
        muebles = new MuebleRepositorio(archivos);
        muebles.guardarTodos(List.of(
                new Mueble("m1", "M-001", "Sofá Alba", "Sala", "Sofá", null, "Madera",
                        "https://x/a.png", new BigDecimal("100.00"), 5),
                new Mueble("m2", "M-002", "Silla Roble", "Comedor", "Silla", null, "Roble",
                        "https://x/b.png", new BigDecimal("25.50"), 3)));
        servicio = new CarritoServicio(new CarritoRepositorio(archivos), muebles,
                new ConversionMonedaServicio(new BigDecimal("40.00")));
    }

    @Test
    void modificaCantidadRecalculaTotalesYNoTocaElStock() {
        servicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m1", 2));
        servicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m2", 1));
        Instant fechaOriginal = archivos.leerLista("carritos.json", Carrito.class)
                .get(0).items().get(0).fechaAgregado();

        CarritoRespuesta actualizado = servicio.modificarItem(
                "cliente-1", "m1", new ModificarItemCarritoSolicitud(5));

        assertEquals(2, actualizado.cantidadItems());
        assertEquals(5, actualizado.items().get(0).cantidad());
        assertEquals(new BigDecimal("500.00"), actualizado.items().get(0).subtotalUsd());
        assertEquals(new BigDecimal("20000.00"), actualizado.items().get(0).subtotalBs());
        assertEquals(new BigDecimal("525.50"), actualizado.totalUsd());
        assertEquals(new BigDecimal("21020.00"), actualizado.totalBs());

        // Permite reducir luego la cantidad y conserva fechaAgregado y el stock intacto.
        CarritoRespuesta reducido = servicio.modificarItem(
                "cliente-1", "m1", new ModificarItemCarritoSolicitud(1));
        assertEquals(1, reducido.items().get(0).cantidad());
        assertEquals(new BigDecimal("125.50"), reducido.totalUsd());
        assertEquals(fechaOriginal, archivos.leerLista("carritos.json", Carrito.class)
                .get(0).items().get(0).fechaAgregado());
        assertEquals(5, muebles.buscarPorId("m1").orElseThrow().unidades());
    }

    @Test
    void rechazaStockInsuficienteCon409YNoModificaElCarrito() {
        servicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m1", 2));

        ExcepcionNegocio error = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-1", "m1", new ModificarItemCarritoSolicitud(6)));

        assertEquals(HttpStatus.CONFLICT, error.getEstado());
        assertEquals("Stock insuficiente", error.getMessage());
        assertEquals(2, servicio.consultar("cliente-1").items().get(0).cantidad());
    }

    @Test
    void responde404SiElMuebleOElItemNoExistenYNoCreaCarrito() {
        ExcepcionNegocio sinMueble = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-1", "no-existe", new ModificarItemCarritoSolicitud(1)));
        assertEquals(HttpStatus.NOT_FOUND, sinMueble.getEstado());

        ExcepcionNegocio sinCarrito = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-nuevo", "m1", new ModificarItemCarritoSolicitud(1)));
        assertEquals(HttpStatus.NOT_FOUND, sinCarrito.getEstado());
        assertEquals(0, archivos.leerLista("carritos.json", Carrito.class).size());

        servicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m1", 1));
        ExcepcionNegocio noEnCarrito = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-1", "m2", new ModificarItemCarritoSolicitud(2)));
        assertEquals(HttpStatus.NOT_FOUND, noEnCarrito.getEstado());
        assertEquals("Este mueble no está en tu carrito.", noEnCarrito.getMessage());
    }

    @Test
    void soloModificaElCarritoDelUsuarioDelToken() {
        servicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m1", 1));
        servicio.agregarItem("cliente-2", new AgregarItemCarritoSolicitud("m1", 2));

        servicio.modificarItem("cliente-1", "m1", new ModificarItemCarritoSolicitud(4));

        assertEquals(4, servicio.consultar("cliente-1").items().get(0).cantidad());
        assertEquals(2, servicio.consultar("cliente-2").items().get(0).cantidad());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -50, 100001})
    void rechazaCantidadFueraDeRangoCon400(int cantidad) {
        ExcepcionNegocio error = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-1", "m1", new ModificarItemCarritoSolicitud(cantidad)));
        assertEquals(HttpStatus.BAD_REQUEST, error.getEstado());
    }

    @Test
    void rechazaCantidadNulaOIdMuebleVacioCon400() {
        ExcepcionNegocio cantNula = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-1", "m1", new ModificarItemCarritoSolicitud(null)));
        assertEquals(HttpStatus.BAD_REQUEST, cantNula.getEstado());

        ExcepcionNegocio idVacio = assertThrows(ExcepcionNegocio.class,
                () -> servicio.modificarItem("cliente-1", "  ", new ModificarItemCarritoSolicitud(1)));
        assertEquals(HttpStatus.BAD_REQUEST, idVacio.getEstado());
    }
}

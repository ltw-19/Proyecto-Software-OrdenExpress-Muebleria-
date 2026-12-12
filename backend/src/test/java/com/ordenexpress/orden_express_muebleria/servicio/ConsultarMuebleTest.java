package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.MuebleRespuesta;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.Mueble;
import com.ordenexpress.orden_express_muebleria.repositorio.CarritoRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.MuebleRepositorio;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Consultar Mueble (catálogo y detalle por ID), con archivos JSON reales en una carpeta temporal.
 */
class ConsultarMuebleTest {

    @TempDir
    Path carpeta;

    private MuebleServicio muebleServicio;

    @BeforeEach
    void preparar() {
        ServicioArchivoJson archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();
        MuebleRepositorio muebles = new MuebleRepositorio(archivos);
        muebles.guardarTodos(List.of(
                new Mueble("m1", "M-001", "Sofá Alba", "Sala", "Sofá de tres puestos",
                        new Mueble.Dimensiones(new BigDecimal("210"), new BigDecimal("82"), new BigDecimal("90")),
                        "Lino beige y nogal",
                        "https://x/a.png", new BigDecimal("480.00"), 5),
                new Mueble("m2", "M-002", "Silla Roble", "Comedor", "Silla clásica",
                        new Mueble.Dimensiones(new BigDecimal("45"), new BigDecimal("90"), new BigDecimal("48")),
                        "Madera de roble",
                        "https://x/b.png", new BigDecimal("50.00"), 0)));
        ConversionMonedaServicio conversion = new ConversionMonedaServicio(new BigDecimal("40.00"));
        muebleServicio = new MuebleServicio(muebles, new CarritoRepositorio(archivos), conversion);
    }

    @Test
    void adminYGestorVenStockYPrecioBimonetarioEnElDetalle() {
        MuebleRespuesta detalle = muebleServicio.consultarDetalle("m1", true);

        assertEquals("m1", detalle.id());
        assertEquals("M-001", detalle.codigo());
        assertEquals("Sofá Alba", detalle.nombre());
        assertEquals(new BigDecimal("480.00"), detalle.precioUsd());
        assertEquals(new BigDecimal("19200.00"), detalle.precioBs());
        assertTrue(detalle.disponible());
        assertEquals(5, detalle.unidades());
    }

    @Test
    void clienteNuncaRecibeLaCifraNumericaDeUnidades() {
        MuebleRespuesta disponible = muebleServicio.consultarDetalle("m1", false);
        assertTrue(disponible.disponible());
        assertNull(disponible.unidades());

        MuebleRespuesta agotado = muebleServicio.consultarDetalle("m2", false);
        assertFalse(agotado.disponible());
        assertNull(agotado.unidades());
    }

    @Test
    void consultarDetalleInexistenteOVacioResponde404() {
        ExcepcionNegocio noExiste = assertThrows(ExcepcionNegocio.class,
                () -> muebleServicio.consultarDetalle("id-inexistente", false));
        assertEquals(HttpStatus.NOT_FOUND, noExiste.getEstado());
        assertEquals("El mueble no existe.", noExiste.getMessage());

        ExcepcionNegocio vacio = assertThrows(ExcepcionNegocio.class,
                () -> muebleServicio.consultarDetalle("   ", true));
        assertEquals(HttpStatus.NOT_FOUND, vacio.getEstado());
    }
}

package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.AgregarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.MuebleRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.MuebleSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.PedidoRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.RegistrarPedidoSolicitud;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionAlmacenamiento;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.Mueble;
import com.ordenexpress.orden_express_muebleria.modelo.Rol;
import com.ordenexpress.orden_express_muebleria.repositorio.CarritoRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.MuebleRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.PedidoRepositorio;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Editar Mueble y Eliminar Mueble con archivos JSON reales en una carpeta temporal.
 * (Los permisos por rol se aplican con @PreAuthorize en MuebleControlador.)
 */
class EditarEliminarMuebleTest {

    @TempDir
    Path carpeta;

    private ServicioArchivoJson archivos;
    private MuebleRepositorio muebles;
    private CarritoRepositorio carritos;
    private ConversionMonedaServicio conversion;
    private MuebleServicio muebleServicio;
    private CarritoServicio carritoServicio;
    private PedidoServicio pedidoServicio;

    @BeforeEach
    void preparar() {
        archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();
        muebles = new MuebleRepositorio(archivos);
        muebles.guardarTodos(List.of(
                new Mueble("m1", "M-001", "Sofá Alba", "Sala", "Sofá de tres puestos",
                        new Mueble.Dimensiones(new BigDecimal("210"), new BigDecimal("82"), new BigDecimal("90")),
                        "Lino beige y nogal",
                        "https://x/a.png", new BigDecimal("480.00"), 5),
                new Mueble("m2", "M-002", "Silla Roble", "Comedor", "Silla clásica",
                        new Mueble.Dimensiones(new BigDecimal("45"), new BigDecimal("90"), new BigDecimal("48")),
                        "Madera de roble",
                        "https://x/b.png", new BigDecimal("50.00"), 3)));
        conversion = new ConversionMonedaServicio(new BigDecimal("40.00"));
        carritos = new CarritoRepositorio(archivos);
        muebleServicio = new MuebleServicio(muebles, carritos, conversion);
        carritoServicio = new CarritoServicio(carritos, muebles, conversion);
        pedidoServicio = new PedidoServicio(new PedidoRepositorio(archivos), carritos, muebles, conversion,
                new PreordenPdfServicio(), "584120000000");
    }

    @Test
    void editarActualizaCamposYConservaIdYCodigoYRecalculaBolivares() {
        MuebleSolicitud solicitud = new MuebleSolicitud(
                "  Sofá Alba Premium  ",
                "  Sala Moderna  ",
                "  Tapizado renovado en lino importado  ",
                new MuebleSolicitud.DimensionesSolicitud(
                        new BigDecimal("215.5"), new BigDecimal("85"), new BigDecimal("92")),
                "  Madera de roble y lino  ",
                "  https://x/a-nuevo.png  ",
                new BigDecimal("525.555"),
                0);

        MuebleRespuesta editado = muebleServicio.editar("m1", solicitud);

        assertEquals("m1", editado.id());
        assertEquals("M-001", editado.codigo());
        assertEquals("Sofá Alba Premium", editado.nombre());
        assertEquals("Sala Moderna", editado.categoria());
        assertEquals("Tapizado renovado en lino importado", editado.descripcion());
        assertEquals(new BigDecimal("215.5"), editado.dimensiones().ancho());
        assertEquals("Madera de roble y lino", editado.material());
        assertEquals("https://x/a-nuevo.png", editado.urlFoto());
        assertEquals(new BigDecimal("525.56"), editado.precioUsd());
        assertEquals(new BigDecimal("21022.40"), editado.precioBs());
        assertFalse(editado.disponible());
        assertEquals(0, editado.unidades());

        MuebleRespuesta persistido = muebleServicio.consultarDetalle("m1", true);
        assertEquals("M-001", persistido.codigo());
        assertEquals("Sofá Alba Premium", persistido.nombre());
        assertEquals(new BigDecimal("525.56"), persistido.precioUsd());
    }

    @Test
    void editarNoAlteraPreciosCongeladosDePedidosYaRegistrados() {
        carritoServicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m1", 2));
        PedidoRespuesta pedido = pedidoServicio.registrar("cliente-1",
                new RegistrarPedidoSolicitud("Ana", "Pérez", "04121234567", "Av. Principal"));

        MuebleSolicitud cambioPrecio = new MuebleSolicitud(
                "Sofá Alba", "Sala", "Sofá actualizado",
                new MuebleSolicitud.DimensionesSolicitud(
                        new BigDecimal("210"), new BigDecimal("82"), new BigDecimal("90")),
                "Lino beige", "https://x/a.png", new BigDecimal("600.00"), 10);
        muebleServicio.editar("m1", cambioPrecio);

        PedidoRespuesta pedidoConsultado = pedidoServicio.consultarDetalle("cliente-1", Rol.CLIENTE, pedido.id());
        assertEquals(new BigDecimal("960.00"), pedidoConsultado.totalUsd());
        assertEquals(new BigDecimal("38400.00"), pedidoConsultado.totalBs());
        assertEquals(new BigDecimal("480.00"), pedidoConsultado.items().get(0).precioUnitarioUsd());
    }

    @Test
    void editarMuebleInexistenteOVacioResponde404() {
        MuebleSolicitud solicitud = new MuebleSolicitud(
                "Sofá", "Sala", "Descripción",
                new MuebleSolicitud.DimensionesSolicitud(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN),
                "Madera", "https://x/a.png", new BigDecimal("100.00"), 1);

        ExcepcionNegocio noExiste = assertThrows(ExcepcionNegocio.class,
                () -> muebleServicio.editar("id-inexistente", solicitud));
        assertEquals(HttpStatus.NOT_FOUND, noExiste.getEstado());

        ExcepcionNegocio vacio = assertThrows(ExcepcionNegocio.class,
                () -> muebleServicio.editar("   ", solicitud));
        assertEquals(HttpStatus.NOT_FOUND, vacio.getEstado());
    }

    @Test
    void eliminarBorraMuebleYLimpiaCarritosSinTocarPedidosHistoricos() {
        carritoServicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m1", 1));
        carritoServicio.agregarItem("cliente-1", new AgregarItemCarritoSolicitud("m2", 2));
        carritoServicio.agregarItem("cliente-2", new AgregarItemCarritoSolicitud("m1", 3));

        carritoServicio.agregarItem("cliente-3", new AgregarItemCarritoSolicitud("m1", 1));
        PedidoRespuesta pedidoHistorico = pedidoServicio.registrar("cliente-3",
                new RegistrarPedidoSolicitud("Luis", "Gómez", "04141234567", "Calle 5"));

        muebleServicio.eliminar("m1");

        assertTrue(muebles.buscarPorId("m1").isEmpty());
        assertTrue(muebles.buscarPorId("m2").isPresent());

        var carritoCliente1 = carritos.buscarPorUsuario("cliente-1").orElseThrow();
        assertEquals(1, carritoCliente1.items().size());
        assertEquals("m2", carritoCliente1.items().get(0).idMueble());

        var carritoCliente2 = carritos.buscarPorUsuario("cliente-2").orElseThrow();
        assertTrue(carritoCliente2.items().isEmpty());

        PedidoRespuesta pedidoConsultado = pedidoServicio.consultarDetalle("cliente-3", Rol.CLIENTE, pedidoHistorico.id());
        assertEquals("m1", pedidoConsultado.items().get(0).idMueble());
        assertEquals(new BigDecimal("480.00"), pedidoConsultado.totalUsd());
    }

    @Test
    void eliminarMuebleInexistenteOVacioResponde404() {
        ExcepcionNegocio noExiste = assertThrows(ExcepcionNegocio.class,
                () -> muebleServicio.eliminar("id-inexistente"));
        assertEquals(HttpStatus.NOT_FOUND, noExiste.getEstado());

        ExcepcionNegocio vacio = assertThrows(ExcepcionNegocio.class,
                () -> muebleServicio.eliminar("  "));
        assertEquals(HttpStatus.NOT_FOUND, vacio.getEstado());
    }

    @Test
    void eliminarCompensaSiFallaLimpiezaDeCarritos() {
        CarritoRepositorio carritosConFalla = new CarritoRepositorio(archivos) {
            @Override
            public void eliminarMuebleDeCarritos(String idMueble) {
                throw new ExcepcionAlmacenamiento("Falla simulada en carritos.json", new RuntimeException("IO"));
            }
        };
        MuebleServicio servicioConFalla = new MuebleServicio(muebles, carritosConFalla, conversion);

        assertThrows(ExcepcionAlmacenamiento.class, () -> servicioConFalla.eliminar("m1"));
        assertTrue(muebles.buscarPorId("m1").isPresent());
        assertEquals(2, muebles.listar().size());
    }
}

package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.AgregarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.EditarPedidoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.PedidoRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.RegistrarPedidoSolicitud;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.EstadoPedido;
import com.ordenexpress.orden_express_muebleria.modelo.Mueble;
import com.ordenexpress.orden_express_muebleria.modelo.Pedido;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Historia "Editar Pedido" (CLIENTE y GESTOR), probada con archivos JSON reales en carpeta temporal.
 * Tasa congelada de prueba: 40.00 Bs./USD.
 */
class EditarPedidoTest {

    @TempDir
    Path carpeta;

    private ServicioArchivoJson archivos;
    private CarritoServicio carritoServicio;
    private PedidoServicio pedidoServicio;

    private static final RegistrarPedidoSolicitud ENTREGA_INICIAL =
            new RegistrarPedidoSolicitud("Ana", "Pérez", "04121234567", "Av. Principal, Caracas");

    @BeforeEach
    void preparar() {
        archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();
        MuebleRepositorio muebles = new MuebleRepositorio(archivos);
        muebles.guardarTodos(List.of(
                new Mueble("m1", "M-001", "Sofá Alba", "Sala", "Sofá", null, "Madera",
                        "https://x/a.png", new BigDecimal("100.00"), 5),
                new Mueble("m2", "M-002", "Silla Roble", "Comedor", "Silla", null, "Roble",
                        "https://x/b.png", new BigDecimal("50.00"), 5)));
        ConversionMonedaServicio conversion = new ConversionMonedaServicio(new BigDecimal("40.00"));
        CarritoRepositorio carritos = new CarritoRepositorio(archivos);
        carritoServicio = new CarritoServicio(carritos, muebles, conversion);
        pedidoServicio = new PedidoServicio(new PedidoRepositorio(archivos), carritos, muebles, conversion,
                new PreordenPdfServicio(), "584120000000");
    }

    private PedidoRespuesta registrarPedidoBase(String cliente) {
        carritoServicio.agregarItem(cliente, new AgregarItemCarritoSolicitud("m1", 1));
        carritoServicio.agregarItem(cliente, new AgregarItemCarritoSolicitud("m2", 1));
        return pedidoServicio.registrar(cliente, ENTREGA_INICIAL);
    }

    @Test
    void clienteEditaEntregaEnPendienteConservaItemsYAjusteYRegeneraWhatsapp() {
        PedidoRespuesta pedido = registrarPedidoBase("cliente-1");
        pedidoServicio.editar("gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("15.00")));

        PedidoRespuesta actualizado = pedidoServicio.editar("cliente-1", Rol.CLIENTE, pedido.id(),
                new EditarPedidoSolicitud("  María  ", "  Gómez  ", " +584141112233 ", "  Calle Nueva 42  ", null));

        assertEquals("María", actualizado.entrega().nombre());
        assertEquals("Gómez", actualizado.entrega().apellido());
        assertEquals("+584141112233", actualizado.entrega().telefono());
        assertEquals("Calle Nueva 42", actualizado.entrega().direccion());
        assertEquals(2, actualizado.items().size());
        assertEquals(new BigDecimal("15.00"), actualizado.ajusteUsd());
        assertEquals(new BigDecimal("165.00"), actualizado.totalUsd());
        assertEquals(new BigDecimal("6600.00"), actualizado.totalBs());
        assertTrue(actualizado.enlaceWhatsapp().contains("Mar%C3%ADa"));
        assertTrue(actualizado.enlaceWhatsapp().contains("Calle%20Nueva%2042"));
    }

    @Test
    void gestorAplicaAjustePositivoYNegativoRecalculaTotalesYActualizaPdf() {
        PedidoRespuesta pedido = registrarPedidoBase("cliente-1");
        assertEquals(new BigDecimal("0.00"), pedido.ajusteUsd());

        PedidoRespuesta conRecargo = pedidoServicio.editar("gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("25.50")));
        assertEquals(new BigDecimal("25.50"), conRecargo.ajusteUsd());
        assertEquals(new BigDecimal("175.50"), conRecargo.totalUsd());
        assertEquals(new BigDecimal("7020.00"), conRecargo.totalBs());
        assertTrue(conRecargo.enlaceWhatsapp().contains("Ajuste%20USD"));

        // Un segundo ajuste siempre parte de la suma de subtotales (150.00), no del total anterior.
        PedidoRespuesta conDescuento = pedidoServicio.editar("gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("-30.00")));
        assertEquals(new BigDecimal("-30.00"), conDescuento.ajusteUsd());
        assertEquals(new BigDecimal("120.00"), conDescuento.totalUsd());
        assertEquals(new BigDecimal("4800.00"), conDescuento.totalBs());
        assertEquals(ENTREGA_INICIAL.direccion(), conDescuento.entrega().direccion());

        byte[] pdf = pedidoServicio.generarPreorden("cliente-1", pedido.id()).contenido();
        assertTrue(new String(pdf, 0, 5).startsWith("%PDF"));
    }

    @Test
    void rechazaCon409SiNoEstaPendiente() {
        PedidoRespuesta aprobado = registrarPedidoBase("cliente-1");
        pedidoServicio.aprobar(aprobado.id());

        ExcepcionNegocio errCliente = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "cliente-1", Rol.CLIENTE, aprobado.id(),
                new EditarPedidoSolicitud("Ana", "Pérez", "04121234567", "Otra", null)));
        assertEquals(HttpStatus.CONFLICT, errCliente.getEstado());

        ExcepcionNegocio errGestor = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, aprobado.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("10.00"))));
        assertEquals(HttpStatus.CONFLICT, errGestor.getEstado());

        PedidoRespuesta rechazado = registrarPedidoBase("cliente-1");
        pedidoServicio.rechazar(rechazado.id());
        ExcepcionNegocio errRechazado = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, rechazado.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("5.00"))));
        assertEquals(HttpStatus.CONFLICT, errRechazado.getEstado());
    }

    @Test
    void rechazaPermisosInvalidosYClienteIntentandoEnviarAjuste() {
        PedidoRespuesta pedido = registrarPedidoBase("cliente-1");

        ExcepcionNegocio ajeno = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "cliente-2", Rol.CLIENTE, pedido.id(),
                new EditarPedidoSolicitud("Otro", "Cliente", "04121234567", "Dirección", null)));
        assertEquals(HttpStatus.FORBIDDEN, ajeno.getEstado());

        ExcepcionNegocio clienteConAjuste = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "cliente-1", Rol.CLIENTE, pedido.id(),
                new EditarPedidoSolicitud("Ana", "Pérez", "04121234567", "Dirección", new BigDecimal("-50.00"))));
        assertEquals(HttpStatus.FORBIDDEN, clienteConAjuste.getEstado());

        ExcepcionNegocio admin = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "admin-1", Rol.ADMIN, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, BigDecimal.TEN)));
        assertEquals(HttpStatus.FORBIDDEN, admin.getEstado());
    }

    @Test
    void rechazaTotalMenorOIgualACeroYAjusteInvalidoCon400() {
        PedidoRespuesta pedido = registrarPedidoBase("cliente-1");

        ExcepcionNegocio totalCero = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("-150.00"))));
        assertEquals(HttpStatus.BAD_REQUEST, totalCero.getEstado());

        ExcepcionNegocio totalNegativo = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("-200.00"))));
        assertEquals(HttpStatus.BAD_REQUEST, totalNegativo.getEstado());

        ExcepcionNegocio ajusteNulo = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, null)));
        assertEquals(HttpStatus.BAD_REQUEST, ajusteNulo.getEstado());

        ExcepcionNegocio tresDecimales = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, pedido.id(),
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("10.125"))));
        assertEquals(HttpStatus.BAD_REQUEST, tresDecimales.getEstado());

        ExcepcionNegocio entregaInvalida = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "cliente-1", Rol.CLIENTE, pedido.id(),
                new EditarPedidoSolicitud("  ", "Pérez", "04121234567", "Av. 1", null)));
        assertEquals(HttpStatus.BAD_REQUEST, entregaInvalida.getEstado());
    }

    @Test
    void pedidoInexistenteResponde404YCompatibilidadConPedidosSinAjusteEnJson() throws Exception {
        ExcepcionNegocio noExiste = assertThrows(ExcepcionNegocio.class, () -> pedidoServicio.editar(
                "gestor-1", Rol.GESTOR, "no-existe",
                new EditarPedidoSolicitud(null, null, null, null, BigDecimal.TEN)));
        assertEquals(HttpStatus.NOT_FOUND, noExiste.getEstado());

        // Simula un nodo heredado en pedidos.json sin el campo ajusteUsd.
        Files.writeString(carpeta.resolve("pedidos.json"), """
                [ {
                  "id" : "legacy-1",
                  "numero" : "OE-0099",
                  "idUsuario" : "cliente-1",
                  "items" : [ {
                    "idMueble" : "m1",
                    "codigo" : "M-001",
                    "nombre" : "Sofá Alba",
                    "cantidad" : 1,
                    "precioUnitarioUsd" : 100.00,
                    "precioUnitarioBs" : 4000.00,
                    "subtotalUsd" : 100.00,
                    "subtotalBs" : 4000.00
                  } ],
                  "tasaBcv" : 40.00,
                  "totalUsd" : 100.00,
                  "totalBs" : 4000.00,
                  "entrega" : {
                    "nombre" : "Ana",
                    "apellido" : "Pérez",
                    "telefono" : "04121234567",
                    "direccion" : "Av. 1"
                  },
                  "estado" : "PENDIENTE",
                  "timestamp" : "2026-11-12T00:25:31Z"
                } ]
                """);

        PedidoRespuesta leido = pedidoServicio.consultarDetalle("cliente-1", Rol.CLIENTE, "legacy-1");
        assertEquals(new BigDecimal("0.00"), leido.ajusteUsd());

        PedidoRespuesta editado = pedidoServicio.editar("gestor-1", Rol.GESTOR, "legacy-1",
                new EditarPedidoSolicitud(null, null, null, null, new BigDecimal("10.00")));
        assertEquals(new BigDecimal("110.00"), editado.totalUsd());
        assertEquals(new BigDecimal("4400.00"), editado.totalBs());
        assertEquals(EstadoPedido.PENDIENTE, archivos.leerLista("pedidos.json", Pedido.class).get(0).estado());
    }
}

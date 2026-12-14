package com.ordenexpress.orden_express_muebleria.controlador;

import com.ordenexpress.orden_express_muebleria.dto.AgregarItemCarritoSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.PedidoRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.RegistrarPedidoSolicitud;
import com.ordenexpress.orden_express_muebleria.modelo.Mueble;
import com.ordenexpress.orden_express_muebleria.modelo.Rol;
import com.ordenexpress.orden_express_muebleria.modelo.Usuario;
import com.ordenexpress.orden_express_muebleria.repositorio.MuebleRepositorio;
import com.ordenexpress.orden_express_muebleria.repositorio.UsuarioRepositorio;
import com.ordenexpress.orden_express_muebleria.seguridad.ServicioJwt;
import com.ordenexpress.orden_express_muebleria.servicio.CarritoServicio;
import com.ordenexpress.orden_express_muebleria.servicio.PedidoServicio;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas HTTP de seguridad, deserialización, @Valid y ManejadorGlobalExcepciones
 * para Modificar Ítem Carrito (PUT /api/carrito/items/{idMueble}) y Editar Pedido (PUT /api/pedidos/{id}).
 */
@SpringBootTest
class CarritoPedidoControladorTest {

    @TempDir
    static Path carpetaTemporal;

    @DynamicPropertySource
    static void configurarDirectorio(DynamicPropertyRegistry registry) {
        registry.add("app.datos.directorio", () -> carpetaTemporal.toString());
    }

    @Autowired
    private WebApplicationContext contextoWeb;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter filtroSeguridad;

    @Autowired
    private UsuarioRepositorio usuarioRepositorio;

    @Autowired
    private MuebleRepositorio muebleRepositorio;

    @Autowired
    private CarritoServicio carritoServicio;

    @Autowired
    private PedidoServicio pedidoServicio;

    @Autowired
    private ServicioJwt servicioJwt;

    @Autowired
    private ServicioArchivoJson servicioArchivoJson;

    @Autowired
    private PasswordEncoder codificador;

    private MockMvc mockMvc;
    private String tokenCliente;
    private String tokenGestor;
    private String tokenAdmin;

    @BeforeEach
    void preparar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contextoWeb)
                .addFilters(filtroSeguridad)
                .build();

        servicioArchivoJson.escribirLista("carritos.json", List.of());
        servicioArchivoJson.escribirLista("pedidos.json", List.of());

        usuarioRepositorio.guardarTodos(List.of(
                new Usuario("u-cliente", "Ana", "Cliente", "cliente@test.com",
                        codificador.encode("Clave123*"), "04121234567", "Caracas", Rol.CLIENTE, Instant.now()),
                new Usuario("u-gestor", "Luis", "Gestor", "gestor@test.com",
                        codificador.encode("Clave123*"), "04141234567", "Caracas", Rol.GESTOR, Instant.now()),
                new Usuario("u-admin", "Admin", "Prueba", "admin@test.com",
                        codificador.encode("Clave123*"), "04161234567", "Caracas", Rol.ADMIN, Instant.now())));

        muebleRepositorio.guardarTodos(List.of(
                new Mueble("m-1", "M-001", "Sofá Alba", "Sala", "Sofá",
                        new Mueble.Dimensiones(new BigDecimal("200"), new BigDecimal("85"), new BigDecimal("90")),
                        "Lino", "https://x/a.png", new BigDecimal("100.00"), 4)));

        tokenCliente = servicioJwt.generarToken(usuarioRepositorio.buscarPorId("u-cliente").orElseThrow());
        tokenGestor = servicioJwt.generarToken(usuarioRepositorio.buscarPorId("u-gestor").orElseThrow());
        tokenAdmin = servicioJwt.generarToken(usuarioRepositorio.buscarPorId("u-admin").orElseThrow());
    }

    @Test
    void modificarItemCarritoValidaPermisosDeserializacionYStockPorHttp() throws Exception {
        carritoServicio.agregarItem("u-cliente", new AgregarItemCarritoSolicitud("m-1", 1));

        // Sin token -> 401
        mockMvc.perform(put("/api/carrito/items/m-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\": 2}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").isString());

        // Rol distinto de CLIENTE -> 403
        mockMvc.perform(put("/api/carrito/items/m-1")
                        .header("Authorization", "Bearer " + tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\": 2}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").isString());

        // Decimal o cadena en cantidad -> 400 desde DeserializadorCantidadEntera
        mockMvc.perform(put("/api/carrito/items/m-1")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\": 1.5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La cantidad debe ser un número entero, sin decimales ni comillas."));

        // Stock insuficiente -> 409
        mockMvc.perform(put("/api/carrito/items/m-1")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\": 10}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Stock insuficiente"));

        // Actualización válida -> 200
        mockMvc.perform(put("/api/carrito/items/m-1")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].cantidad").value(3))
                .andExpect(jsonPath("$.totalUsd").value(300.0));
    }

    @Test
    void editarPedidoPorHttpRespetaRolesValidacionesYPreorden() throws Exception {
        carritoServicio.agregarItem("u-cliente", new AgregarItemCarritoSolicitud("m-1", 2));
        PedidoRespuesta pedido = pedidoServicio.registrar("u-cliente",
                new RegistrarPedidoSolicitud("Ana", "Pérez", "04121234567", "Av. Principal"));

        // ADMIN -> 403
        mockMvc.perform(put("/api/pedidos/" + pedido.id())
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ajusteUsd\": 10.00}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").isString());

        // CLIENTE edita entrega -> 200
        mockMvc.perform(put("/api/pedidos/" + pedido.id())
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Ana Luisa",
                                  "apellido": "Pérez",
                                  "telefono": "+584129998877",
                                  "direccion": "Urb. Los Palos Grandes"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entrega.nombre").value("Ana Luisa"))
                .andExpect(jsonPath("$.ajusteUsd").value(0.0));

        // GESTOR aplica ajusteUsd -> 200
        mockMvc.perform(put("/api/pedidos/" + pedido.id())
                        .header("Authorization", "Bearer " + tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ajusteUsd\": -20.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ajusteUsd").value(-20.0))
                .andExpect(jsonPath("$.totalUsd").value(180.0))
                .andExpect(jsonPath("$.totalBs").value(7200.0));

        // Pre-orden PDF sigue descargándose 200
        mockMvc.perform(get("/api/pedidos/" + pedido.id() + "/preorden")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk());

        // GESTOR con más de 2 decimales -> 400 (@Valid @Digits)
        mockMvc.perform(put("/api/pedidos/" + pedido.id())
                        .header("Authorization", "Bearer " + tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ajusteUsd\": 1.234}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").isString());
    }
}

package com.ordenexpress.orden_express_muebleria.controlador;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas HTTP completas (Spring Security + JWT + Controlador + Servicio + JSON)
 * para las conexiones de Añadir Reseña y Consultar Reseña.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ResenaControladorTest {

    @TempDir
    static Path carpetaTemporal;

    @DynamicPropertySource
    static void configurarDirectorioDatos(DynamicPropertyRegistry registro) {
        registro.add("app.datos.directorio", () -> carpetaTemporal.toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    private final JsonMapper json = JsonMapper.builder().build();

    private String iniciarSesion(String correo, String clave) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/cuentas/ingresar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"correo":"%s","clave":"%s"}
                                """.formatted(correo, clave)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode nodo = json.readTree(resultado.getResponse().getContentAsString());
        return nodo.get("token").asText();
    }

    private String registrarEIngresarCliente(String correo) throws Exception {
        mockMvc.perform(post("/api/cuentas/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "María",
                                  "apellido": "López",
                                  "correo": "%s",
                                  "clave": "Cliente2026*",
                                  "telefono": "04121234567",
                                  "direccion": "Av. Bolívar"
                                }
                                """.formatted(correo)))
                .andExpect(status().isCreated());
        return iniciarSesion(correo, "Cliente2026*");
    }

    private String obtenerPrimerIdMueble(String token) throws Exception {
        MvcResult resultado = mockMvc.perform(get("/api/muebles")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode lista = json.readTree(resultado.getResponse().getContentAsString());
        return lista.get(0).get("id").asText();
    }

    @Test
    void peticionesSinTokenResponden401() throws Exception {
        mockMvc.perform(post("/api/resenas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"m1","calificacion":5,"comentario":"Muy bueno"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(get("/api/resenas").param("idMueble", "m1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(put("/api/resenas/{id}", "r1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"calificacion":4,"comentario":"Sin token"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(delete("/api/resenas/{id}", "r1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void adminYGestorNoPuedenAnadirResenaPeroSiConsultar() throws Exception {
        String tokenAdmin = iniciarSesion("admin@ordenexpress.com", "Admin2026*");
        String tokenGestor = iniciarSesion("gestor@ordenexpress.com", "Gestor2026*");
        String idMueble = obtenerPrimerIdMueble(tokenAdmin);

        String cuerpo = """
                {"idMueble":"%s","calificacion":5,"comentario":"Intento no permitido"}
                """.formatted(idMueble);

        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(get("/api/resenas")
                        .param("idMueble", idMueble)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idMueble", is(idMueble)));

        mockMvc.perform(get("/api/resenas")
                        .param("idMueble", idMueble)
                        .header("Authorization", "Bearer " + tokenGestor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idMueble", is(idMueble)));
    }

    @Test
    void flujoCompletoDeCompraAprobadaYResenasConValidaciones() throws Exception {
        String tokenCliente = registrarEIngresarCliente("resenas.cliente@correo.com");
        String tokenGestor = iniciarSesion("gestor@ordenexpress.com", "Gestor2026*");
        String tokenAdmin = iniciarSesion("admin@ordenexpress.com", "Admin2026*");
        String idMueble = obtenerPrimerIdMueble(tokenCliente);

        // Sin pedido aprobado -> 403
        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":5,"comentario":"Aún no compro"}
                                """.formatted(idMueble)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").exists());

        // Mueble inexistente -> 404
        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"mueble-fantasma","calificacion":5,"comentario":"No existe"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").exists());

        // Validaciones de cuerpo -> 400
        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":0,"comentario":"Calificación cero"}
                                """.formatted(idMueble)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":6,"comentario":"Calificación seis"}
                                """.formatted(idMueble)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":5,"comentario":"   "}
                                """.formatted(idMueble)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").exists());

        // Añadir al carrito, registrar pedido y aprobarlo como GESTOR
        mockMvc.perform(post("/api/carrito/items")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","cantidad":1}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated());

        MvcResult pedidoResult = mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "María",
                                  "apellido": "López",
                                  "telefono": "04121234567",
                                  "direccion": "Av. Bolívar"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String idPedido = json.readTree(pedidoResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/pedidos/{id}/aprobar", idPedido)
                        .header("Authorization", "Bearer " + tokenGestor))
                .andExpect(status().isOk());

        // Cliente añade dos reseñas para el mismo mueble -> 201 en ambas
        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":5,"comentario":"Primera reseña"}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.idMueble", is(idMueble)))
                .andExpect(jsonPath("$.nombreAutor", is("María López")))
                .andExpect(jsonPath("$.calificacion", is(5)))
                .andExpect(jsonPath("$.comentario", is("Primera reseña")))
                .andExpect(jsonPath("$.fechaCreacion").isNotEmpty());

        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":4,"comentario":"Segunda reseña"}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.calificacion", is(4)))
                .andExpect(jsonPath("$.comentario", is("Segunda reseña")));

        // Consultar reseñas -> 200 con promedio 4.5, total 2 y orden más reciente primero
        mockMvc.perform(get("/api/resenas")
                        .param("idMueble", idMueble)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idMueble", is(idMueble)))
                .andExpect(jsonPath("$.promedioCalificacion", is(4.5)))
                .andExpect(jsonPath("$.totalResenas", is(2)))
                .andExpect(jsonPath("$.resenas", hasSize(2)))
                .andExpect(jsonPath("$.resenas[0].comentario", is("Segunda reseña")))
                .andExpect(jsonPath("$.resenas[1].comentario", is("Primera reseña")));

        // Consultar mueble inexistente -> 404; sin idMueble -> 400
        mockMvc.perform(get("/api/resenas")
                        .param("idMueble", "no-existe")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").exists());

        mockMvc.perform(get("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void rechazaCalificacionesNoEnterasYPayloadsMaliciosos() throws Exception {
        String tokenCliente = registrarEIngresarCliente("fuzz.cliente@correo.com");
        String tokenGestor = iniciarSesion("gestor@ordenexpress.com", "Gestor2026*");
        String idMueble = obtenerPrimerIdMueble(tokenCliente);

        // Compra aprobada previa para probar también suplantación de campos con un cliente autorizado
        mockMvc.perform(post("/api/carrito/items")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","cantidad":1}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated());

        MvcResult pedidoResult = mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "María",
                                  "apellido": "López",
                                  "telefono": "04121234567",
                                  "direccion": "Av. Bolívar"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String idPedido = json.readTree(pedidoResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/pedidos/{id}/aprobar", idPedido)
                        .header("Authorization", "Bearer " + tokenGestor))
                .andExpect(status().isOk());

        // Calificaciones no enteras o con tipos/formatos inválidos -> 400 con mensaje
        List<String> payloadsInvalidos = List.of(
                """
                        {"idMueble":"%s","calificacion":4.9,"comentario":"decimal"}
                        """.formatted(idMueble),
                """
                        {"idMueble":"%s","calificacion":5.9,"comentario":"decimal alto"}
                        """.formatted(idMueble),
                """
                        {"idMueble":"%s","calificacion":"5","comentario":"string"}
                        """.formatted(idMueble),
                """
                        {"idMueble":"%s","calificacion":1e1,"comentario":"notacion cientifica"}
                        """.formatted(idMueble),
                """
                        {"idMueble":"%s","calificacion":true,"comentario":"booleano"}
                        """.formatted(idMueble),
                """
                        {"idMueble":"%s","calificacion":999999999999999,"comentario":"desbordado"}
                        """.formatted(idMueble),
                "{malformed",
                "[]",
                ""
        );

        for (String payload : payloadsInvalidos) {
            mockMvc.perform(post("/api/resenas")
                            .header("Authorization", "Bearer " + tokenCliente)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensaje").isNotEmpty());
        }

        // Path traversal en parámetro de consulta -> 404 (no accede a archivos)
        mockMvc.perform(get("/api/resenas")
                        .param("idMueble", "../../../etc/passwd")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());

        // Campos falsificados en el body son ignorados: prevalecen el id generado y el usuario del token
        mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "id-falso-123",
                                  "idUsuario": "admin-falso",
                                  "nombreAutor": "Impostor",
                                  "fechaCreacion": "2000-01-01T00:00:00Z",
                                  "idMueble": "%s",
                                  "calificacion": 5,
                                  "comentario": "Reseña legítima con campos extra"
                                }
                                """.formatted(idMueble)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is(not("id-falso-123"))))
                .andExpect(jsonPath("$.idUsuario", is(not("admin-falso"))))
                .andExpect(jsonPath("$.nombreAutor", is("María López")))
                .andExpect(jsonPath("$.fechaCreacion", is(not("2000-01-01T00:00:00Z"))));
    }

    @Test
    void modificarResenaPorAutorPermisosYValidaciones() throws Exception {
        String tokenAutor = registrarEIngresarCliente("autor.modificar@correo.com");
        String tokenOtroCliente = registrarEIngresarCliente("otro.modificar@correo.com");
        String tokenAdmin = iniciarSesion("admin@ordenexpress.com", "Admin2026*");
        String tokenGestor = iniciarSesion("gestor@ordenexpress.com", "Gestor2026*");
        String idMueble = obtenerPrimerIdMueble(tokenAutor);

        // Compra aprobada y creación de reseña inicial
        mockMvc.perform(post("/api/carrito/items")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","cantidad":1}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated());

        MvcResult pedidoResult = mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "María",
                                  "apellido": "López",
                                  "telefono": "04121234567",
                                  "direccion": "Av. Bolívar"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String idPedido = json.readTree(pedidoResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/pedidos/{id}/aprobar", idPedido)
                        .header("Authorization", "Bearer " + tokenGestor))
                .andExpect(status().isOk());

        MvcResult resenaResult = mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":2,"comentario":"Reseña inicial"}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode creada = json.readTree(resenaResult.getResponse().getContentAsString());
        String idResena = creada.get("id").asString();
        String idUsuarioAutor = creada.get("idUsuario").asString();
        String fechaCreacion = creada.get("fechaCreacion").asString();

        // Otro CLIENTE -> 403; ADMIN y GESTOR -> 403; inexistente -> 404
        mockMvc.perform(put("/api/resenas/{id}", idResena)
                        .header("Authorization", "Bearer " + tokenOtroCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"calificacion":1,"comentario":"No soy el autor"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());

        mockMvc.perform(put("/api/resenas/{id}", idResena)
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"calificacion":1,"comentario":"Soy admin"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/resenas/{id}", idResena)
                        .header("Authorization", "Bearer " + tokenGestor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"calificacion":1,"comentario":"Soy gestor"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/resenas/{id}", "resena-inexistente")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"calificacion":5,"comentario":"No existe"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());

        // Payloads inválidos -> 400
        List<String> payloadsInvalidos = List.of(
                """
                        {"calificacion":0,"comentario":"cero"}
                        """,
                """
                        {"calificacion":6,"comentario":"seis"}
                        """,
                """
                        {"calificacion":4.5,"comentario":"decimal"}
                        """,
                """
                        {"calificacion":"5","comentario":"texto"}
                        """,
                """
                        {"calificacion":1e1,"comentario":"cientifica"}
                        """,
                """
                        {"calificacion":true,"comentario":"booleano"}
                        """,
                """
                        {"calificacion":4,"comentario":"   "}
                        """,
                "{malformed"
        );
        for (String payload : payloadsInvalidos) {
            mockMvc.perform(put("/api/resenas/{id}", idResena)
                            .header("Authorization", "Bearer " + tokenAutor)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.mensaje").isNotEmpty());
        }

        // Edición exitosa por el autor (ignora campos falsificados) -> 200
        mockMvc.perform(put("/api/resenas/{id}", idResena)
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idUsuario": "otro-id",
                                  "nombreAutor": "Impostor",
                                  "idMueble": "otro-mueble",
                                  "calificacion": 5,
                                  "comentario": "  Excelente luego de usarlo varias semanas  "
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(idResena)))
                .andExpect(jsonPath("$.idMueble", is(idMueble)))
                .andExpect(jsonPath("$.idUsuario", is(idUsuarioAutor)))
                .andExpect(jsonPath("$.nombreAutor", is("María López")))
                .andExpect(jsonPath("$.calificacion", is(5)))
                .andExpect(jsonPath("$.comentario", is("Excelente luego de usarlo varias semanas")))
                .andExpect(jsonPath("$.fechaCreacion", is(fechaCreacion)))
                .andExpect(jsonPath("$.fechaModificacion").isNotEmpty());
    }

    @Test
    void eliminarResenaPorAutorAdminGestorYNoEncontrado() throws Exception {
        String tokenAutor = registrarEIngresarCliente("autor.eliminar@correo.com");
        String tokenOtroCliente = registrarEIngresarCliente("otro.eliminar@correo.com");
        String tokenAdmin = iniciarSesion("admin@ordenexpress.com", "Admin2026*");
        String tokenGestor = iniciarSesion("gestor@ordenexpress.com", "Gestor2026*");
        String idMueble = obtenerPrimerIdMueble(tokenAutor);

        mockMvc.perform(post("/api/carrito/items")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","cantidad":1}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated());

        MvcResult pedidoResult = mockMvc.perform(post("/api/pedidos")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "María",
                                  "apellido": "López",
                                  "telefono": "04121234567",
                                  "direccion": "Av. Bolívar"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String idPedido = json.readTree(pedidoResult.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(put("/api/pedidos/{id}/aprobar", idPedido)
                        .header("Authorization", "Bearer " + tokenGestor))
                .andExpect(status().isOk());

        MvcResult antesResult = mockMvc.perform(get("/api/resenas")
                        .param("idMueble", idMueble)
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andReturn();
        int totalAntes = json.readTree(antesResult.getResponse().getContentAsString()).get("totalResenas").asInt();

        // Crea dos reseñas del mismo autor
        MvcResult r1Result = mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":5,"comentario":"Primera para eliminar por autor"}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated())
                .andReturn();
        String idResena1 = json.readTree(r1Result.getResponse().getContentAsString()).get("id").asString();

        MvcResult r2Result = mockMvc.perform(post("/api/resenas")
                        .header("Authorization", "Bearer " + tokenAutor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idMueble":"%s","calificacion":2,"comentario":"Segunda para eliminar por admin"}
                                """.formatted(idMueble)))
                .andExpect(status().isCreated())
                .andReturn();
        String idResena2 = json.readTree(r2Result.getResponse().getContentAsString()).get("id").asString();

        // Otro CLIENTE y GESTOR -> 403; inexistente -> 404
        mockMvc.perform(delete("/api/resenas/{id}", idResena1)
                        .header("Authorization", "Bearer " + tokenOtroCliente))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());

        mockMvc.perform(delete("/api/resenas/{id}", idResena1)
                        .header("Authorization", "Bearer " + tokenGestor))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());

        mockMvc.perform(delete("/api/resenas/{id}", "resena-inexistente")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").isNotEmpty());

        // CLIENTE autor elimina su propia reseña -> 204 sin cuerpo; segundo intento -> 404
        mockMvc.perform(delete("/api/resenas/{id}", idResena1)
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/resenas/{id}", idResena1)
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isNotFound());

        // ADMIN elimina cualquier reseña restante por moderación -> 204
        mockMvc.perform(delete("/api/resenas/{id}", idResena2)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/resenas")
                        .param("idMueble", idMueble)
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalResenas", is(totalAntes)))
                .andExpect(jsonPath("$.resenas", hasSize(totalAntes)));
    }
}

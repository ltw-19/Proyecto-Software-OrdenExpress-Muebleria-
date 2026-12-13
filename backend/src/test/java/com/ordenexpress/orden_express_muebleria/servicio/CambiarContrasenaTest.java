package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.CambioContrasenaSolicitud;
import com.ordenexpress.orden_express_muebleria.dto.IngresoSolicitud;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.Rol;
import com.ordenexpress.orden_express_muebleria.modelo.Usuario;
import com.ordenexpress.orden_express_muebleria.repositorio.UsuarioRepositorio;
import com.ordenexpress.orden_express_muebleria.seguridad.ServicioJwt;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cambiar Contraseña con un usuarios.json real en una carpeta temporal.
 * (Que los tres roles lleguen al endpoint lo controla @PreAuthorize; se prueba en Postman.)
 */
class CambiarContrasenaTest {

    @TempDir
    Path carpeta;

    private static final String CLAVE = "ClaveVieja123";

    private PasswordEncoder codificador;
    private UsuarioRepositorio usuarios;
    private CuentaServicio cuentaServicio;

    @BeforeEach
    void preparar() {
        ServicioArchivoJson archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();
        codificador = new BCryptPasswordEncoder();
        usuarios = new UsuarioRepositorio(archivos);
        usuarios.guardarTodos(List.of(
                usuario("u-admin", "admin@oe.com", Rol.ADMIN),
                usuario("u-gestor", "gestor@oe.com", Rol.GESTOR),
                usuario("u-cliente", "cliente@oe.com", Rol.CLIENTE)));
        ServicioJwt jwt = new ServicioJwt("clave-de-pruebas-con-mas-de-32-caracteres-123", 8);
        cuentaServicio = new CuentaServicio(usuarios, codificador, jwt);
    }

    private Usuario usuario(String id, String correo, Rol rol) {
        return new Usuario(id, "Ana", "Pérez", correo, codificador.encode(CLAVE), "04121234567", null, rol,
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    private int codigoDe(Runnable accion) {
        return assertThrows(ExcepcionNegocio.class, accion::run).getEstado().value();
    }

    @Test
    void losTresRolesCambianSuContrasenaYSePersisteElNuevoHash() {
        for (String id : List.of("u-admin", "u-gestor", "u-cliente")) {
            String hashAnterior = usuarios.buscarPorId(id).orElseThrow().claveHash();

            cuentaServicio.cambiarContrasena(id, new CambioContrasenaSolicitud(CLAVE, "ClaveNueva456"));

            Usuario guardado = usuarios.buscarPorId(id).orElseThrow();
            assertNotEquals(hashAnterior, guardado.claveHash());
            assertTrue(guardado.claveHash().startsWith("$2"));                 // hash BCrypt, no texto plano
            assertTrue(codificador.matches("ClaveNueva456", guardado.claveHash()));
            assertFalse(codificador.matches(CLAVE, guardado.claveHash()));
        }
    }

    @Test
    void soloCambiaLaClaveYNoTocaElRestoNiOtrasCuentas() {
        Usuario antes = usuarios.buscarPorId("u-cliente").orElseThrow();
        String hashAdmin = usuarios.buscarPorId("u-admin").orElseThrow().claveHash();

        cuentaServicio.cambiarContrasena("u-cliente", new CambioContrasenaSolicitud(CLAVE, "ClaveNueva456"));

        Usuario despues = usuarios.buscarPorId("u-cliente").orElseThrow();
        assertEquals(antes.correo(), despues.correo());
        assertEquals(antes.rol(), despues.rol());
        assertEquals(antes.telefono(), despues.telefono());
        assertEquals(antes.fechaCreacion(), despues.fechaCreacion());
        assertEquals(hashAdmin, usuarios.buscarPorId("u-admin").orElseThrow().claveHash());
        assertEquals(3, usuarios.listar().size());
    }

    @Test
    void conLaNuevaClaveSePuedeIngresarYConLaViejaNo() {
        cuentaServicio.cambiarContrasena("u-cliente", new CambioContrasenaSolicitud(CLAVE, "ClaveNueva456"));

        assertDoesNotThrow(() -> cuentaServicio.ingresar(new IngresoSolicitud("cliente@oe.com", "ClaveNueva456")));
        assertEquals(401, codigoDe(() -> cuentaServicio.ingresar(new IngresoSolicitud("cliente@oe.com", CLAVE))));
    }

    @Test
    void claveActualIncorrectaDa400YNo401() {
        var error = assertThrows(ExcepcionNegocio.class, () -> cuentaServicio.cambiarContrasena("u-gestor",
                new CambioContrasenaSolicitud("otraClave999", "ClaveNueva456")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getEstado());
        assertEquals("La contraseña actual es incorrecta.", error.getMessage());
        assertTrue(codificador.matches(CLAVE, usuarios.buscarPorId("u-gestor").orElseThrow().claveHash()));
    }

    @Test
    void nuevaIgualALaActualDa400() {
        var error = assertThrows(ExcepcionNegocio.class, () -> cuentaServicio.cambiarContrasena("u-cliente",
                new CambioContrasenaSolicitud(CLAVE, CLAVE)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getEstado());
        assertTrue(error.getMessage().contains("distinta"));
    }

    @Test
    void nuevaDeMasDe72BytesDa400AunqueTengaMenosDe64Caracteres() {
        // 40 caracteres "ñ" = 80 bytes en UTF-8: pasa @Size(max = 64) pero BCrypt la truncaría.
        String clave = "ñ".repeat(40);
        String hashAntes = usuarios.buscarPorId("u-cliente").orElseThrow().claveHash();

        assertEquals(400, codigoDe(() -> cuentaServicio.cambiarContrasena("u-cliente",
                new CambioContrasenaSolicitud(CLAVE, clave))));
        assertEquals(hashAntes, usuarios.buscarPorId("u-cliente").orElseThrow().claveHash());
    }

    @Test
    void cuentaInexistenteDa404() {
        assertEquals(404, codigoDe(() -> cuentaServicio.cambiarContrasena("no-existe",
                new CambioContrasenaSolicitud(CLAVE, "ClaveNueva456"))));
    }

    @Test
    void siLaClaveCambioEnOtraSesionNoSePisaElCambio() {
        String hashViejo = usuarios.buscarPorId("u-cliente").orElseThrow().claveHash();
        assertTrue(usuarios.actualizarClave("u-cliente", hashViejo, codificador.encode("DeOtraSesion1")));

        // La comparación y el guardado son atómicos: con el hash viejo ya no se puede escribir.
        assertFalse(usuarios.actualizarClave("u-cliente", hashViejo, codificador.encode("Pisaria12345")));
        assertTrue(codificador.matches("DeOtraSesion1",
                usuarios.buscarPorId("u-cliente").orElseThrow().claveHash()));
    }

    @Test
    void elArchivoNuncaGuardaLaClaveEnTextoPlano() throws Exception {
        cuentaServicio.cambiarContrasena("u-admin", new CambioContrasenaSolicitud(CLAVE, "ClaveNueva456"));

        String contenido = Files.readString(carpeta.resolve("usuarios.json"));
        assertFalse(contenido.contains("ClaveNueva456"));
        assertFalse(contenido.contains(CLAVE));
    }
}

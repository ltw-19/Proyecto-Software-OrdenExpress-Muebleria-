package com.ordenexpress.orden_express_muebleria.servicio;

import com.ordenexpress.orden_express_muebleria.dto.CuentaRespuesta;
import com.ordenexpress.orden_express_muebleria.dto.ModificacionCuentaSolicitud;
import com.ordenexpress.orden_express_muebleria.excepcion.ExcepcionNegocio;
import com.ordenexpress.orden_express_muebleria.modelo.Rol;
import com.ordenexpress.orden_express_muebleria.modelo.Usuario;
import com.ordenexpress.orden_express_muebleria.repositorio.UsuarioRepositorio;
import com.ordenexpress.orden_express_muebleria.seguridad.ServicioJwt;
import com.ordenexpress.orden_express_muebleria.util.ServicioArchivoJson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Consultar Cuenta con un usuarios.json real en una carpeta temporal.
 * (Que los tres roles lleguen a GET /api/cuentas/yo lo controla @PreAuthorize; se prueba en Postman.)
 */
class ConsultarCuentaTest {

    @TempDir
    Path carpeta;

    private UsuarioRepositorio usuarios;
    private CuentaServicio cuentaServicio;

    @BeforeEach
    void preparar() {
        ServicioArchivoJson archivos = new ServicioArchivoJson(carpeta.toString());
        archivos.inicializar();
        BCryptPasswordEncoder codificador = new BCryptPasswordEncoder();
        usuarios = new UsuarioRepositorio(archivos);
        usuarios.guardarTodos(List.of(
                new Usuario("u-admin", "Admin", "Sistema", "admin@oe.com", codificador.encode("Clave12345"),
                        null, null, Rol.ADMIN, Instant.now()),
                new Usuario("u-gestor", "Gina", "Ventas", "gestor@oe.com", codificador.encode("Clave12345"),
                        "04120000000", null, Rol.GESTOR, Instant.now()),
                new Usuario("u-cliente", "Ana", "Pérez", "cliente@oe.com", codificador.encode("Clave12345"),
                        "04121234567", "Av. Principal, Caracas", Rol.CLIENTE, Instant.now())));
        cuentaServicio = new CuentaServicio(usuarios, codificador,
                new ServicioJwt("clave-de-pruebas-con-mas-de-32-caracteres-123", 8));
    }

    @Test
    void cadaRolConsultaSuPropiaCuenta() {
        CuentaRespuesta cliente = cuentaServicio.consultarCuenta("u-cliente");
        assertEquals("u-cliente", cliente.id());
        assertEquals("Ana", cliente.nombre());
        assertEquals("Pérez", cliente.apellido());
        assertEquals("cliente@oe.com", cliente.correo());
        assertEquals("04121234567", cliente.telefono());
        assertEquals("Av. Principal, Caracas", cliente.direccion());
        assertEquals(Rol.CLIENTE, cliente.rol());

        assertEquals(Rol.GESTOR, cuentaServicio.consultarCuenta("u-gestor").rol());
        CuentaRespuesta admin = cuentaServicio.consultarCuenta("u-admin");
        assertEquals(Rol.ADMIN, admin.rol());
        assertNull(admin.telefono());           // las cuentas semilla pueden no tener teléfono
    }

    @Test
    void laRespuestaNuncaIncluyeElHashDeLaClave() {
        // El record no tiene el campo, y al serializarlo a JSON tampoco aparece.
        boolean tieneCampoClave = Arrays.stream(CuentaRespuesta.class.getRecordComponents())
                .anyMatch(c -> c.getName().toLowerCase().contains("clave"));
        assertFalse(tieneCampoClave);

        String json = JsonMapper.builder().build().writeValueAsString(cuentaServicio.consultarCuenta("u-cliente"));
        assertFalse(json.contains("clave"));
        assertFalse(json.contains("$2"));
    }

    @Test
    void leeDatosFrescosDelArchivoTrasCambiosDeRolODatos() {
        cuentaServicio.cambiarRol("u-admin", "u-cliente", Rol.GESTOR);
        cuentaServicio.modificarMisDatos("u-admin",
                new ModificacionCuentaSolicitud("Admin", "Nuevo", "admin2@oe.com", "04129999999", ""));

        assertEquals(Rol.GESTOR, cuentaServicio.consultarCuenta("u-cliente").rol());
        assertEquals("admin2@oe.com", cuentaServicio.consultarCuenta("u-admin").correo());
    }

    @Test
    void cuentaInexistenteDa404() {
        var error = assertThrows(ExcepcionNegocio.class, () -> cuentaServicio.consultarCuenta("no-existe"));
        assertEquals(404, error.getEstado().value());
        assertEquals("La cuenta no existe.", error.getMessage());
    }
}

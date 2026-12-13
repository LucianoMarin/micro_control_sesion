package com.microservicio.controlusuario;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.microservicio.controlusuario.controllers.AuthController;
import com.microservicio.controlusuario.controllers.ControllerRol;
import com.microservicio.controlusuario.controllers.ControllerUsuario;
import com.microservicio.controlusuario.models.Rol;
import com.microservicio.controlusuario.models.Usuario;
import com.microservicio.controlusuario.repository.RolRepository;
import com.microservicio.controlusuario.repository.UsuarioRepository;
import com.microservicio.controlusuario.security.JwtService;
import com.microservicio.controlusuario.services.RolServiceImp;
import com.microservicio.controlusuario.services.UsuarioServiceImp;

@SpringBootTest
class ControlusuarioApplicationTests {

    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private UsuarioServiceImp usuarioService;
    @Autowired private RolServiceImp rolService;
    @Autowired private ControllerUsuario usuarioController;
    @Autowired private ControllerRol rolController;
    @Autowired private AuthController authController;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private CommandLineRunner initData;

    @BeforeEach
    void limpiarBaseDePrueba() {
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
    }

    @Test
    void contextLoads() {
        assertNotNull(usuarioService);
    }

    @Test
    void modelosSoportanTodosSusConstructores() {
        assertNotNull(new Rol());
        assertEquals(4L, new Rol(4L, "ROL_ADMIN").getId());
        assertEquals("ROL_NORMAL", new Rol("ROL_NORMAL").getNombre());

        assertNotNull(new Usuario());
        assertEquals(5L, new Usuario(5L, "user", "hash", 1, null).getId());
        assertEquals("user", new Usuario("user", "hash", 1, null).getUsuario());
    }

    @Test
    void inicializaDatosUnaVezYReutilizaLosExistentes() throws Exception {
        initData.run();
        assertEquals(2, rolRepository.count());
        assertEquals(4, usuarioRepository.count());

        initData.run();
        assertEquals(2, rolRepository.count());
        assertEquals(4, usuarioRepository.count());
    }

    @Test
    void usuarioServiceCreaActualizaListaObtieneYEliminaUsuarios() {
        Rol normal = rolRepository.save(new Rol("ROL_NORMAL"));
        Rol admin = rolRepository.save(new Rol("ROL_ADMIN"));

        Usuario creado = usuarioService.crearUsuario(new Usuario("lucia", "clave", 9, null));
        assertEquals(0, creado.getIntento());
        assertEquals(normal.getId(), creado.getRol().getId());
        assertTrue(passwordEncoder.matches("clave", creado.getClave()));

        Usuario actualizado = usuarioService.editarUsuario(
                creado.getId(), new Usuario("lucia2", "nueva", 2, admin));
        assertEquals("lucia2", actualizado.getUsuario());
        assertEquals(admin.getId(), actualizado.getRol().getId());
        assertEquals(2, actualizado.getIntento());
        assertTrue(passwordEncoder.matches("nueva", actualizado.getClave()));

        String hashActual = actualizado.getClave();
        Usuario sinCambios = usuarioService.editarUsuario(
                creado.getId(), new Usuario("", "$2a$already-encoded", null, null));
        assertEquals("lucia2", sinCambios.getUsuario());
        assertEquals(hashActual, sinCambios.getClave());

        assertEquals(1, usuarioService.mostrarUsuarios().size());
        assertEquals(creado.getId(), usuarioService.obtenerUsuario(creado.getId()).getId());
        assertNull(usuarioService.obtenerUsuario(-1L));
        assertNull(usuarioService.editarUsuario(-1L, new Usuario()));
        assertEquals("", usuarioService.loguearUsuario(new Usuario()));

        usuarioService.eliminarUsuario(creado.getId());
        assertTrue(usuarioService.mostrarUsuarios().isEmpty());
    }

    @Test
    void usuarioServiceRechazaCrearSiFaltaElRolNormal() {
        assertThrows(RuntimeException.class,
                () -> usuarioService.crearUsuario(new Usuario("lucia", "clave", 0, null)));
    }

    @Test
    void rolServiceCreaActualizaListaObtieneYEliminaRoles() {
        Rol creado = rolService.crearRol(new Rol("ROL_NORMAL"));
        assertEquals("ROL_NORMAL", creado.getNombre());

        assertEquals("ROL_ADMIN", rolService.editarRol(creado.getId(), new Rol("ROL_ADMIN")).getNombre());
        assertEquals("ROL_ADMIN", rolService.editarRol(creado.getId(), new Rol(" ")).getNombre());
        assertEquals(1, rolService.mostrarRol().size());
        assertEquals(creado.getId(), rolService.obtenerRol(creado.getId()).getId());
        assertThrows(IllegalArgumentException.class, () -> rolService.obtenerRol(-1L));
        assertThrows(java.util.NoSuchElementException.class,
                () -> rolService.editarRol(-1L, new Rol("ROL_ADMIN")));

        rolService.eliminarRol(creado.getId());
        assertTrue(rolService.mostrarRol().isEmpty());
    }

    @Test
    void controladoresCrudDeleganEnLosServicios() {
        rolController.crearRol(new Rol("ROL_NORMAL"));
        Usuario usuario = usuarioController.crearUsuario(new Usuario("controller-user", "clave", 0, null));

        assertEquals(1, usuarioController.mostrarUsuario().size());
        assertEquals(usuario.getId(), usuarioController.obtenerUsuario(usuario.getId()).getId());
        assertEquals("", usuarioController.iniciarSesion(new Usuario()));
        assertEquals("actualizado", usuarioController.actualizUsuario(
                usuario.getId(), new Usuario("actualizado", null, null, null)).getUsuario());

        assertEquals(1, rolController.mostrarRoles().size());
        Rol rol = rolController.mostrarRol(usuario.getRol().getId());
        assertEquals("ROL_NORMAL", rol.getNombre());
        assertEquals("ROL_ADMIN", rolController.editarRol(rol.getId(), new Rol("ROL_ADMIN")).getNombre());
        usuarioController.eliminarUsuario(usuario.getId());
        assertEquals("Id Eliminado correctamente!", rolController.eliminarRol(rol.getId()).getBody());
        assertTrue(usuarioController.mostrarUsuario().isEmpty());
    }

    @Test
    void authControllerGestionaCredencialesBloqueoYToken() {
        Map<String, String> datos = Map.of("username", "missing", "password", "wrong");
        assertEquals(HttpStatus.UNAUTHORIZED, authController.login(datos).getStatusCode());

        Usuario usuario = usuarioRepository.save(new Usuario("auth-user",
                passwordEncoder.encode("correct"), 0, null));
        ResponseEntity<?> invalido = authController.login(
                Map.of("username", "auth-user", "password", "wrong"));
        assertEquals(HttpStatus.UNAUTHORIZED, invalido.getStatusCode());
        assertEquals(1, usuarioRepository.findById(usuario.getId()).orElseThrow().getIntento());

        usuario.setIntento(3);
        usuarioRepository.save(usuario);
        assertEquals(HttpStatus.LOCKED, authController.login(
                Map.of("username", "auth-user", "password", "correct")).getStatusCode());

        usuario.setIntento(null);
        usuarioRepository.save(usuario);
        ResponseEntity<?> valido = authController.login(
                Map.of("username", "auth-user", "password", "correct"));
        assertEquals(HttpStatus.OK, valido.getStatusCode());
        @SuppressWarnings("unchecked")
        Map<String, String> body = (Map<String, String>) valido.getBody();
        assertEquals("", body.get("rol"));
        assertTrue(jwtService.esValido(body.get("token"), "auth-user"));
        assertEquals("auth-user", jwtService.extraerUsername(body.get("token")));
        assertFalse(jwtService.esValido(body.get("token"), "other-user"));
        assertFalse(jwtService.esValido("invalid", "auth-user"));
    }
}

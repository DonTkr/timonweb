package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.RolRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** CRUD de usuarios y roles (SDD-07), con repositorios simulados. */
@WebMvcTest(controllers = UsuarioController.class)
@Import(SeguridadConfig.class)
@WithMockUser(username = "admin@elancla.test", roles = "ADMIN")
class UsuarioControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private PasswordEncoder codificador;

    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private RolRepository roles;

    private final Rol admin = rol(1L, Rol.ADMIN);
    private final Rol cajero = rol(2L, Rol.CAJERO);

    private static Rol rol(Long id, String nombre) {
        Rol r = new Rol(nombre, nombre);
        ReflectionTestUtils.setField(r, "idRol", id);
        return r;
    }

    private static Usuario usuario(Long id, String nombre, String correo, Rol rol) {
        Usuario u = new Usuario();
        ReflectionTestUtils.setField(u, "idUsuario", id);
        u.setNombreCompleto(nombre);
        u.setCorreo(correo);
        u.setRol(rol);
        u.setPasswordHash("hash-anterior");
        return u;
    }

    @BeforeEach
    void preparar() {
        when(roles.findAll()).thenReturn(List.of(admin, cajero));
        when(roles.findById(1L)).thenReturn(Optional.of(admin));
        when(roles.findById(2L)).thenReturn(Optional.of(cajero));
    }

    private static MockHttpServletRequestBuilder guardar(String id, String correo, String idRol, String clave) {
        return post("/admin/usuarios/guardar").with(csrf())
                .param("idUsuario", id)
                .param("nombreCompleto", "Camila Restrepo")
                .param("documento", "1098123456")
                .param("telefono", "")
                .param("correo", correo)
                .param("idRol", idRol)
                .param("clave", clave);
    }

    @Test
    @DisplayName("SDD-07: el Administrador crea un usuario con rol y la clave queda cifrada")
    void creaUsuario() throws Exception {
        mvc.perform(guardar("", "  Camila@ElAncla.TEST ", "2", "Caja2026"))
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("aviso", "Usuario creado: Camila Restrepo"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getCorreo()).isEqualTo("camila@elancla.test");
        assertThat(u.getRol().getNombreRol()).isEqualTo(Rol.CAJERO);
        assertThat(u.getTelefono()).isNull();
        assertThat(u.isActivo()).isTrue();
        assertThat(codificador.matches("Caja2026", u.getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("SDD-07: no se crean dos usuarios con el mismo correo")
    void correoRepetido() throws Exception {
        when(usuarios.existsByCorreoIgnoreCase("camila@elancla.test")).thenReturn(true);

        mvc.perform(guardar("", "camila@elancla.test", "2", "Caja2026"))
                .andExpect(view().name("admin/usuario-form"))
                .andExpect(model().attributeHasFieldErrorCode("usuario", "correo", "duplicado"));
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("SDD-07: un usuario nuevo necesita contraseña y rol")
    void claveYRolObligatorios() throws Exception {
        mvc.perform(guardar("", "camila@elancla.test", "", ""))
                .andExpect(view().name("admin/usuario-form"))
                .andExpect(model().attributeHasFieldErrorCode("usuario", "clave", "obligatoria"))
                .andExpect(model().attributeHasFieldErrors("usuario", "idRol"));
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("SDD-07: al editar con la contraseña vacía se conserva la actual y se cambia el rol")
    void editarConservaClave() throws Exception {
        Usuario camila = usuario(7L, "Camila", "camila@elancla.test", cajero);
        when(usuarios.findById(7L)).thenReturn(Optional.of(camila));

        mvc.perform(guardar("7", "camila@elancla.test", "1", ""))
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("aviso", "Cambios guardados: Camila Restrepo"));

        verify(usuarios).save(camila);
        assertThat(camila.getPasswordHash()).isEqualTo("hash-anterior");
        assertThat(camila.getRol().getNombreRol()).isEqualTo(Rol.ADMIN);
    }

    @Test
    @DisplayName("SDD-07: el Administrador no puede quitarse a sí mismo el rol de Administrador")
    void noSeQuitaSuRol() throws Exception {
        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario(1L, "Administrador", "admin@elancla.test", admin)));

        mvc.perform(guardar("1", "admin@elancla.test", "2", ""))
                .andExpect(view().name("admin/usuario-form"))
                .andExpect(model().attributeHasFieldErrorCode("usuario", "idRol", "propio"));
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("SDD-07: desactivar un usuario no lo borra y le impide entrar")
    void inactivar() throws Exception {
        Usuario camila = usuario(7L, "Camila Restrepo", "camila@elancla.test", cajero);
        when(usuarios.findById(7L)).thenReturn(Optional.of(camila));

        mvc.perform(post("/admin/usuarios/7/inactivar").with(csrf()))
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("aviso", "Usuario inactivado: Camila Restrepo. Ya no puede iniciar sesión."));

        assertThat(camila.isActivo()).isFalse();
        verify(usuarios).save(camila);
        verify(usuarios, never()).delete(any());
    }

    @Test
    @DisplayName("SDD-07: el Administrador no puede desactivar su propia cuenta")
    void noSeInactivaASiMismo() throws Exception {
        Usuario yo = usuario(1L, "Administrador", "admin@elancla.test", admin);
        when(usuarios.findById(1L)).thenReturn(Optional.of(yo));

        mvc.perform(post("/admin/usuarios/1/inactivar").with(csrf()))
                .andExpect(flash().attribute("error", "No puedes inactivar tu propia cuenta."));

        assertThat(yo.isActivo()).isTrue();
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("SDD-07: la búsqueda filtra por texto, rol y estado")
    void buscar() throws Exception {
        mvc.perform(get("/admin/usuarios").param("q", "  CAMILA ").param("rol", Rol.CAJERO).param("estado", "todos"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/usuarios"));
        verify(usuarios).buscar("camila", Rol.CAJERO, null);
    }

    @Test
    @WithMockUser(roles = "CAJERO")
    @DisplayName("SDD-07: solo el Administrador administra usuarios")
    void soloAdmin() throws Exception {
        mvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/usuarios/7/inactivar").with(csrf())).andExpect(status().isForbidden());
    }
}

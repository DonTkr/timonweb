package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.RolRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import org.springframework.test.util.ReflectionTestUtils;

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

/** Registro de clientes (SDD-01/02) y regla de categorías en uso (SDD-09), con repositorios simulados. */
@WebMvcTest(controllers = {RegistroController.class, CategoriaController.class})
@Import(SeguridadConfig.class)
class RegistroCategoriaControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private PasswordEncoder codificador;

    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private RolRepository roles;
    @MockitoBean private CategoriaRepository categorias;

    private static MockHttpServletRequestBuilder registro(String correo, String clave, String confirmar) {
        return post("/registro").with(csrf())
                .param("nombreCompleto", "Laura Méndez")
                .param("documento", "1098765432")
                .param("telefono", "")
                .param("correo", correo)
                .param("clave", clave)
                .param("confirmarClave", confirmar);
    }

    @Test
    @DisplayName("SDD-01: un registro válido crea un CLIENTE con la clave encriptada")
    void registroValido() throws Exception {
        when(roles.findByNombreRol(Rol.CLIENTE)).thenReturn(Optional.of(new Rol(Rol.CLIENTE, "Cliente")));

        mvc.perform(registro("  Laura@Correo.TEST ", "Ancla2026", "Ancla2026"))
                .andExpect(redirectedUrl("/login?registrado"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        Usuario u = guardado.getValue();
        assertThat(u.getCorreo()).isEqualTo("laura@correo.test");
        assertThat(u.getRol().getNombreRol()).isEqualTo(Rol.CLIENTE);
        assertThat(u.getTelefono()).isNull();
        assertThat(u.getPasswordHash()).isNotEqualTo("Ancla2026").startsWith("$2");
        assertThat(codificador.matches("Ancla2026", u.getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("SDD-02: un correo ya registrado se bloquea y no se guarda nada")
    void correoDuplicado() throws Exception {
        when(usuarios.existsByCorreoIgnoreCase("laura@correo.test")).thenReturn(true);

        mvc.perform(registro("laura@correo.test", "Ancla2026", "Ancla2026"))
                .andExpect(status().isOk())
                .andExpect(view().name("registro"))
                .andExpect(model().attribute("correoDuplicado", true));

        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("SDD-02: si dos registros llegan a la vez, la restricción UNIQUE de la base decide")
    void correoDuplicadoSimultaneo() throws Exception {
        when(roles.findByNombreRol(Rol.CLIENTE)).thenReturn(Optional.of(new Rol(Rol.CLIENTE, "Cliente")));
        when(usuarios.save(any())).thenThrow(new DataIntegrityViolationException("uk_correo"));

        mvc.perform(registro("laura@correo.test", "Ancla2026", "Ancla2026"))
                .andExpect(view().name("registro"))
                .andExpect(model().attribute("correoDuplicado", true));
    }

    @Test
    @DisplayName("SDD-01: con errores de validación se vuelve al formulario sin guardar")
    void registroInvalido() throws Exception {
        mvc.perform(registro("laura@correo.test", "Ancla2026", "Distinta2026"))
                .andExpect(view().name("registro"))
                .andExpect(model().attributeHasFieldErrors("registro", "clavesCoinciden"));

        verify(usuarios, never()).save(any());
    }

    @Test
    @WithMockUser(roles = "BODEGUERO")
    @DisplayName("SDD-09: no se inactiva una categoría que tiene productos activos")
    void categoriaEnUsoNoSeInactiva() throws Exception {
        Categoria despensa = new Categoria("Despensa");
        when(categorias.findById(7L)).thenReturn(Optional.of(despensa));
        when(categorias.contarProductosActivos(7L)).thenReturn(3L);

        mvc.perform(post("/bodega/categorias/7/inactivar").with(csrf()))
                .andExpect(redirectedUrl("/bodega/categorias"))
                .andExpect(flash().attribute("error",
                        "No se puede inactivar Despensa: tiene 3 productos activos. "
                                + "Cámbialos de categoría o inactívalos primero."));

        assertThat(despensa.isActivo()).isTrue();
        verify(categorias, never()).save(any());
    }

    @Test
    @WithMockUser(roles = "BODEGUERO")
    @DisplayName("SDD-09: una categoría sin productos activos sí se inactiva")
    void categoriaLibreSeInactiva() throws Exception {
        Categoria aseo = new Categoria("Aseo");
        when(categorias.findById(8L)).thenReturn(Optional.of(aseo));
        when(categorias.contarProductosActivos(8L)).thenReturn(0L);

        mvc.perform(post("/bodega/categorias/8/inactivar").with(csrf()))
                .andExpect(redirectedUrl("/bodega/categorias"))
                .andExpect(flash().attribute("aviso", "Categoría inactivada: Aseo"));

        assertThat(aseo.isActivo()).isFalse();
        verify(categorias).save(aseo);
    }

    @Test
    @WithMockUser(roles = "BODEGUERO")
    @DisplayName("SDD-09: una categoría que no existe responde 404")
    void categoriaInexistente() throws Exception {
        mvc.perform(post("/bodega/categorias/99/inactivar").with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "BODEGUERO")
    @DisplayName("SDD-09: el botón Inactivar/Activar de la lista apunta a la ruta del registro")
    void botonesDeEstadoDeLaLista() throws Exception {
        Categoria activa = new Categoria("Lácteos");
        ReflectionTestUtils.setField(activa, "idCategoria", 3L);
        Categoria inactiva = new Categoria("Panadería");
        ReflectionTestUtils.setField(inactiva, "idCategoria", 4L);
        inactiva.setActivo(false);
        when(categorias.findAllByOrderByActivoDescNombreAsc()).thenReturn(List.of(activa, inactiva));

        String html = mvc.perform(get("/bodega/categorias")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("action=\"/bodega/categorias/3/inactivar\"",
                                  "action=\"/bodega/categorias/4/activar\"");
    }
}

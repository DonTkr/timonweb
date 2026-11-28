package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * SDD-03 y SDD-30: cada ruta queda protegida por rol en el servidor, no solo en el menú.
 * Sin base de datos: los repositorios son simulados (Mockito).
 */
@WebMvcTest(controllers = InicioController.class)
@Import(SeguridadConfig.class)
@TestPropertySource(properties = "app.atajos-acceso=true")
class SeguridadRutasTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private ProductoRepository productos;
    @MockitoBean private ProveedorRepository proveedores;
    @MockitoBean private CategoriaRepository categorias;

    /**
     * Rol × zona del sistema. Se piden rutas de prueba que no existen: si el rol tiene
     * permiso llega hasta Spring MVC (404); si no, Spring Security lo frena antes (403).
     */
    @ParameterizedTest(name = "{0} en {1} → {2}")
    @CsvSource({
            "ADMIN,     /admin/x,              permitido",
            "ADMIN,     /caja/x,               permitido",
            "ADMIN,     /bodega/x,             permitido",
            "ADMIN,     /compras/x,            permitido",
            "ADMIN,     /reportes/x,           permitido",
            "ADMIN,     /cliente/x,            denegado",
            "CAJERO,    /caja/x,               permitido",
            "CAJERO,    /admin/x,              denegado",
            "CAJERO,    /bodega/x,             denegado",
            "CAJERO,    /compras/x,            denegado",
            "CAJERO,    /reportes/x,           denegado",
            "BODEGUERO, /bodega/x,             permitido",
            "BODEGUERO, /reportes/inventario/x, permitido",
            "BODEGUERO, /reportes/ventas/x,    denegado",
            "BODEGUERO, /caja/x,               denegado",
            "BODEGUERO, /compras/x,            denegado",
            "COMPRAS,   /compras/x,            permitido",
            "COMPRAS,   /bodega/x,             denegado",
            "COMPRAS,   /admin/x,              denegado",
            "CLIENTE,   /cliente/x,            permitido",
            "CLIENTE,   /caja/x,               denegado",
            "CLIENTE,   /admin/x,              denegado",
            "CLIENTE,   /bodega/x,             denegado",
            "CLIENTE,   /compras/x,            denegado"
    })
    void matrizDePermisos(String rol, String ruta, String esperado) throws Exception {
        int codigo = mvc.perform(get(ruta).with(user("prueba@timonweb.test").roles(rol)))
                .andReturn().getResponse().getStatus();

        if (esperado.equals("permitido")) {
            assertThat(codigo).as("%s debería entrar a %s", rol, ruta).isEqualTo(404);
        } else {
            assertThat(codigo).as("%s no debería entrar a %s", rol, ruta).isEqualTo(403);
        }
    }

    @Test
    @DisplayName("También se bloquean los POST de un rol sin permiso (no basta con ocultar el botón)")
    void postSinPermisoSeBloquea() throws Exception {
        mvc.perform(post("/admin/usuarios/1/inactivar").with(csrf()).with(user("c@timonweb.test").roles("CAJERO")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un POST sin token CSRF se rechaza aunque el rol sí tenga permiso")
    void postSinCsrf() throws Exception {
        mvc.perform(post("/bodega/categorias/1/inactivar").with(user("b@timonweb.test").roles("BODEGUERO")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sin iniciar sesión, cualquier zona privada manda al login")
    void sinSesionVaAlLogin() throws Exception {
        for (String ruta : new String[]{"/admin", "/caja", "/bodega", "/compras", "/cliente", "/catalogo"}) {
            mvc.perform(get(ruta)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    @DisplayName("Las páginas públicas no piden sesión")
    void paginasPublicas() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Sin sesión, la raíz muestra la portada pública con enlaces al login y al registro")
    void portadaPublica() throws Exception {
        String html = mvc.perform(get("/")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("En la estantería hoy", "href=\"/login\"", "href=\"/registro\"");
    }

    @Test
    @DisplayName("El login ofrece un atajo por cada uno de los 5 roles de prueba")
    void atajosDelLogin() throws Exception {
        String html = mvc.perform(get("/login")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Entrar con una cuenta de prueba");
        for (String correo : new String[]{"admin", "cajero", "bodega", "compras", "cliente"}) {
            assertThat(html).contains("value=\"" + correo + "@elancla.test\"");
        }
    }

    @ParameterizedTest(name = "{0} aterriza en {1}")
    @CsvSource({"ADMIN, /admin", "CAJERO, /caja", "BODEGUERO, /bodega", "COMPRAS, /compras", "CLIENTE, /cliente"})
    @DisplayName("Después del login, cada rol llega a su propio panel")
    void panelPorRol(String rol, String panel) throws Exception {
        mvc.perform(get("/").with(user("u@timonweb.test").roles(rol)))
                .andExpect(redirectedUrl(panel));
    }

    @Test
    @WithMockUser(roles = "CLIENTE")
    @DisplayName("Acceso denegado muestra la página 403 propia")
    void paginaAccesoDenegado() throws Exception {
        mvc.perform(get("/acceso-denegado")).andExpect(status().isForbidden());
    }
}

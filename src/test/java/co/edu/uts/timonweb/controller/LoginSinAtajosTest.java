package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Con los atajos apagados (el valor por defecto), el login no muestra cuentas ni la clave de prueba. */
@WebMvcTest(controllers = InicioController.class)
@Import(SeguridadConfig.class)
@TestPropertySource(properties = "app.atajos-acceso=false")
class LoginSinAtajosTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private ProductoRepository productos;
    @MockitoBean private ProveedorRepository proveedores;
    @MockitoBean private CategoriaRepository categorias;

    @Test
    @DisplayName("Sin APP_ATAJOS_ACCESO=true no aparece ninguna cuenta de prueba ni su clave")
    void sinAtajos() throws Exception {
        String html = mvc.perform(get("/login")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("cuenta de prueba").doesNotContain("@elancla.test")
                .doesNotContain("Ancla2026");
    }
}

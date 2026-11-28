package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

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

/** CRUD de proveedores (SDD-08), con el repositorio simulado. */
@WebMvcTest(controllers = ProveedorController.class)
@Import(SeguridadConfig.class)
@WithMockUser(roles = "COMPRAS")
class ProveedorControllerTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private ProveedorRepository proveedores;
    @MockitoBean private UsuarioRepository usuarios; // lo pide SeguridadConfig

    private static Proveedor proveedor(Long id, String nombre) {
        Proveedor p = new Proveedor(nombre, "900123456-7", "6076000000");
        ReflectionTestUtils.setField(p, "idProveedor", id);
        return p;
    }

    @Test
    @DisplayName("SDD-08: un proveedor se registra con solo el nombre; lo demás queda vacío")
    void soloNombre() throws Exception {
        mvc.perform(post("/compras/proveedores/guardar").with(csrf())
                        .param("nombre", "  Granos del Valle S.A.S. ")
                        .param("nit", "").param("telefono", "").param("correo", "").param("direccion", ""))
                .andExpect(redirectedUrl("/compras/proveedores"))
                .andExpect(flash().attribute("aviso", "Proveedor creado: Granos del Valle S.A.S."));

        ArgumentCaptor<Proveedor> guardado = ArgumentCaptor.forClass(Proveedor.class);
        verify(proveedores).save(guardado.capture());
        Proveedor p = guardado.getValue();
        assertThat(p.getNombre()).isEqualTo("Granos del Valle S.A.S.");
        assertThat(p.getNit()).isNull();
        assertThat(p.getCorreo()).isNull();
        assertThat(p.isActivo()).isTrue();
    }

    @Test
    @DisplayName("SDD-08: sin nombre no se guarda")
    void sinNombre() throws Exception {
        mvc.perform(post("/compras/proveedores/guardar").with(csrf()).param("nombre", "   "))
                .andExpect(view().name("compras/proveedor-form"))
                .andExpect(model().attributeHasFieldErrors("proveedor", "nombre"));
        verify(proveedores, never()).save(any());
    }

    @Test
    @DisplayName("SDD-08: NIT, teléfono y correo con formato inválido se señalan en su campo")
    void formatosInvalidos() throws Exception {
        mvc.perform(post("/compras/proveedores/guardar").with(csrf())
                        .param("nombre", "Granos del Valle")
                        .param("nit", "90012-ABC")
                        .param("telefono", "12ab")
                        .param("correo", "ventas-arroba-valle"))
                .andExpect(view().name("compras/proveedor-form"))
                .andExpect(model().attributeHasFieldErrors("proveedor", "nit", "telefono", "correo"));
        verify(proveedores, never()).save(any());
    }

    @Test
    @DisplayName("SDD-08: editar cambia los datos del mismo proveedor")
    void editar() throws Exception {
        Proveedor p = proveedor(3L, "Granos del Valle");
        when(proveedores.findById(3L)).thenReturn(Optional.of(p));

        mvc.perform(post("/compras/proveedores/guardar").with(csrf())
                        .param("idProveedor", "3")
                        .param("nombre", "Granos del Valle S.A.S.")
                        .param("nit", "900123456-7")
                        .param("telefono", "6076912000")
                        .param("correo", "Ventas@GranosValle.TEST")
                        .param("direccion", "Calle 45 # 12-30"))
                .andExpect(redirectedUrl("/compras/proveedores"))
                .andExpect(flash().attribute("aviso", "Cambios guardados: Granos del Valle S.A.S."));

        verify(proveedores).save(p);
        assertThat(p.getTelefono()).isEqualTo("6076912000");
        assertThat(p.getCorreo()).isEqualTo("ventas@granosvalle.test");
    }

    @Test
    @DisplayName("SDD-08: desactivar conserva el proveedor y su historial; se puede volver a activar")
    void inactivarYActivar() throws Exception {
        Proveedor p = proveedor(3L, "Granos del Valle");
        when(proveedores.findById(3L)).thenReturn(Optional.of(p));

        mvc.perform(post("/compras/proveedores/3/inactivar").with(csrf()))
                .andExpect(redirectedUrl("/compras/proveedores"));
        assertThat(p.isActivo()).isFalse();
        verify(proveedores, never()).delete(any());

        mvc.perform(post("/compras/proveedores/3/activar").with(csrf()))
                .andExpect(flash().attribute("aviso", "Proveedor activado: Granos del Valle"));
        assertThat(p.isActivo()).isTrue();
    }

    @Test
    @DisplayName("SDD-08: un proveedor que no existe responde 404")
    void noExiste() throws Exception {
        when(proveedores.findById(99L)).thenReturn(Optional.empty());
        mvc.perform(get("/compras/proveedores/99/editar")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("SDD-08: la búsqueda normaliza el texto y por defecto muestra los activos")
    void buscar() throws Exception {
        mvc.perform(get("/compras/proveedores").param("q", "  VALLE "))
                .andExpect(status().isOk())
                .andExpect(view().name("compras/proveedores"));
        verify(proveedores).buscar("valle", true);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("SDD-08: el Administrador también entra a proveedores")
    void adminEntra() throws Exception {
        mvc.perform(get("/compras/proveedores")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "BODEGUERO")
    @DisplayName("SDD-08: otros perfiles no administran proveedores")
    void otrosNo() throws Exception {
        mvc.perform(get("/compras/proveedores")).andExpect(status().isForbidden());
        mvc.perform(post("/compras/proveedores/3/inactivar").with(csrf())).andExpect(status().isForbidden());
    }
}

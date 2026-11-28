package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.SeguridadConfig;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Recuperación de clave (SDD-04/05). El correo es simulado: ninguna prueba envía correos reales.
 * La URL base es fija para comprobar que el enlace no depende de la cabecera Host.
 */
@WebMvcTest(controllers = RecuperacionController.class)
@Import(SeguridadConfig.class)
@TestPropertySource(properties = {"app.url-base=https://timonweb.prueba", "spring.mail.username=no-responder@timonweb.prueba"})
class RecuperacionControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private PasswordEncoder codificador;

    @MockitoBean private UsuarioRepository usuarios;
    @MockitoBean private JavaMailSender correo;

    private static Usuario cliente() {
        Usuario u = new Usuario();
        u.setNombreCompleto("Laura Méndez");
        u.setCorreo("laura@correo.test");
        u.setRol(new Rol(Rol.CLIENTE, "Cliente"));
        return u;
    }

    private static String huella(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("SDD-04: con cuenta activa se envía un enlace y en la base solo queda la huella del token")
    void enviaEnlace() throws Exception {
        Usuario u = cliente();
        when(usuarios.findByCorreoIgnoreCase("laura@correo.test")).thenReturn(Optional.of(u));

        mvc.perform(post("/recuperar").with(csrf()).header("Host", "sitio-falso.test")
                        .param("correoUsuario", " Laura@Correo.test "))
                .andExpect(view().name("recuperar"))
                .andExpect(model().attribute("enviado", true));

        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(mensaje.capture());
        assertThat(mensaje.getValue().getTo()).containsExactly("laura@correo.test");

        Matcher m = Pattern.compile("https://timonweb\\.prueba/restablecer\\?token=([A-Za-z0-9_-]{43})")
                .matcher(mensaje.getValue().getText());
        assertThat(m.find()).as("el enlace usa la URL fija, no la cabecera Host").isTrue();
        assertThat(mensaje.getValue().getText()).doesNotContain("sitio-falso.test");

        String token = m.group(1);
        assertThat(u.getTokenRecuperacion()).isEqualTo(huella(token)).isNotEqualTo(token);
        assertThat(u.getTokenExpiracion()).isBetween(LocalDateTime.now().plusMinutes(29), LocalDateTime.now().plusMinutes(31));
    }

    @Test
    @DisplayName("SDD-04: un correo sin cuenta recibe la misma respuesta, sin enviar nada")
    void respuestaNeutra() throws Exception {
        mvc.perform(post("/recuperar").with(csrf()).param("correoUsuario", "nadie@correo.test"))
                .andExpect(view().name("recuperar"))
                .andExpect(model().attribute("enviado", true));

        verify(correo, never()).send(any(SimpleMailMessage.class));
        verify(usuarios, never()).save(any());
    }

    @Test
    @DisplayName("SDD-04: si el correo falla, la pantalla no lo delata")
    void falloDeCorreoNoSeDelata() throws Exception {
        when(usuarios.findByCorreoIgnoreCase("laura@correo.test")).thenReturn(Optional.of(cliente()));
        doThrow(new MailSendException("SMTP caído")).when(correo).send(any(SimpleMailMessage.class));

        mvc.perform(post("/recuperar").with(csrf()).param("correoUsuario", "laura@correo.test"))
                .andExpect(model().attribute("enviado", true))
                .andExpect(model().attributeDoesNotExist("errorCorreo"));
    }

    @Test
    @DisplayName("SDD-05: un token válido cambia la clave y se borra para que no se use dos veces")
    void restablecer() throws Exception {
        Usuario u = cliente();
        u.setTokenRecuperacion(huella("token-de-prueba"));
        u.setTokenExpiracion(LocalDateTime.now().plusMinutes(10));
        when(usuarios.findByTokenRecuperacion(huella("token-de-prueba"))).thenReturn(Optional.of(u));

        mvc.perform(post("/restablecer").with(csrf())
                        .param("token", "token-de-prueba")
                        .param("clave", "NuevaClave1")
                        .param("confirmarClave", "NuevaClave1"))
                .andExpect(redirectedUrl("/login?restablecida"));

        assertThat(codificador.matches("NuevaClave1", u.getPasswordHash())).isTrue();
        assertThat(u.getTokenRecuperacion()).isNull();
        assertThat(u.getTokenExpiracion()).isNull();
    }

    @Test
    @DisplayName("SDD-05: un token vencido o de una cuenta inactiva no sirve")
    void tokenVencidoOInactivo() throws Exception {
        Usuario vencido = cliente();
        vencido.setTokenExpiracion(LocalDateTime.now().minusMinutes(1));
        when(usuarios.findByTokenRecuperacion(huella("vencido"))).thenReturn(Optional.of(vencido));

        Usuario inactivo = cliente();
        inactivo.setActivo(false);
        inactivo.setTokenExpiracion(LocalDateTime.now().plusMinutes(10));
        when(usuarios.findByTokenRecuperacion(huella("inactivo"))).thenReturn(Optional.of(inactivo));

        for (String token : new String[]{"vencido", "inactivo", "no-existe"}) {
            mvc.perform(get("/restablecer").param("token", token))
                    .andExpect(model().attribute("enlaceInvalido", true));
        }
        mvc.perform(post("/restablecer").with(csrf()).param("token", "vencido")
                        .param("clave", "NuevaClave1").param("confirmarClave", "NuevaClave1"))
                .andExpect(model().attribute("enlaceInvalido", true));
        verify(usuarios, never()).save(any());
        verify(usuarios, never()).findByCorreoIgnoreCase(anyString());
    }
}

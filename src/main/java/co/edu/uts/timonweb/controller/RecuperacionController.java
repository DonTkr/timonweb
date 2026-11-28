package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.form.RestablecerForm;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * Recuperación de contraseña por correo (SDD-04) y restablecimiento con token temporal (SDD-05).
 *
 * El token viaja solo en el enlace del correo. En la base se guarda su huella SHA-256,
 * así que quien lea la tabla usuarios no puede usar el enlace. Vence a los 30 minutos
 * y se borra en cuanto se usa.
 */
@Controller
public class RecuperacionController {

    private static final Logger log = LoggerFactory.getLogger(RecuperacionController.class);
    static final int MINUTOS_VIGENCIA = 30;
    private static final SecureRandom AZAR = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;
    private final JavaMailSender correo;
    private final String remitente;
    private final String urlBase;

    public RecuperacionController(UsuarioRepository usuarios, PasswordEncoder codificador, JavaMailSender correo,
                                  @Value("${spring.mail.username:}") String remitente,
                                  @Value("${app.url-base}") String urlBase) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        this.correo = correo;
        this.remitente = remitente;
        this.urlBase = urlBase;
    }

    @GetMapping("/recuperar")
    public String formularioRecuperar() {
        return "recuperar";
    }

    @PostMapping("/recuperar")
    public String recuperar(@RequestParam(defaultValue = "") String correoUsuario, Model model) {
        String direccion = correoUsuario.trim().toLowerCase(Locale.ROOT);
        model.addAttribute("correoUsuario", direccion);
        if (!direccion.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            model.addAttribute("errorCorreo", "Escribe un correo válido, por ejemplo nombre@correo.com.");
            return "recuperar";
        }

        Optional<Usuario> encontrado = usuarios.findByCorreoIgnoreCase(direccion).filter(Usuario::isActivo);
        if (encontrado.isPresent()) {
            Usuario u = encontrado.get();
            String token = nuevoToken();
            u.setTokenRecuperacion(huella(token));
            u.setTokenExpiracion(LocalDateTime.now().plusMinutes(MINUTOS_VIGENCIA));
            usuarios.save(u);
            try {
                enviarEnlace(u, token);
            } catch (MailException e) {
                // Solo queda en el registro del servidor: si la pantalla mostrara el fallo,
                // delataría que ese correo sí tiene cuenta.
                log.error("No se pudo enviar el correo de recuperación a {}", u.getCorreo(), e);
            }
        }
        // Mismo mensaje exista o no la cuenta: así nadie puede averiguar qué correos están registrados.
        model.addAttribute("enviado", true);
        return "recuperar";
    }

    @GetMapping("/restablecer")
    public String formularioRestablecer(@RequestParam(defaultValue = "") String token, Model model) {
        if (usuarioConToken(token).isEmpty()) {
            model.addAttribute("enlaceInvalido", true);
            return "restablecer";
        }
        RestablecerForm form = new RestablecerForm();
        form.setToken(token);
        model.addAttribute("restablecer", form);
        return "restablecer";
    }

    @PostMapping("/restablecer")
    public String restablecer(@Valid @ModelAttribute("restablecer") RestablecerForm form, BindingResult errores,
                              Model model) {
        Optional<Usuario> encontrado = usuarioConToken(form.getToken());
        if (encontrado.isEmpty()) {
            model.addAttribute("enlaceInvalido", true);
            return "restablecer";
        }
        if (errores.hasErrors()) {
            return "restablecer";
        }
        Usuario u = encontrado.get();
        u.setPasswordHash(codificador.encode(form.getClave()));
        u.setTokenRecuperacion(null);
        u.setTokenExpiracion(null);
        usuarios.save(u);
        return "redirect:/login?restablecida";
    }

    /** Usuario activo cuyo token coincide y sigue vigente (menos de 30 minutos). */
    private Optional<Usuario> usuarioConToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return usuarios.findByTokenRecuperacion(huella(token))
                .filter(Usuario::isActivo)
                .filter(u -> u.getTokenExpiracion() != null && u.getTokenExpiracion().isAfter(LocalDateTime.now()));
    }

    private void enviarEnlace(Usuario u, String token) {
        String enlace = UriComponentsBuilder.fromUriString(urlBase)
                .path("/restablecer").queryParam("token", token).toUriString();

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(u.getCorreo());
        mensaje.setSubject("Restablece tu contraseña de TimónWeb");
        mensaje.setText("""
                Hola, %s:

                Recibimos una solicitud para restablecer la contraseña de tu cuenta en TimónWeb, \
                del Minimercado El Ancla.

                Abre este enlace para elegir una nueva contraseña:
                %s

                El enlace vence en %d minutos y solo sirve una vez.

                Si no pediste este cambio, ignora este correo: tu contraseña actual sigue funcionando.

                Minimercado El Ancla
                """.formatted(u.getNombreCompleto(), enlace, MINUTOS_VIGENCIA));
        correo.send(mensaje);
    }

    /** 32 bytes al azar en Base64 URL: 43 caracteres que se pueden poner en un enlace. */
    private static String nuevoToken() {
        byte[] bytes = new byte[32];
        AZAR.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Huella SHA-256 en hexadecimal (64 caracteres, cabe en token_recuperacion). */
    private static String huella(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}

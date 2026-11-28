package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.form.RegistroForm;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.RolRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * Registro público de clientes (SDD-01) con bloqueo de correo duplicado (SDD-02).
 * Usa los repositorios JPA directamente (sin capa de servicios).
 */
@Controller
public class RegistroController {

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder codificador;

    public RegistroController(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.codificador = codificador;
    }

    @GetMapping("/registro")
    public String formulario(Model model) {
        model.addAttribute("registro", new RegistroForm());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("registro") RegistroForm form,
                            BindingResult errores, Model model) {
        String correo = form.getCorreo(); // el formulario ya lo entrega sin espacios y en minúsculas

        if (!errores.hasFieldErrors("correo") && usuarios.existsByCorreoIgnoreCase(correo)) {
            model.addAttribute("correoDuplicado", true);
            return "registro";
        }
        if (errores.hasErrors()) {
            return "registro";
        }

        Rol cliente = roles.findByNombreRol(Rol.CLIENTE)
                .orElseThrow(() -> new IllegalStateException("Falta el rol CLIENTE en la base de datos"));

        Usuario u = new Usuario();
        u.setNombreCompleto(form.getNombreCompleto());
        u.setDocumento(form.getDocumento());
        u.setTelefono(form.getTelefono() == null || form.getTelefono().isEmpty() ? null : form.getTelefono());
        u.setCorreo(correo);
        u.setPasswordHash(codificador.encode(form.getClave()));
        u.setRol(cliente);

        try {
            usuarios.save(u);
        } catch (DataIntegrityViolationException e) {
            // Dos registros simultáneos con el mismo correo: la restricción UNIQUE de la tabla decide.
            model.addAttribute("correoDuplicado", true);
            return "registro";
        }
        return "redirect:/login?registrado";
    }
}

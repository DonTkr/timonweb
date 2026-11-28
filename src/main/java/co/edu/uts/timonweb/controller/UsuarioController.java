package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.form.UsuarioForm;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.RolRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * CRUD de usuarios y asignación de los 5 roles (SDD-07). Solo el Administrador.
 * Los usuarios no se borran: se inactivan. Llama a los repositorios JPA directamente.
 */
@Controller
@RequestMapping("/admin/usuarios")
public class UsuarioController {

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final PasswordEncoder codificador;

    public UsuarioController(UsuarioRepository usuarios, RolRepository roles, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.codificador = codificador;
    }

    @GetMapping
    public String listar(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "") String rol,
                         @RequestParam(defaultValue = "activos") String estado,
                         Model model) {
        model.addAttribute("lista", usuarios.buscar(Filtros.texto(q), rol, Filtros.estado(estado)));
        model.addAttribute("roles", roles.findAll());
        model.addAttribute("q", q);
        model.addAttribute("rol", rol);
        model.addAttribute("estado", estado);
        return "admin/usuarios";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        return formulario(new UsuarioForm(), model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        return formulario(UsuarioForm.desde(buscar(id)), model);
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("usuario") UsuarioForm form, BindingResult errores,
                          Authentication auth, Model model, RedirectAttributes aviso) {
        Usuario u = form.isNuevo() ? new Usuario() : buscar(form.getIdUsuario());
        Rol rol = form.getIdRol() == null ? null : roles.findById(form.getIdRol()).orElse(null);

        if (form.getIdRol() != null && rol == null) {
            errores.rejectValue("idRol", "rol", "Elige uno de los roles de la lista.");
        }
        if (form.isNuevo() && (form.getClave() == null || form.getClave().isEmpty())) {
            errores.rejectValue("clave", "obligatoria", "Escribe una contraseña para el usuario nuevo.");
        }
        if (!errores.hasFieldErrors("correo") && correoOcupado(form)) {
            errores.rejectValue("correo", "duplicado", "Ya existe otro usuario con ese correo.");
        }
        // Un administrador no puede quitarse a sí mismo el rol: se quedaría sin acceso.
        if (!form.isNuevo() && esUno(u, auth) && rol != null && !Rol.ADMIN.equals(rol.getNombreRol())) {
            errores.rejectValue("idRol", "propio", "No puedes quitarte el rol de Administrador a ti mismo.");
        }
        if (errores.hasErrors()) {
            return formulario(form, model);
        }

        u.setNombreCompleto(form.getNombreCompleto());
        u.setDocumento(vacioANulo(form.getDocumento()));
        u.setTelefono(vacioANulo(form.getTelefono()));
        u.setCorreo(form.getCorreo());
        u.setRol(rol);
        if (form.getClave() != null && !form.getClave().isEmpty()) {
            u.setPasswordHash(codificador.encode(form.getClave()));
        }

        try {
            usuarios.save(u);
        } catch (DataIntegrityViolationException e) {
            errores.rejectValue("correo", "duplicado", "Ya existe otro usuario con ese correo.");
            return formulario(form, model);
        }
        aviso.addFlashAttribute("aviso", (form.isNuevo() ? "Usuario creado: " : "Cambios guardados: ") + u.getNombreCompleto());
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/{id}/inactivar")
    public String inactivar(@PathVariable Long id, Authentication auth, RedirectAttributes aviso) {
        Usuario u = buscar(id);
        if (esUno(u, auth)) {
            aviso.addFlashAttribute("error", "No puedes inactivar tu propia cuenta.");
            return "redirect:/admin/usuarios";
        }
        u.setActivo(false);
        usuarios.save(u);
        aviso.addFlashAttribute("aviso", "Usuario inactivado: " + u.getNombreCompleto() + ". Ya no puede iniciar sesión.");
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/{id}/activar")
    public String activar(@PathVariable Long id, RedirectAttributes aviso) {
        Usuario u = buscar(id);
        u.setActivo(true);
        usuarios.save(u);
        aviso.addFlashAttribute("aviso", "Usuario activado: " + u.getNombreCompleto());
        return "redirect:/admin/usuarios";
    }

    private String formulario(UsuarioForm form, Model model) {
        model.addAttribute("usuario", form);
        model.addAttribute("roles", roles.findAll());
        return "admin/usuario-form";
    }

    private boolean correoOcupado(UsuarioForm form) {
        return form.isNuevo()
                ? usuarios.existsByCorreoIgnoreCase(form.getCorreo())
                : usuarios.existsByCorreoIgnoreCaseAndIdUsuarioNot(form.getCorreo(), form.getIdUsuario());
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> Filtros.noEncontrado("El usuario"));
    }

    private static boolean esUno(Usuario u, Authentication auth) {
        return u.getCorreo() != null && u.getCorreo().equalsIgnoreCase(auth.getName());
    }

    private static String vacioANulo(String valor) {
        return valor == null || valor.isEmpty() ? null : valor;
    }
}

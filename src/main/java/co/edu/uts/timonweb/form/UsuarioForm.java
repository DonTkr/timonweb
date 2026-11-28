package co.edu.uts.timonweb.form;

import co.edu.uts.timonweb.model.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Formulario del CRUD de usuarios (SDD-07). La clave es obligatoria al crear;
 * al editar, si se deja vacía se conserva la actual (lo decide el controlador).
 */
public class UsuarioForm {

    private Long idUsuario;

    @NotBlank(message = "Escribe el nombre completo.")
    @Size(min = 3, max = 120, message = "El nombre debe tener entre 3 y 120 caracteres.")
    private String nombreCompleto;

    @Pattern(regexp = "^$|\\d{5,20}", message = "El documento debe tener solo números, entre 5 y 20 dígitos.")
    private String documento;

    @Pattern(regexp = "^$|\\d{7,15}", message = "El teléfono debe tener solo números, entre 7 y 15 dígitos.")
    private String telefono;

    @NotBlank(message = "Escribe el correo.")
    @Email(message = "Escribe un correo válido, por ejemplo nombre@correo.com.")
    @Size(max = 120, message = "El correo no puede pasar de 120 caracteres.")
    private String correo;

    @NotNull(message = "Elige el rol.")
    private Long idRol;

    @Size(max = 72, message = "La contraseña no puede pasar de 72 caracteres.")
    @Pattern(regexp = "^$|^(?=.*[A-Za-zÁÉÍÓÚáéíóúÑñ])(?=.*\\d).{8,}$",
             message = "La contraseña debe tener mínimo 8 caracteres, con al menos una letra y un número.")
    private String clave;

    public static UsuarioForm desde(Usuario u) {
        UsuarioForm f = new UsuarioForm();
        f.idUsuario = u.getIdUsuario();
        f.nombreCompleto = u.getNombreCompleto();
        f.documento = u.getDocumento();
        f.telefono = u.getTelefono();
        f.correo = u.getCorreo();
        f.idRol = u.getRol().getIdRol();
        return f;
    }

    public boolean isNuevo() { return idUsuario == null; }

    private static String limpio(String valor) { return valor == null ? null : valor.trim(); }

    public Long getIdUsuario() { return idUsuario; }
    public void setIdUsuario(Long idUsuario) { this.idUsuario = idUsuario; }

    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = limpio(nombreCompleto); }

    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = limpio(documento); }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = limpio(telefono); }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) {
        this.correo = correo == null ? null : correo.trim().toLowerCase(Locale.ROOT);
    }

    public Long getIdRol() { return idRol; }
    public void setIdRol(Long idRol) { this.idRol = idRol; }

    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }
}

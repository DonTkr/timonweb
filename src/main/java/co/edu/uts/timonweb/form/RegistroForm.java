package co.edu.uts.timonweb.form;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos del formulario público de registro de clientes (SDD-01).
 * La clave llega en texto plano solo hasta el controlador, que la guarda encriptada.
 */
public class RegistroForm {

    @NotBlank(message = "Escribe tu nombre completo.")
    @Size(min = 3, max = 120, message = "El nombre debe tener entre 3 y 120 caracteres.")
    private String nombreCompleto;

    @NotBlank(message = "Escribe tu número de documento.")
    @Pattern(regexp = "\\d{5,20}", message = "El documento debe tener solo números, entre 5 y 20 dígitos.")
    private String documento;

    @Pattern(regexp = "^$|\\d{7,15}", message = "El teléfono debe tener solo números, entre 7 y 15 dígitos.")
    private String telefono;

    @NotBlank(message = "Escribe tu correo.")
    @Email(message = "Escribe un correo válido, por ejemplo nombre@correo.com.")
    @Size(max = 120, message = "El correo no puede pasar de 120 caracteres.")
    private String correo;

    @NotBlank(message = "Escribe una contraseña.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    @Pattern(regexp = "^(?=.*[A-Za-zÁÉÍÓÚáéíóúÑñ])(?=.*\\d).*$",
             message = "La contraseña debe tener al menos una letra y un número.")
    private String clave;

    @NotBlank(message = "Repite la contraseña.")
    private String confirmarClave;

    @AssertTrue(message = "Las contraseñas no coinciden.")
    public boolean isClavesCoinciden() {
        return clave == null || clave.equals(confirmarClave);
    }

    // Los setters limpian espacios (y el correo pasa a minúsculas) antes de validar.
    private static String limpio(String valor) {
        return valor == null ? null : valor.trim();
    }

    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = limpio(nombreCompleto); }

    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = limpio(documento); }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = limpio(telefono); }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) {
        this.correo = correo == null ? null : correo.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }

    public String getConfirmarClave() { return confirmarClave; }
    public void setConfirmarClave(String confirmarClave) { this.confirmarClave = confirmarClave; }
}

package co.edu.uts.timonweb.form;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Nueva contraseña con el token que llegó por correo (SDD-05). Mismas reglas que el registro. */
public class RestablecerForm {

    @NotBlank
    private String token;

    @NotBlank(message = "Escribe la nueva contraseña.")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    @Pattern(regexp = "^(?=.*[A-Za-zÁÉÍÓÚáéíóúÑñ])(?=.*\\d).*$",
             message = "La contraseña debe tener al menos una letra y un número.")
    private String clave;

    @NotBlank(message = "Repite la nueva contraseña.")
    private String confirmarClave;

    @AssertTrue(message = "Las contraseñas no coinciden.")
    public boolean isClavesCoinciden() {
        return clave == null || clave.equals(confirmarClave);
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }

    public String getConfirmarClave() { return confirmarClave; }
    public void setConfirmarClave(String confirmarClave) { this.confirmarClave = confirmarClave; }
}

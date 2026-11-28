package co.edu.uts.timonweb.form;

import co.edu.uts.timonweb.model.Proveedor;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/** Formulario del CRUD de proveedores (SDD-08). Solo el nombre es obligatorio. */
public class ProveedorForm {

    private Long idProveedor;

    @NotBlank(message = "Escribe el nombre del proveedor.")
    @Size(max = 120, message = "El nombre no puede pasar de 120 caracteres.")
    private String nombre;

    @Pattern(regexp = "^$|[0-9]{5,15}(-[0-9])?", message = "Escribe el NIT con números y, si tiene, el dígito de verificación: 900123456-7.")
    private String nit;

    @Pattern(regexp = "^$|\\d{7,15}", message = "El teléfono debe tener solo números, entre 7 y 15 dígitos.")
    private String telefono;

    @Email(message = "Escribe un correo válido, por ejemplo ventas@proveedor.com.")
    @Size(max = 120, message = "El correo no puede pasar de 120 caracteres.")
    private String correo;

    @Size(max = 200, message = "La dirección no puede pasar de 200 caracteres.")
    private String direccion;

    public static ProveedorForm desde(Proveedor p) {
        ProveedorForm f = new ProveedorForm();
        f.idProveedor = p.getIdProveedor();
        f.nombre = p.getNombre();
        f.nit = p.getNit();
        f.telefono = p.getTelefono();
        f.correo = p.getCorreo();
        f.direccion = p.getDireccion();
        return f;
    }

    /** Copia los datos del formulario a la entidad; los campos vacíos quedan nulos. */
    public void copiarA(Proveedor p) {
        p.setNombre(nombre);
        p.setNit(vacioANulo(nit));
        p.setTelefono(vacioANulo(telefono));
        p.setCorreo(vacioANulo(correo));
        p.setDireccion(vacioANulo(direccion));
    }

    public boolean isNuevo() { return idProveedor == null; }

    private static String limpio(String valor) { return valor == null ? null : valor.trim(); }
    private static String vacioANulo(String valor) { return valor == null || valor.isEmpty() ? null : valor; }

    public Long getIdProveedor() { return idProveedor; }
    public void setIdProveedor(Long idProveedor) { this.idProveedor = idProveedor; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = limpio(nombre); }

    public String getNit() { return nit; }
    public void setNit(String nit) { this.nit = limpio(nit); }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = limpio(telefono); }

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) {
        this.correo = correo == null ? null : correo.trim().toLowerCase(Locale.ROOT);
    }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = limpio(direccion); }
}

package co.edu.uts.timonweb.form;

import co.edu.uts.timonweb.model.Categoria;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulario de categorías de producto (SDD-09). */
public class CategoriaForm {

    private Long idCategoria;

    @NotBlank(message = "Escribe el nombre de la categoría.")
    @Size(max = 80, message = "El nombre no puede pasar de 80 caracteres.")
    private String nombre;

    public static CategoriaForm desde(Categoria c) {
        CategoriaForm f = new CategoriaForm();
        f.idCategoria = c.getIdCategoria();
        f.nombre = c.getNombre();
        return f;
    }

    public boolean isNuevo() { return idCategoria == null; }

    public Long getIdCategoria() { return idCategoria; }
    public void setIdCategoria(Long idCategoria) { this.idCategoria = idCategoria; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre == null ? null : nombre.trim(); }
}

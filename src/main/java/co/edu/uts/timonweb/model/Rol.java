package co.edu.uts.timonweb.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Rol de usuario. El sistema maneja exactamente cinco:
 * ADMIN, CAJERO, BODEGUERO, COMPRAS y CLIENTE.
 */
@Entity
@Table(name = "roles")
public class Rol {

    public static final String ADMIN = "ADMIN";
    public static final String CAJERO = "CAJERO";
    public static final String BODEGUERO = "BODEGUERO";
    public static final String COMPRAS = "COMPRAS";
    public static final String CLIENTE = "CLIENTE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idRol;

    @Column(nullable = false, unique = true, length = 20)
    private String nombreRol;

    @Column(length = 200)
    private String descripcion;

    protected Rol() {
    }

    public Rol(String nombreRol, String descripcion) {
        this.nombreRol = nombreRol;
        this.descripcion = descripcion;
    }

    public Long getIdRol() { return idRol; }

    public String getNombreRol() { return nombreRol; }
    public void setNombreRol(String nombreRol) { this.nombreRol = nombreRol; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
}

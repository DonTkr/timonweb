package co.edu.uts.timonweb.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Una línea del conteo: stock del sistema en ese momento contra unidades contadas. */
@Entity
@Table(name = "conteos_detalle")
public class ConteoDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDetalle;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_conteo", nullable = false)
    private ConteoFisico conteo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Column(nullable = false)
    private int cantidadSistema;

    @Column(nullable = false)
    private int cantidadContada;

    protected ConteoDetalle() {
    }

    public ConteoDetalle(Producto producto, int cantidadSistema, int cantidadContada) {
        if (cantidadContada < 0) {
            throw new ReglaNegocioException("La cantidad contada de " + producto.getNombre() + " no puede ser negativa.");
        }
        this.producto = producto;
        this.cantidadSistema = cantidadSistema;
        this.cantidadContada = cantidadContada;
    }

    /** Positivo: sobran unidades. Negativo: faltan. */
    public int getDiferencia() { return cantidadContada - cantidadSistema; }

    void setConteo(ConteoFisico conteo) { this.conteo = conteo; }

    public Long getIdDetalle() { return idDetalle; }
    public Producto getProducto() { return producto; }
    public int getCantidadSistema() { return cantidadSistema; }
    public int getCantidadContada() { return cantidadContada; }
}

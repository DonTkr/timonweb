package co.edu.uts.timonweb.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Línea de una orden de compra: lo pedido, lo recibido hasta ahora y el costo pactado. */
@Entity
@Table(name = "compras_detalle")
public class CompraDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDetalle;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_compra", nullable = false)
    private Compra compra;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Column(nullable = false)
    private int cantidadPedida;

    @Column(nullable = false)
    private int cantidadRecibida = 0;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal costoUnitario;

    protected CompraDetalle() {
    }

    public CompraDetalle(Producto producto, int cantidadPedida, BigDecimal costoUnitario) {
        this.producto = producto;
        this.cantidadPedida = cantidadPedida;
        this.costoUnitario = costoUnitario;
    }

    public int getPendiente() {
        return cantidadPedida - cantidadRecibida;
    }

    /** Registra unidades recibidas; no se puede recibir más de lo pendiente. */
    public void recibir(int cantidad) {
        if (cantidad < 0 || cantidad > getPendiente()) {
            throw new ReglaNegocioException("De " + producto.getNombre() + " faltan por recibir "
                    + getPendiente() + " unidades; no se pueden registrar " + cantidad + ".");
        }
        cantidadRecibida += cantidad;
    }

    public BigDecimal getSubtotal() {
        return costoUnitario.multiply(BigDecimal.valueOf(cantidadPedida));
    }

    void setCompra(Compra compra) { this.compra = compra; }

    public Long getIdDetalle() { return idDetalle; }
    public Compra getCompra() { return compra; }
    public Producto getProducto() { return producto; }
    public int getCantidadPedida() { return cantidadPedida; }
    public int getCantidadRecibida() { return cantidadRecibida; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
}

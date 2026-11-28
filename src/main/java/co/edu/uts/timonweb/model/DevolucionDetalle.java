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

/** Unidades devueltas de una línea de venta, separadas en buen estado y dañadas. */
@Entity
@Table(name = "devoluciones_detalle")
public class DevolucionDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDetalle;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_devolucion", nullable = false)
    private Devolucion devolucion;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_venta_detalle", nullable = false)
    private VentaDetalle ventaDetalle;

    /** Vuelven al stock. */
    @Column(nullable = false)
    private int cantidadBuenEstado;

    /** No vuelven al stock. */
    @Column(nullable = false)
    private int cantidadDanada;

    protected DevolucionDetalle() {
    }

    public DevolucionDetalle(VentaDetalle ventaDetalle, int cantidadBuenEstado, int cantidadDanada) {
        if (cantidadBuenEstado < 0 || cantidadDanada < 0) {
            throw new ReglaNegocioException("Las cantidades devueltas no pueden ser negativas.");
        }
        this.ventaDetalle = ventaDetalle;
        this.cantidadBuenEstado = cantidadBuenEstado;
        this.cantidadDanada = cantidadDanada;
    }

    public int getTotal() { return cantidadBuenEstado + cantidadDanada; }

    /** Se reembolsa el precio pagado por todas las unidades devueltas. */
    public BigDecimal getReembolso() {
        return ventaDetalle.getPrecioUnitario().multiply(BigDecimal.valueOf(getTotal()));
    }

    void setDevolucion(Devolucion devolucion) { this.devolucion = devolucion; }

    public Long getIdDetalle() { return idDetalle; }
    public VentaDetalle getVentaDetalle() { return ventaDetalle; }
    public int getCantidadBuenEstado() { return cantidadBuenEstado; }
    public int getCantidadDanada() { return cantidadDanada; }
}

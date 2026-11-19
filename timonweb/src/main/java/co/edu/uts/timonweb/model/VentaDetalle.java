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

/** Línea vendida. Guarda precio e IVA del momento y cuántas unidades se han devuelto. */
@Entity
@Table(name = "ventas_detalle")
public class VentaDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idDetalle;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_venta", nullable = false)
    private Venta venta;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Column(nullable = false)
    private int cantidad;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentajeIva;

    @Column(nullable = false)
    private int cantidadDevuelta = 0;

    /** Costo de referencia del producto al vender: permite calcular el margen (SDD-25). */
    @Column(precision = 12, scale = 2)
    private BigDecimal costoUnitario;

    protected VentaDetalle() {
    }

    public VentaDetalle(Producto producto, int cantidad) {
        this.producto = producto;
        this.cantidad = cantidad;
        this.precioUnitario = producto.getPrecioVenta();
        this.porcentajeIva = producto.getPorcentajeIva();
        this.costoUnitario = producto.getCostoReferencia();
    }

    public BigDecimal getSubtotal() {
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }

    /** IVA contenido en el subtotal: subtotal − subtotal / (1 + tarifa). */
    public BigDecimal getIva() {
        if (porcentajeIva == null || porcentajeIva.signum() == 0) return BigDecimal.ZERO;
        BigDecimal factor = BigDecimal.ONE.add(porcentajeIva.movePointLeft(2));
        return getSubtotal().subtract(getSubtotal().divide(factor, 2, java.math.RoundingMode.HALF_UP));
    }

    /** Unidades que siguen en manos del cliente (vendidas menos devueltas). */
    public int getCantidadNeta() { return cantidad - cantidadDevuelta; }

    public BigDecimal getCostoUnitario() { return costoUnitario; }

    public int getDevolvible() {
        return cantidad - cantidadDevuelta;
    }

    /** Suma unidades devueltas; nunca más de lo vendido (SDD-20). */
    public void devolver(int unidades) {
        if (unidades <= 0) {
            throw new ReglaNegocioException("La cantidad a devolver de " + producto.getNombre() + " debe ser mayor que cero.");
        }
        if (unidades > getDevolvible()) {
            int quedan = getDevolvible();
            throw new ReglaNegocioException("De " + producto.getNombre() + " se vendieron " + cantidad
                    + " y ya se devolvieron " + cantidadDevuelta + ": "
                    + (quedan == 0 ? "no queda nada por devolver." : quedan == 1 ? "solo queda 1 por devolver."
                    : "solo quedan " + quedan + " por devolver."));
        }
        cantidadDevuelta += unidades;
    }

    void setVenta(Venta venta) { this.venta = venta; }

    public Long getIdDetalle() { return idDetalle; }
    public Venta getVenta() { return venta; }
    public Producto getProducto() { return producto; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getPorcentajeIva() { return porcentajeIva; }
    public int getCantidadDevuelta() { return cantidadDevuelta; }
}

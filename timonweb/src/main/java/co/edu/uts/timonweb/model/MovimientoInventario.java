package co.edu.uts.timonweb.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Línea del kardex: cada cambio de existencias de un producto, con el saldo que dejó.
 * Es el único camino para cambiar el stock (ver {@link #registrar}).
 */
@Entity
@Table(name = "movimientos_inventario", indexes = @Index(name = "ix_movimiento_producto", columnList = "id_producto, fecha"))
public class MovimientoInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idMovimiento;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TipoMovimiento tipo;

    /** Positivo si entra mercancía, negativo si sale. */
    @Column(nullable = false)
    private int cantidad;

    @Column(nullable = false)
    private int saldoResultante;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    /** Documento que originó el movimiento, p. ej. "OC-00012" o "V-000045". */
    @Column(length = 30)
    private String referencia;

    @Column(length = 200)
    private String detalle;

    protected MovimientoInventario() {
    }

    /**
     * Cambia el stock del producto y devuelve el movimiento listo para guardar.
     * Si el cambio dejaría saldo negativo, lanza ReglaNegocioException.
     */
    public static MovimientoInventario registrar(Producto producto, TipoMovimiento tipo, int cantidad,
                                                 Usuario usuario, String referencia, String detalle) {
        MovimientoInventario m = new MovimientoInventario();
        m.producto = producto;
        m.tipo = tipo;
        m.cantidad = cantidad;
        m.saldoResultante = producto.moverStock(cantidad);
        m.fecha = LocalDateTime.now();
        m.usuario = usuario;
        m.referencia = referencia;
        m.detalle = detalle;
        return m;
    }

    public Long getIdMovimiento() { return idMovimiento; }
    public Producto getProducto() { return producto; }
    public TipoMovimiento getTipo() { return tipo; }
    public int getCantidad() { return cantidad; }
    public int getSaldoResultante() { return saldoResultante; }
    public LocalDateTime getFecha() { return fecha; }
    public Usuario getUsuario() { return usuario; }
    public String getReferencia() { return referencia; }
    public String getDetalle() { return detalle; }
}

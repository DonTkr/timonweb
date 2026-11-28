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

/**
 * Producto del catálogo. El precio de venta ya incluye el IVA.
 * El stock solo cambia por movimientos de inventario y nunca puede quedar negativo.
 */
@Entity
@Table(name = "productos")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idProducto;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 120)
    private String nombre;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_categoria", nullable = false)
    private Categoria categoria;

    /** Precio al público con IVA incluido, en pesos. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precioVenta;

    /** Tarifa de IVA en porcentaje: 0, 5 o 19. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentajeIva = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2)
    private BigDecimal costoReferencia;

    @Column(nullable = false)
    private int stockActual = 0;

    @Column(nullable = false)
    private int stockMinimo = 0;

    @Column(nullable = false)
    private boolean activo = true;

    /** Proveedor habitual (opcional). */
    @ManyToOne
    @JoinColumn(name = "id_proveedor")
    private Proveedor proveedor;

    public Producto() {
    }

    public boolean isStockBajo() {
        return stockActual <= stockMinimo;
    }

    /**
     * Suma (positivo) o resta (negativo) existencias. Nunca deja el saldo en negativo:
     * si no alcanza, lanza ReglaNegocioException y la transacción se deshace.
     * Solo se llama desde MovimientoInventario.registrar, para que todo cambio quede en el kardex.
     */
    int moverStock(int cantidad) {
        int nuevo;
        try {
            nuevo = Math.addExact(stockActual, cantidad); // nunca se desborda en silencio
        } catch (ArithmeticException e) {
            throw new ReglaNegocioException("La cantidad de " + nombre + " supera el máximo permitido.");
        }
        if (nuevo < 0) {
            throw new ReglaNegocioException("No hay suficiente stock de " + nombre + ": hay "
                    + stockActual + (stockActual == 1 ? " unidad" : " unidades")
                    + " y se necesitan " + (-cantidad) + ".");
        }
        stockActual = nuevo;
        return nuevo;
    }

    public Long getIdProducto() { return idProducto; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }

    public BigDecimal getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(BigDecimal precioVenta) { this.precioVenta = precioVenta; }

    public BigDecimal getPorcentajeIva() { return porcentajeIva; }
    public void setPorcentajeIva(BigDecimal porcentajeIva) { this.porcentajeIva = porcentajeIva; }

    public BigDecimal getCostoReferencia() { return costoReferencia; }
    public void setCostoReferencia(BigDecimal costoReferencia) { this.costoReferencia = costoReferencia; }

    public int getStockActual() { return stockActual; }
    public void setStockActual(int stockActual) { this.stockActual = stockActual; }

    public int getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(int stockMinimo) { this.stockMinimo = stockMinimo; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }
}

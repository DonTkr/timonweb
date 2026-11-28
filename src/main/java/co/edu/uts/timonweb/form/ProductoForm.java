package co.edu.uts.timonweb.form;

import co.edu.uts.timonweb.model.Producto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Formulario del CRUD de productos (SDD-09).
 * El stock actual no está aquí: solo cambia con movimientos de inventario.
 * Precio, IVA y costo solo los toma el controlador cuando quien guarda es el Administrador.
 */
public class ProductoForm {

    private Long idProducto;

    @NotBlank(message = "Escribe el código del producto.")
    @Pattern(regexp = "[A-Za-z0-9-]{1,30}", message = "El código solo admite letras, números y guiones (máximo 30).")
    private String codigo;

    @NotBlank(message = "Escribe el nombre del producto.")
    @Size(max = 120, message = "El nombre no puede pasar de 120 caracteres.")
    private String nombre;

    @NotNull(message = "Elige la categoría.")
    private Long idCategoria;

    private Long idProveedor;

    @DecimalMin(value = "1", message = "El precio debe ser mayor que cero.")
    @Digits(integer = 10, fraction = 2, message = "Escribe el precio en pesos, por ejemplo 3200.")
    private BigDecimal precioVenta;

    private BigDecimal porcentajeIva = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "El costo no puede ser negativo.")
    @Digits(integer = 10, fraction = 2, message = "Escribe el costo en pesos, por ejemplo 2600.")
    private BigDecimal costoReferencia;

    @NotNull(message = "Escribe el stock mínimo.")
    @Min(value = 0, message = "El stock mínimo no puede ser negativo.")
    @Max(value = 100000, message = "El stock mínimo no puede pasar de 100.000.")
    private Integer stockMinimo = 0;

    public static ProductoForm desde(Producto p) {
        ProductoForm f = new ProductoForm();
        f.idProducto = p.getIdProducto();
        f.codigo = p.getCodigo();
        f.nombre = p.getNombre();
        f.idCategoria = p.getCategoria().getIdCategoria();
        f.idProveedor = p.getProveedor() == null ? null : p.getProveedor().getIdProveedor();
        // En pesos no hay centavos: 3200.00 se muestra como 3200 en el formulario.
        f.precioVenta = sinCentavos(p.getPrecioVenta());
        f.porcentajeIva = sinCentavos(p.getPorcentajeIva());
        f.costoReferencia = sinCentavos(p.getCostoReferencia());
        f.stockMinimo = p.getStockMinimo();
        return f;
    }

    public boolean isNuevo() { return idProducto == null; }

    private static BigDecimal sinCentavos(BigDecimal valor) {
        return valor == null ? null : valor.setScale(0, java.math.RoundingMode.HALF_UP);
    }

    private static String limpio(String valor) { return valor == null ? null : valor.trim(); }

    public Long getIdProducto() { return idProducto; }
    public void setIdProducto(Long idProducto) { this.idProducto = idProducto; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = limpio(codigo); }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = limpio(nombre); }

    public Long getIdCategoria() { return idCategoria; }
    public void setIdCategoria(Long idCategoria) { this.idCategoria = idCategoria; }

    public Long getIdProveedor() { return idProveedor; }
    public void setIdProveedor(Long idProveedor) { this.idProveedor = idProveedor; }

    public BigDecimal getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(BigDecimal precioVenta) { this.precioVenta = precioVenta; }

    public BigDecimal getPorcentajeIva() { return porcentajeIva; }
    public void setPorcentajeIva(BigDecimal porcentajeIva) { this.porcentajeIva = porcentajeIva; }

    public BigDecimal getCostoReferencia() { return costoReferencia; }
    public void setCostoReferencia(BigDecimal costoReferencia) { this.costoReferencia = costoReferencia; }

    public Integer getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(Integer stockMinimo) { this.stockMinimo = stockMinimo; }
}

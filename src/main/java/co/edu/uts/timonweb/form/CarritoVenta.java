package co.edu.uts.timonweb.form;

import co.edu.uts.timonweb.model.Producto;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Carrito del punto de venta, guardado en la sesión HTTP mientras el cajero arma la venta.
 * Los precios aquí son de referencia: al cobrar se vuelven a leer de la base.
 */
public class CarritoVenta implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
    public static final String ATRIBUTO = "carritoVenta";

    private final Map<Long, Linea> lineas = new LinkedHashMap<>();

    /** Suma la cantidad al producto (o lo agrega) y devuelve la cantidad total resultante. */
    public int agregar(Producto p, int cantidad) {
        Linea l = lineas.computeIfAbsent(p.getIdProducto(),
                id -> new Linea(id, p.getCodigo(), p.getNombre(), p.getPrecioVenta()));
        l.cantidad += cantidad;
        return l.cantidad;
    }

    public int cantidadDe(Long idProducto) {
        Linea l = lineas.get(idProducto);
        return l == null ? 0 : l.cantidad;
    }

    public void quitar(Long idProducto) { lineas.remove(idProducto); }
    public void vaciar() { lineas.clear(); }
    public boolean isVacio() { return lineas.isEmpty(); }
    public List<Linea> getLineas() { return new ArrayList<>(lineas.values()); }
    public int getUnidades() { return lineas.values().stream().mapToInt(Linea::getCantidad).sum(); }

    public BigDecimal getTotal() {
        return lineas.values().stream().map(Linea::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public static class Linea implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private final Long idProducto;
        private final String codigo;
        private final String nombre;
        private final BigDecimal precio;
        private int cantidad;

        Linea(Long idProducto, String codigo, String nombre, BigDecimal precio) {
            this.idProducto = idProducto;
            this.codigo = codigo;
            this.nombre = nombre;
            this.precio = precio;
        }

        public Long getIdProducto() { return idProducto; }
        public String getCodigo() { return codigo; }
        public String getNombre() { return nombre; }
        public BigDecimal getPrecio() { return precio; }
        public int getCantidad() { return cantidad; }
        public BigDecimal getSubtotal() { return precio.multiply(BigDecimal.valueOf(cantidad)); }
    }
}

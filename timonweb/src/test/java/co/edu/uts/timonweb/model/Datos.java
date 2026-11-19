package co.edu.uts.timonweb.model;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

/** Objetos de prueba en memoria. Ninguna prueba de dominio toca la base de datos. */
public final class Datos {

    private Datos() {
    }

    public static Producto producto(long id, String nombre, String precio, String iva, int stock) {
        Producto p = new Producto();
        ReflectionTestUtils.setField(p, "idProducto", id);
        p.setCodigo("P-" + id);
        p.setNombre(nombre);
        p.setCategoria(new Categoria("Despensa"));
        p.setPrecioVenta(new BigDecimal(precio));
        p.setPorcentajeIva(new BigDecimal(iva));
        p.setCostoReferencia(new BigDecimal(precio).multiply(new BigDecimal("0.7")));
        p.setStockActual(stock);
        p.setStockMinimo(5);
        return p;
    }

    public static Usuario usuario(String rol) {
        Usuario u = new Usuario();
        u.setNombreCompleto("Usuario " + rol);
        u.setCorreo(rol.toLowerCase() + "@prueba.test");
        u.setRol(new Rol(rol, "Rol de prueba"));
        return u;
    }

    public static TurnoCaja turno() {
        return new TurnoCaja(usuario(Rol.CAJERO), new BigDecimal("50000"));
    }

    public static BigDecimal pesos(String valor) {
        return new BigDecimal(valor);
    }
}

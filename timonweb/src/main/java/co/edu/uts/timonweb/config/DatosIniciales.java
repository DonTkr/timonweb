package co.edu.uts.timonweb.config;

import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.RolRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Carga los datos semilla la primera vez que arranca la aplicación sobre una base vacía:
 * los 5 roles, un usuario de prueba por rol, categorías, un proveedor y productos ficticios.
 */
@Configuration
public class DatosIniciales {

    /** Clave de todos los usuarios de prueba. Cambiarla antes de cualquier uso real. */
    public static final String CLAVE_DEMO = "Ancla2026*";

    /** Usuario de prueba de un rol. La pantalla de login los ofrece como atajos (app.atajos-acceso). */
    public record CuentaDemo(String etiqueta, String correo) {
    }

    public static final List<CuentaDemo> CUENTAS_DEMO = List.of(
            new CuentaDemo("Administrador", "admin@elancla.test"),
            new CuentaDemo("Cajero", "cajero@elancla.test"),
            new CuentaDemo("Bodeguero", "bodega@elancla.test"),
            new CuentaDemo("Compras", "compras@elancla.test"),
            new CuentaDemo("Cliente", "cliente@elancla.test"));

    @Bean
    CommandLineRunner cargarDatosSemilla(RolRepository roles, UsuarioRepository usuarios,
                                         CategoriaRepository categorias, ProveedorRepository proveedores,
                                         ProductoRepository productos, PasswordEncoder codificador) {
        return args -> {
            if (roles.count() > 0) {
                return;
            }

            Rol admin = roles.save(new Rol(Rol.ADMIN, "Administrador general: acceso total"));
            Rol cajero = roles.save(new Rol(Rol.CAJERO, "Cajero del punto de venta"));
            Rol bodeguero = roles.save(new Rol(Rol.BODEGUERO, "Bodeguero / almacenista"));
            Rol compras = roles.save(new Rol(Rol.COMPRAS, "Jefe de compras"));
            Rol cliente = roles.save(new Rol(Rol.CLIENTE, "Cliente del portal web"));

            String hash = codificador.encode(CLAVE_DEMO);
            usuarios.save(usuario("Administrador El Ancla", CUENTAS_DEMO.get(0).correo(), hash, admin));
            usuarios.save(usuario("Cajero de turno", CUENTAS_DEMO.get(1).correo(), hash, cajero));
            usuarios.save(usuario("Bodeguero principal", CUENTAS_DEMO.get(2).correo(), hash, bodeguero));
            usuarios.save(usuario("Jefe de compras", CUENTAS_DEMO.get(3).correo(), hash, compras));
            usuarios.save(usuario("Cliente de prueba", CUENTAS_DEMO.get(4).correo(), hash, cliente));

            Categoria granos = categorias.save(new Categoria("Granos y abarrotes"));
            Categoria lacteos = categorias.save(new Categoria("Lácteos"));
            Categoria aceites = categorias.save(new Categoria("Aceites y grasas"));
            categorias.save(new Categoria("Aseo"));
            categorias.save(new Categoria("Bebidas"));

            Proveedor robles = proveedores.save(
                    new Proveedor("Surtimayor Los Robles S.A.S.", "901458732-4", "6076912045"));

            productos.save(producto("7702511", "Arroz blanco 500 g", granos, "3200", "0", "2600", 40, 10, robles));
            productos.save(producto("7701018", "Aceite de girasol 1 L", aceites, "11900", "19", "9800", 18, 6, robles));
            productos.save(producto("7702129", "Leche entera 1 L", lacteos, "4500", "0", "3700", 4, 12, robles));
        };
    }

    private static Usuario usuario(String nombre, String correo, String hash, Rol rol) {
        Usuario u = new Usuario();
        u.setNombreCompleto(nombre);
        u.setCorreo(correo);
        u.setPasswordHash(hash);
        u.setRol(rol);
        return u;
    }

    private static Producto producto(String codigo, String nombre, Categoria categoria, String precio,
                                     String iva, String costo, int stock, int minimo, Proveedor proveedor) {
        Producto p = new Producto();
        p.setCodigo(codigo);
        p.setNombre(nombre);
        p.setCategoria(categoria);
        p.setPrecioVenta(new BigDecimal(precio));
        p.setPorcentajeIva(new BigDecimal(iva));
        p.setCostoReferencia(new BigDecimal(costo));
        p.setStockActual(stock);
        p.setStockMinimo(minimo);
        p.setProveedor(proveedor);
        return p;
    }
}

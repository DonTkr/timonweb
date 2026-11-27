package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.config.DatosIniciales;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Pantallas de entrada: login, panel de cada rol, catálogo y acceso denegado.
 * Consulta los repositorios JPA directamente (sin capa de servicios).
 */
@Controller
public class InicioController {

    private final UsuarioRepository usuarios;
    private final ProductoRepository productos;
    private final ProveedorRepository proveedores;
    private final CategoriaRepository categorias;
    /** Atajos de la demo en el login: un clic entra con el usuario de prueba de cada rol. */
    private final boolean atajosAcceso;

    public InicioController(UsuarioRepository usuarios, ProductoRepository productos,
                            ProveedorRepository proveedores, CategoriaRepository categorias,
                            @Value("${app.atajos-acceso:false}") boolean atajosAcceso) {
        this.usuarios = usuarios;
        this.productos = productos;
        this.proveedores = proveedores;
        this.categorias = categorias;
        this.atajosAcceso = atajosAcceso;
    }

    @GetMapping("/login")
    public String login(Model model) {
        if (atajosAcceso) {
            model.addAttribute("cuentasDemo", DatosIniciales.CUENTAS_DEMO);
            model.addAttribute("claveDemo", DatosIniciales.CLAVE_DEMO);
        }
        return "login";
    }

    /** Productos que muestra la portada pública como vista previa de la estantería. */
    static final int PRODUCTOS_PORTADA = 5;

    /**
     * Sin sesión: portada pública con una muestra real de la estantería.
     * Con sesión: cada rol aterriza en su propio panel.
     */
    @GetMapping("/")
    public String inicio(Authentication auth, Model model) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken) {
            model.addAttribute("muestra",
                    productos.findByActivoTrueOrderByNombre().stream().limit(PRODUCTOS_PORTADA).toList());
            return "inicio";
        }
        if (tieneRol(auth, Rol.ADMIN)) return "redirect:/admin";
        if (tieneRol(auth, Rol.CAJERO)) return "redirect:/caja";
        if (tieneRol(auth, Rol.BODEGUERO)) return "redirect:/bodega";
        if (tieneRol(auth, Rol.COMPRAS)) return "redirect:/compras";
        return "redirect:/cliente";
    }

    @GetMapping("/bodega")
    public String panelBodega(Model model) {
        model.addAttribute("stockBajo", productos.findConStockBajo());
        return "panel/bodega";
    }

    @GetMapping("/compras")
    public String panelCompras(Model model) {
        model.addAttribute("stockBajo", productos.findConStockBajo());
        model.addAttribute("proveedores", proveedores.findByActivoTrueOrderByNombre());
        return "panel/compras";
    }

    @GetMapping("/catalogo")
    public String catalogo(Model model) {
        model.addAttribute("productos", productos.findByActivoTrueOrderByNombre());
        model.addAttribute("categorias", categorias.findByActivoTrueOrderByNombre());
        return "catalogo";
    }

    /** Acepta cualquier método: Spring Security reenvía aquí también los POST sin permiso. */
    @RequestMapping("/acceso-denegado")
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String accesoDenegado() {
        return "error/403";
    }

    private static boolean tieneRol(Authentication auth, String rol) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + rol));
    }
}

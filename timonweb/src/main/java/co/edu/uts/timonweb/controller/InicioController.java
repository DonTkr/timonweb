package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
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

    public InicioController(UsuarioRepository usuarios, ProductoRepository productos,
                            ProveedorRepository proveedores, CategoriaRepository categorias) {
        this.usuarios = usuarios;
        this.productos = productos;
        this.proveedores = proveedores;
        this.categorias = categorias;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Después del login, cada rol aterriza en su propio panel. */
    @GetMapping("/")
    public String inicio(Authentication auth) {
        if (tieneRol(auth, Rol.ADMIN)) return "redirect:/admin";
        if (tieneRol(auth, Rol.CAJERO)) return "redirect:/caja";
        if (tieneRol(auth, Rol.BODEGUERO)) return "redirect:/bodega";
        if (tieneRol(auth, Rol.COMPRAS)) return "redirect:/compras";
        return "redirect:/cliente";
    }

    @GetMapping("/admin")
    public String panelAdmin(Model model) {
        model.addAttribute("totalUsuarios", usuarios.count());
        model.addAttribute("totalProductos", productos.count());
        model.addAttribute("totalProveedores", proveedores.count());
        model.addAttribute("stockBajo", productos.findConStockBajo());
        return "panel/admin";
    }

    @GetMapping("/caja")
    public String panelCaja() {
        return "panel/caja";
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

    @GetMapping("/cliente")
    public String panelCliente() {
        return "panel/cliente";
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

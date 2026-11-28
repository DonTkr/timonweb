package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.form.ProductoForm;
import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * CRUD de productos (SDD-09): Administrador y Bodeguero.
 * El Bodeguero no puede fijar ni cambiar precio, IVA ni costo: el servidor ignora esos campos
 * cuando él guarda. Un producto que crea el Bodeguero queda inactivo hasta que el
 * Administrador le asigna precio. El stock actual solo cambia con movimientos de inventario.
 */
@Controller
@RequestMapping("/bodega/productos")
public class ProductoController {

    /** Tarifas de IVA vigentes en Colombia para productos de minimercado. */
    static final Set<BigDecimal> TARIFAS_IVA = Set.of(BigDecimal.ZERO, new BigDecimal("5"), new BigDecimal("19"));

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final ProveedorRepository proveedores;

    public ProductoController(ProductoRepository productos, CategoriaRepository categorias,
                              ProveedorRepository proveedores) {
        this.productos = productos;
        this.categorias = categorias;
        this.proveedores = proveedores;
    }

    @GetMapping
    public String listar(@RequestParam(defaultValue = "") String q,
                         @RequestParam(required = false) Long categoria,
                         @RequestParam(defaultValue = "activos") String estado,
                         Model model) {
        model.addAttribute("lista", productos.buscar(Filtros.texto(q), categoria, Filtros.estado(estado)));
        model.addAttribute("categorias", categorias.findAllByOrderByActivoDescNombreAsc());
        model.addAttribute("q", q);
        model.addAttribute("categoria", categoria);
        model.addAttribute("estado", estado);
        return "bodega/productos";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        return formulario(new ProductoForm(), null, model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        Producto p = buscar(id);
        return formulario(ProductoForm.desde(p), p, model);
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("producto") ProductoForm form, BindingResult errores,
                          Authentication auth, Model model, RedirectAttributes aviso) {
        boolean admin = esAdmin(auth);
        Producto p = form.isNuevo() ? new Producto() : buscar(form.getIdProducto());

        // Elegible: activa/o, o la que el producto ya tenía (aunque luego se inactivara).
        Categoria categoria = form.getIdCategoria() == null ? null
                : categorias.findById(form.getIdCategoria())
                    .filter(c -> c.isActivo() || mismaCategoria(p, c)).orElse(null);
        Proveedor proveedor = form.getIdProveedor() == null ? null
                : proveedores.findById(form.getIdProveedor())
                    .filter(pr -> pr.isActivo() || mismoProveedor(p, pr)).orElse(null);

        if (form.getIdCategoria() != null && categoria == null) {
            errores.rejectValue("idCategoria", "categoria", "Elige una categoría activa de la lista.");
        }
        if (form.getIdProveedor() != null && proveedor == null) {
            errores.rejectValue("idProveedor", "proveedor", "Elige un proveedor activo de la lista.");
        }
        if (!errores.hasFieldErrors("codigo") && codigoOcupado(form)) {
            errores.rejectValue("codigo", "duplicado", "Ya existe un producto con el código " + form.getCodigo() + ".");
        }
        if (admin) {
            if (form.getPrecioVenta() == null && !errores.hasFieldErrors("precioVenta")) {
                errores.rejectValue("precioVenta", "obligatorio", "Escribe el precio de venta.");
            }
            if (form.getPorcentajeIva() == null || TARIFAS_IVA.stream().noneMatch(t -> t.compareTo(form.getPorcentajeIva()) == 0)) {
                errores.rejectValue("porcentajeIva", "tarifa", "Elige una tarifa de IVA: 0 %, 5 % o 19 %.");
            }
        } else {
            // El Bodeguero no toca precios: se descartan sus errores, si llegaron por el formulario.
            errores = sinErroresDePrecio(errores, form);
        }
        if (errores.hasErrors()) {
            model.addAttribute("org.springframework.validation.BindingResult.producto", errores);
            return formulario(form, form.isNuevo() ? null : p, model);
        }

        p.setCodigo(form.getCodigo());
        p.setNombre(form.getNombre());
        p.setCategoria(categoria);
        p.setProveedor(proveedor);
        p.setStockMinimo(form.getStockMinimo());
        String mensaje;
        if (admin) {
            p.setPrecioVenta(form.getPrecioVenta());
            p.setPorcentajeIva(form.getPorcentajeIva());
            p.setCostoReferencia(form.getCostoReferencia());
            mensaje = (form.isNuevo() ? "Producto creado: " : "Cambios guardados: ") + p.getNombre();
        } else if (form.isNuevo()) {
            p.setPrecioVenta(BigDecimal.ZERO);
            p.setPorcentajeIva(BigDecimal.ZERO);
            p.setActivo(false);
            mensaje = "Producto creado: " + p.getNombre()
                    + ". Queda inactivo hasta que el Administrador le asigne el precio.";
        } else {
            mensaje = "Cambios guardados: " + p.getNombre();
        }

        try {
            productos.save(p);
        } catch (DataIntegrityViolationException e) {
            errores.rejectValue("codigo", "duplicado", "Ya existe un producto con el código " + form.getCodigo() + ".");
            return formulario(form, form.isNuevo() ? null : p, model);
        }
        aviso.addFlashAttribute("aviso", mensaje);
        return "redirect:/bodega/productos";
    }

    @PostMapping("/{id}/inactivar")
    public String inactivar(@PathVariable Long id, RedirectAttributes aviso) {
        Producto p = buscar(id);
        p.setActivo(false);
        productos.save(p);
        aviso.addFlashAttribute("aviso", "Producto inactivado: " + p.getNombre()
                + ". Ya no aparece en el catálogo ni en la caja.");
        return "redirect:/bodega/productos";
    }

    @PostMapping("/{id}/activar")
    public String activar(@PathVariable Long id, RedirectAttributes aviso) {
        Producto p = buscar(id);
        if (p.getPrecioVenta() == null || p.getPrecioVenta().signum() <= 0) {
            aviso.addFlashAttribute("error", p.getNombre() + " todavía no tiene precio. "
                    + "El Administrador debe asignárselo antes de activarlo.");
            return "redirect:/bodega/productos?estado=inactivos";
        }
        if (!p.getCategoria().isActivo()) {
            aviso.addFlashAttribute("error", "La categoría " + p.getCategoria().getNombre()
                    + " está inactiva. Actívala o cambia la categoría del producto antes de activarlo.");
            return "redirect:/bodega/productos?estado=inactivos";
        }
        p.setActivo(true);
        productos.save(p);
        aviso.addFlashAttribute("aviso", "Producto activado: " + p.getNombre());
        return "redirect:/bodega/productos";
    }

    private String formulario(ProductoForm form, Producto actual, Model model) {
        List<Categoria> listaCategorias = new ArrayList<>(categorias.findByActivoTrueOrderByNombre());
        List<Proveedor> listaProveedores = new ArrayList<>(proveedores.findByActivoTrueOrderByNombre());
        if (actual != null && !actual.getCategoria().isActivo()) {
            listaCategorias.add(actual.getCategoria());
        }
        if (actual != null && actual.getProveedor() != null && !actual.getProveedor().isActivo()) {
            listaProveedores.add(actual.getProveedor());
        }
        model.addAttribute("producto", form);
        model.addAttribute("actual", actual);
        model.addAttribute("categorias", listaCategorias);
        model.addAttribute("proveedores", listaProveedores);
        model.addAttribute("tarifasIva", List.of(0, 5, 19));
        return "bodega/producto-form";
    }

    /** Copia los errores del formulario sin los de precio, IVA y costo (que el Bodeguero no envía). */
    private static BindingResult sinErroresDePrecio(BindingResult errores, ProductoForm form) {
        Set<String> dePrecio = Set.of("precioVenta", "porcentajeIva", "costoReferencia");
        BindingResult limpio = new org.springframework.validation.BeanPropertyBindingResult(form, "producto");
        errores.getFieldErrors().stream()
                .filter(e -> !dePrecio.contains(e.getField()))
                .forEach(limpio::addError);
        errores.getGlobalErrors().forEach(limpio::addError);
        return limpio;
    }

    private boolean codigoOcupado(ProductoForm form) {
        return form.isNuevo()
                ? productos.existsByCodigo(form.getCodigo())
                : productos.existsByCodigoAndIdProductoNot(form.getCodigo(), form.getIdProducto());
    }

    private Producto buscar(Long id) {
        return productos.findById(id).orElseThrow(() -> Filtros.noEncontrado("El producto"));
    }

    private static boolean mismaCategoria(Producto p, Categoria c) {
        return p.getCategoria() != null && p.getCategoria().getIdCategoria().equals(c.getIdCategoria());
    }

    private static boolean mismoProveedor(Producto p, Proveedor pr) {
        return p.getProveedor() != null && p.getProveedor().getIdProveedor().equals(pr.getIdProveedor());
    }

    private static boolean esAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + Rol.ADMIN));
    }
}

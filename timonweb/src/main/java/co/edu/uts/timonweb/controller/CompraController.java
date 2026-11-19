package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.exportacion.Documentos;
import co.edu.uts.timonweb.exportacion.WordDocumentos;
import co.edu.uts.timonweb.model.Compra;
import org.springframework.http.ResponseEntity;
import co.edu.uts.timonweb.model.CompraDetalle;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.repository.CompraRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ProveedorRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Órdenes de compra a proveedor (SDD-14): Jefe de Compras y Administrador.
 * La orden queda CONFIRMADA y no cambia existencias; el stock sube con la recepción.
 */
@Controller
@RequestMapping("/compras/ordenes")
public class CompraController {

    static final int MAX_UNIDADES = 100_000;

    private final CompraRepository compras;
    private final ProveedorRepository proveedores;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final TransactionTemplate tx;

    public CompraController(CompraRepository compras, ProveedorRepository proveedores, ProductoRepository productos,
                            UsuarioRepository usuarios, TransactionTemplate tx) {
        this.compras = compras;
        this.proveedores = proveedores;
        this.productos = productos;
        this.usuarios = usuarios;
        this.tx = tx;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("lista", compras.findAllByOrderByFechaDesc());
        return "compras/ordenes";
    }

    /** Paso 1: elegir proveedor. Paso 2 (con ?proveedor=): productos, cantidades y costos. */
    @GetMapping("/nueva")
    public String nueva(@RequestParam(required = false) Long proveedor, Model model) {
        if (proveedor == null) {
            model.addAttribute("proveedores", proveedores.findByActivoTrueOrderByNombre());
            return "compras/orden-proveedor";
        }
        Proveedor pr = proveedorActivo(proveedor);
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        Map<Long, String> costos = new LinkedHashMap<>();
        return formulario(pr, cantidades, costos, "", List.of(), model);
    }

    @PostMapping("/guardar")
    public String guardar(@RequestParam Long idProveedor, @RequestParam(defaultValue = "") String observacion,
                          @RequestParam Map<String, String> params, Authentication auth,
                          Model model, RedirectAttributes aviso) {
        Proveedor pr = proveedorActivo(idProveedor);
        Map<Long, Integer> cantidades = PedidoController.leerCantidades(params);
        Map<Long, String> costos = new LinkedHashMap<>();
        params.forEach((k, v) -> {
            if (k.startsWith("costo_")) {
                try { costos.put(Long.valueOf(k.substring(6)), v); } catch (NumberFormatException ignorado) { /* campo alterado */ }
            }
        });

        List<String> errores = new ArrayList<>();
        List<CompraDetalle> lineas = new ArrayList<>();
        cantidades.forEach((idProducto, cantidad) -> {
            if (cantidad == 0) return;
            Producto p = productos.findById(idProducto).filter(Producto::isActivo).orElse(null);
            BigDecimal costo = Filtros.pesos(costos.get(idProducto));
            if (p == null) {
                errores.add("Uno de los productos ya no está activo. Revisa la lista.");
            } else if (cantidad < 0 || cantidad > MAX_UNIDADES) {
                errores.add(p.getNombre() + ": la cantidad debe estar entre 1 y " + MAX_UNIDADES + ".");
            } else if (costo.signum() <= 0) {
                errores.add(p.getNombre() + ": escribe el costo unitario pactado con el proveedor.");
            } else {
                lineas.add(new CompraDetalle(p, cantidad, costo));
            }
        });
        String obs = observacion.trim();
        if (obs.length() > 300) {
            errores.add("La observación no puede pasar de 300 caracteres.");
        }
        if (lineas.isEmpty() && errores.isEmpty()) {
            errores.add("Escribe la cantidad de al menos un producto.");
        }
        if (!errores.isEmpty()) {
            return formulario(pr, cantidades, costos, observacion, errores, model);
        }

        Compra guardada = tx.execute(estado -> {
            Compra c = new Compra();
            c.setProveedor(pr);
            c.setCreadoPor(Filtros.usuarioActual(usuarios, auth));
            c.setObservacion(obs.isEmpty() ? null : obs);
            lineas.forEach(c::agregar);
            c = compras.save(c);
            c.setCodigo(String.format("OC-%05d", c.getIdCompra()));
            return c;
        });
        aviso.addFlashAttribute("aviso", "Orden " + guardada.getCodigo()
                + " confirmada. El stock subirá cuando Bodega registre la recepción.");
        return "redirect:/compras/ordenes/" + guardada.getIdCompra();
    }

    @GetMapping("/{id}")
    public String ver(@PathVariable Long id, Model model) {
        model.addAttribute("compra", compras.findById(id).orElseThrow(() -> Filtros.noEncontrado("La orden")));
        return "compras/orden-detalle";
    }

    /** SDD-27: orden de compra en Word para enviar al proveedor. */
    @GetMapping("/{id}/word")
    public ResponseEntity<byte[]> word(@PathVariable Long id) {
        Compra c = compras.findById(id).orElseThrow(() -> Filtros.noEncontrado("La orden"));
        return Documentos.descarga(WordDocumentos.ordenCompra(c), "Orden_de_compra_" + c.getCodigo() + ".docx", Documentos.DOCX);
    }

    private String formulario(Proveedor pr, Map<Long, Integer> cantidades, Map<Long, String> costos,
                              String observacion, List<String> errores, Model model) {
        // Primero los productos de este proveedor, luego los que están bajo su mínimo, luego el resto.
        List<Producto> lista = new ArrayList<>(productos.findByActivoTrueOrderByNombre());
        lista.sort(Comparator
                .comparing((Producto p) -> !(p.getProveedor() != null && Objects.equals(p.getProveedor().getIdProveedor(), pr.getIdProveedor())))
                .thenComparing(p -> !p.isStockBajo())
                .thenComparing(Producto::getNombre));
        model.addAttribute("proveedor", pr);
        model.addAttribute("productos", lista);
        model.addAttribute("cantidades", cantidades);
        model.addAttribute("costos", costos);
        model.addAttribute("observacion", observacion);
        model.addAttribute("errores", errores);
        return "compras/orden-form";
    }

    private Proveedor proveedorActivo(Long id) {
        return proveedores.findById(id).filter(Proveedor::isActivo)
                .orElseThrow(() -> Filtros.noEncontrado("El proveedor"));
    }
}

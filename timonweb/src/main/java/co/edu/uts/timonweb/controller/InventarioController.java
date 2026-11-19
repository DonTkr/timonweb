package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.model.Compra;
import co.edu.uts.timonweb.model.CompraDetalle;
import co.edu.uts.timonweb.model.EstadoCompra;
import co.edu.uts.timonweb.model.MotivoAjuste;
import co.edu.uts.timonweb.model.MovimientoInventario;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.ReglaNegocioException;
import co.edu.uts.timonweb.model.TipoMovimiento;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.CompraRepository;
import co.edu.uts.timonweb.repository.MovimientoInventarioRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.EnumSet;
import java.util.Map;

/**
 * Inventario de Bodega (Bodeguero y Administrador).
 * SDD-15: recepción total o parcial de órdenes de compra, con entrada al kardex.
 * SDD-16: ajustes con motivo; se rechaza cualquier ajuste que deje saldo negativo.
 * Kardex: historial de movimientos por producto.
 * Cada operación corre en una sola transacción: si una línea falla, no se guarda nada.
 */
@Controller
public class InventarioController {

    static final int MAX_AJUSTE = 100_000;

    private final CompraRepository compras;
    private final ProductoRepository productos;
    private final MovimientoInventarioRepository movimientos;
    private final UsuarioRepository usuarios;
    private final TransactionTemplate tx;

    public InventarioController(CompraRepository compras, ProductoRepository productos,
                                MovimientoInventarioRepository movimientos, UsuarioRepository usuarios,
                                TransactionTemplate tx) {
        this.compras = compras;
        this.productos = productos;
        this.movimientos = movimientos;
        this.usuarios = usuarios;
        this.tx = tx;
    }

    // ---------- SDD-15: recepción de mercancía ----------

    @GetMapping("/bodega/recepciones")
    public String recepciones(Model model) {
        model.addAttribute("lista", compras.findByEstadoInOrderByFechaAsc(EnumSet.of(EstadoCompra.CONFIRMADA, EstadoCompra.PARCIAL)));
        return "bodega/recepciones";
    }

    @GetMapping("/bodega/recepciones/{id}")
    public String formularioRecepcion(@PathVariable Long id, Model model) {
        model.addAttribute("compra", compras.findById(id).orElseThrow(() -> Filtros.noEncontrado("La orden")));
        return "bodega/recepcion-form";
    }

    @PostMapping("/bodega/recepciones/{id}")
    public String recibir(@PathVariable Long id, @RequestParam Map<String, String> params,
                          Authentication auth, RedirectAttributes aviso) {
        Map<Long, Integer> recibido = new java.util.LinkedHashMap<>();
        params.forEach((k, v) -> {
            if (k.startsWith("rec_")) {
                try { recibido.put(Long.valueOf(k.substring(4)), Filtros.entero(v)); } catch (NumberFormatException ignorado) { /* campo alterado */ }
            }
        });
        if (recibido.values().stream().anyMatch(c -> c < 0)) {
            aviso.addFlashAttribute("error", "Las cantidades recibidas deben ser números enteros, cero o más.");
            return "redirect:/bodega/recepciones/" + id;
        }
        if (recibido.values().stream().allMatch(c -> c == 0)) {
            aviso.addFlashAttribute("error", "Escribe cuántas unidades llegaron de al menos un producto.");
            return "redirect:/bodega/recepciones/" + id;
        }
        Usuario bodeguero = Filtros.usuarioActual(usuarios, auth);
        try {
            Compra c = tx.execute(estado -> {
                Compra compra = compras.findParaActualizar(id).orElseThrow(() -> Filtros.noEncontrado("La orden"));
                if (!compra.isPorRecibir()) {
                    throw new ReglaNegocioException("La orden " + compra.getCodigo() + " ya se recibió completa.");
                }
                int unidades = 0;
                for (CompraDetalle d : compra.getDetalles()) {
                    int cant = recibido.getOrDefault(d.getIdDetalle(), 0);
                    if (cant == 0) continue;
                    d.recibir(cant); // valida que no supere lo pendiente
                    Producto p = productos.findParaActualizar(d.getProducto().getIdProducto()).orElseThrow();
                    movimientos.save(MovimientoInventario.registrar(p, TipoMovimiento.ENTRADA_RECEPCION, cant,
                            bodeguero, compra.getCodigo(), "Recepción de " + compra.getProveedor().getNombre()));
                    unidades += cant;
                }
                compra.actualizarEstado();
                aviso.addFlashAttribute("aviso", "Recepción registrada: " + unidades
                        + (unidades == 1 ? " unidad entró" : " unidades entraron") + " al inventario. La orden "
                        + compra.getCodigo() + " quedó " + compra.getEstado().getEtiqueta().toLowerCase() + ".");
                return compra;
            });
            return c.isPorRecibir() ? "redirect:/bodega/recepciones/" + id : "redirect:/bodega/recepciones";
        } catch (ReglaNegocioException e) {
            aviso.addFlashAttribute("error", e.getMessage() + " No se guardó nada.");
            return "redirect:/bodega/recepciones/" + id;
        }
    }

    // ---------- SDD-16: ajustes de inventario ----------

    @GetMapping("/bodega/ajustes/nuevo")
    public String formularioAjuste(@RequestParam(required = false) Long producto, Model model) {
        model.addAttribute("productos", productos.findByActivoTrueOrderByNombre());
        model.addAttribute("motivos", MotivoAjuste.values());
        model.addAttribute("idProducto", producto);
        return "bodega/ajuste-form";
    }

    @PostMapping("/bodega/ajustes")
    public String ajustar(@RequestParam(required = false) Long idProducto,
                          @RequestParam(defaultValue = "") String sentido,
                          @RequestParam(defaultValue = "") String cantidad,
                          @RequestParam(required = false) MotivoAjuste motivo,
                          @RequestParam(defaultValue = "") String observacion,
                          Authentication auth, Model model, RedirectAttributes aviso) {
        int cant = Filtros.entero(cantidad);
        String obs = observacion.trim();
        String error = null;
        if (idProducto == null) error = "Elige el producto que vas a ajustar.";
        else if (!"entrada".equals(sentido) && !"salida".equals(sentido)) error = "Indica si el ajuste suma o resta unidades.";
        else if (cant < 1 || cant > MAX_AJUSTE) error = "La cantidad debe ser un número entero entre 1 y " + MAX_AJUSTE + ".";
        else if (motivo == null) error = "Elige el motivo del ajuste.";
        else if (motivo == MotivoAjuste.OTRO && obs.length() < 5) error = "Con el motivo «Otro», describe qué pasó (mínimo 5 caracteres).";
        else if (obs.length() > 150) error = "La observación no puede pasar de 150 caracteres.";

        if (error == null) {
            Usuario bodeguero = Filtros.usuarioActual(usuarios, auth);
            boolean entrada = "entrada".equals(sentido);
            try {
                MovimientoInventario m = tx.execute(estado -> {
                    Producto p = productos.findParaActualizar(idProducto).filter(Producto::isActivo)
                            .orElseThrow(() -> new ReglaNegocioException("El producto no existe o está inactivo."));
                    String detalle = motivo.getEtiqueta() + (obs.isEmpty() ? "" : ": " + obs);
                    if (!entrada && cant > p.getStockActual()) {
                        throw new ReglaNegocioException("No se puede restar " + cant + " de " + p.getNombre()
                                + ": solo hay " + p.getStockActual() + " y el saldo quedaría en "
                                + (p.getStockActual() - cant) + ".");
                    }
                    return movimientos.save(MovimientoInventario.registrar(p,
                            entrada ? TipoMovimiento.AJUSTE_ENTRADA : TipoMovimiento.AJUSTE_SALIDA,
                            entrada ? cant : -cant, bodeguero, "AJUSTE", detalle));
                });
                aviso.addFlashAttribute("aviso", "Ajuste registrado: " + m.getProducto().getNombre() + " quedó con "
                        + m.getSaldoResultante() + (m.getSaldoResultante() == 1 ? " unidad." : " unidades."));
                return "redirect:/bodega/kardex?producto=" + idProducto;
            } catch (ReglaNegocioException e) {
                error = e.getMessage();
            }
        }
        model.addAttribute("error", error);
        model.addAttribute("productos", productos.findByActivoTrueOrderByNombre());
        model.addAttribute("motivos", MotivoAjuste.values());
        model.addAttribute("idProducto", idProducto);
        model.addAttribute("sentido", sentido);
        model.addAttribute("cantidad", cantidad);
        model.addAttribute("motivo", motivo);
        model.addAttribute("observacion", observacion);
        return "bodega/ajuste-form";
    }

    // ---------- Kardex ----------

    @GetMapping("/bodega/kardex")
    public String kardex(@RequestParam(required = false) Long producto, Model model) {
        model.addAttribute("productos", productos.findAll(org.springframework.data.domain.Sort.by("nombre")));
        if (producto != null) {
            Producto p = productos.findById(producto).orElseThrow(() -> Filtros.noEncontrado("El producto"));
            model.addAttribute("producto", p);
            model.addAttribute("lista", movimientos.findByProductoOrderByFechaDescIdMovimientoDesc(p));
        } else {
            model.addAttribute("lista", movimientos.findTop40ByOrderByFechaDescIdMovimientoDesc());
        }
        return "bodega/kardex";
    }
}

package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.exportacion.Documentos;
import co.edu.uts.timonweb.exportacion.PdfDocumentos;
import co.edu.uts.timonweb.model.EstadoPedido;
import co.edu.uts.timonweb.model.PedidoCliente;
import co.edu.uts.timonweb.model.PedidoDetalle;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.PedidoClienteRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pedidos web para recoger en tienda.
 * SDD-11: el Cliente crea el pedido. SDD-12: Cliente o Cajero lo consultan y modifican mientras
 * esté PENDIENTE. SDD-13: Cliente o Cajero lo cancelan con motivo (no se borra).
 * El Cliente solo ve sus pedidos; las rutas /caja/pedidos son del Cajero y el Administrador.
 */
@Controller
public class PedidoController {

    static final int MAX_POR_PRODUCTO = 99;
    static final int DIAS_MAXIMOS = 30;

    private final PedidoClienteRepository pedidos;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final TransactionTemplate tx;

    public PedidoController(PedidoClienteRepository pedidos, ProductoRepository productos,
                            UsuarioRepository usuarios, TransactionTemplate tx) {
        this.pedidos = pedidos;
        this.productos = productos;
        this.usuarios = usuarios;
        this.tx = tx;
    }

    /** Panel del cliente: su historial de pedidos. */
    @GetMapping("/cliente")
    public String misPedidos(Authentication auth, Model model) {
        model.addAttribute("lista", pedidos.findByClienteOrderByFechaCreacionDesc(Filtros.usuarioActual(usuarios, auth)));
        return "panel/cliente";
    }

    /** Lista del cajero: pendientes por fecha de recogida y los últimos pedidos. */
    @GetMapping("/caja/pedidos")
    public String pedidosCaja(Model model) {
        model.addAttribute("pendientes", pedidos.findByEstadoOrderByFechaRecogidaAscIdPedidoAsc(EstadoPedido.PENDIENTE));
        model.addAttribute("recientes", pedidos.findTop50ByOrderByFechaCreacionDesc().stream()
                .filter(p -> p.getEstado() != EstadoPedido.PENDIENTE).toList());
        return "pedidos/caja";
    }

    @GetMapping("/cliente/pedidos/nuevo")
    public String nuevo(Model model) {
        return formulario(null, LocalDate.now().plusDays(1).toString(), Map.of(), List.of(), "/cliente/pedidos", model);
    }

    @GetMapping({"/cliente/pedidos/{id}", "/caja/pedidos/{id}"})
    public String ver(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("pedido", buscarVisible(id, auth));
        model.addAttribute("base", base(auth));
        return "pedidos/detalle";
    }

    /** SDD-23: comprobante del pedido en PDF (el Cliente solo el suyo). */
    @GetMapping({"/cliente/pedidos/{id}/pdf", "/caja/pedidos/{id}/pdf"})
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, Authentication auth) {
        PedidoCliente p = buscarVisible(id, auth);
        return Documentos.descarga(PdfDocumentos.comprobantePedido(p), "Pedido_" + p.getCodigo() + ".pdf", MediaType.APPLICATION_PDF);
    }

    @GetMapping({"/cliente/pedidos/{id}/editar", "/caja/pedidos/{id}/editar"})
    public String editar(@PathVariable Long id, Authentication auth,
                         Model model, RedirectAttributes aviso) {
        PedidoCliente p = buscarVisible(id, auth);
        if (!p.isModificable()) {
            aviso.addFlashAttribute("error", "El pedido " + p.getCodigo() + " está " + p.getEstado().getEtiqueta().toLowerCase()
                    + " y ya no se puede modificar.");
            return "redirect:" + base(auth) + "/" + id;
        }
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        p.getDetalles().forEach(d -> cantidades.put(d.getProducto().getIdProducto(), d.getCantidad()));
        return formulario(p, p.getFechaRecogida().toString(), cantidades, List.of(), base(auth), model);
    }

    @PostMapping({"/cliente/pedidos/guardar", "/caja/pedidos/guardar"})
    public String guardar(@RequestParam(required = false) Long idPedido,
                          @RequestParam(defaultValue = "") String fechaRecogida,
                          @RequestParam Map<String, String> params,
                          Authentication auth, Model model, RedirectAttributes aviso) {
        String base = base(auth);
        boolean esCliente = base.startsWith("/cliente");
        if (idPedido == null && !esCliente) {
            throw Filtros.noEncontrado("La ruta"); // el cajero no crea pedidos, solo los gestiona
        }
        PedidoCliente existente = idPedido == null ? null : buscarVisible(idPedido, auth);
        Map<Long, Integer> cantidades = leerCantidades(params);
        List<String> errores = new ArrayList<>();

        LocalDate fecha = null;
        try {
            fecha = LocalDate.parse(fechaRecogida);
        } catch (DateTimeParseException e) {
            errores.add("Elige la fecha en que vas a recoger el pedido.");
        }
        if (fecha != null && !fecha.isAfter(LocalDate.now())) {
            errores.add("La fecha de recogida debe ser a partir de mañana.");
        } else if (fecha != null && fecha.isAfter(LocalDate.now().plusDays(DIAS_MAXIMOS))) {
            errores.add("La fecha de recogida no puede pasar de " + DIAS_MAXIMOS + " días.");
        }
        if (existente != null && !existente.isModificable()) {
            errores.add("El pedido ya está " + existente.getEstado().getEtiqueta().toLowerCase() + " y no se puede modificar.");
        }

        List<PedidoDetalle> lineas = new ArrayList<>();
        cantidades.forEach((idProducto, cantidad) -> {
            if (cantidad < 0 || cantidad > MAX_POR_PRODUCTO) {
                errores.add("Las cantidades deben estar entre 0 y " + MAX_POR_PRODUCTO + ".");
                return;
            }
            if (cantidad == 0) return;
            Producto p = productos.findById(idProducto).orElse(null);
            if (p == null || !p.isActivo() || p.getPrecioVenta().signum() <= 0) {
                errores.add("Uno de los productos ya no está disponible. Revisa la lista.");
            } else if (cantidad > p.getStockActual()) {
                errores.add(p.getNombre() + ": pediste " + cantidad + " y hay " + p.getStockActual() + " disponibles.");
            } else {
                lineas.add(new PedidoDetalle(p, cantidad));
            }
        });
        if (lineas.isEmpty() && errores.isEmpty()) {
            errores.add("Agrega al menos un producto con cantidad mayor que cero.");
        }
        if (!errores.isEmpty()) {
            return formulario(existente, fechaRecogida, cantidades, errores, base, model);
        }

        LocalDate fechaFinal = fecha;
        Usuario actual = Filtros.usuarioActual(usuarios, auth);
        PedidoCliente guardado = tx.execute(estado -> {
            PedidoCliente p = existente != null ? pedidos.findById(existente.getIdPedido()).orElseThrow() : new PedidoCliente();
            if (existente == null) {
                p.setCliente(actual);
            }
            p.setFechaRecogida(fechaFinal);
            p.reemplazarLineas(lineas);
            p = pedidos.save(p);
            if (p.getCodigo() == null) {
                p.setCodigo(String.format("PW-%05d", p.getIdPedido()));
            }
            return p;
        });
        aviso.addFlashAttribute("aviso", existente == null
                ? "Pedido " + guardado.getCodigo() + " creado. Lo puedes recoger el día elegido."
                : "Pedido " + guardado.getCodigo() + " actualizado. El total estimado se recalculó.");
        return "redirect:" + base + "/" + guardado.getIdPedido();
    }

    @PostMapping({"/cliente/pedidos/{id}/cancelar", "/caja/pedidos/{id}/cancelar"})
    public String cancelar(@PathVariable Long id, @RequestParam(defaultValue = "") String motivo,
                           Authentication auth, RedirectAttributes aviso) {
        PedidoCliente p = buscarVisible(id, auth);
        String base = base(auth);
        String limpio = motivo.trim();
        if (!p.isModificable()) {
            aviso.addFlashAttribute("error", "El pedido ya está " + p.getEstado().getEtiqueta().toLowerCase() + ".");
        } else if (limpio.length() < 5 || limpio.length() > 300) {
            aviso.addFlashAttribute("error", "Escribe el motivo de la cancelación (entre 5 y 300 caracteres).");
        } else {
            Usuario actual = Filtros.usuarioActual(usuarios, auth);
            p.cancelar(limpio, actual);
            pedidos.save(p);
            aviso.addFlashAttribute("aviso", "Pedido " + p.getCodigo() + " cancelado. Sigue visible en el historial.");
        }
        return "redirect:" + base + "/" + id;
    }

    private String formulario(PedidoCliente pedido, String fecha, Map<Long, Integer> cantidades,
                              List<String> errores, String base, Model model) {
        model.addAttribute("pedido", pedido);
        model.addAttribute("fechaRecogida", fecha);
        model.addAttribute("cantidades", cantidades);
        model.addAttribute("errores", errores);
        model.addAttribute("productos", productos.findVendibles());
        model.addAttribute("fechaMinima", LocalDate.now().plusDays(1).toString());
        model.addAttribute("fechaMaxima", LocalDate.now().plusDays(DIAS_MAXIMOS).toString());
        model.addAttribute("maximo", MAX_POR_PRODUCTO);
        model.addAttribute("base", base);
        return "pedidos/formulario";
    }

    /** El Cliente solo puede abrir sus pedidos; el Cajero y el Administrador, cualquiera. */
    private PedidoCliente buscarVisible(Long id, Authentication auth) {
        PedidoCliente p = pedidos.findById(id).orElseThrow(() -> Filtros.noEncontrado("El pedido"));
        boolean personal = Filtros.tieneRol(auth, Rol.CAJERO) || Filtros.tieneRol(auth, Rol.ADMIN);
        if (!personal && !p.getCliente().getCorreo().equalsIgnoreCase(auth.getName())) {
            throw Filtros.noEncontrado("El pedido"); // 404 y no 403: no revela que el pedido existe
        }
        return p;
    }

    /** Lee los campos "cant_<idProducto>" del formulario. */
    static Map<Long, Integer> leerCantidades(Map<String, String> params) {
        Map<Long, Integer> res = new LinkedHashMap<>();
        params.forEach((k, v) -> {
            if (k.startsWith("cant_")) {
                try {
                    res.put(Long.valueOf(k.substring(5)), Filtros.entero(v));
                } catch (NumberFormatException ignorado) {
                    // campo con nombre alterado: se ignora
                }
            }
        });
        return res;
    }

    /**
     * Rutas del pedido según quién entra: el Cliente usa /cliente/pedidos y el Cajero o el
     * Administrador /caja/pedidos. SeguridadConfig ya impide que alguien use las rutas del otro.
     */
    private static String base(Authentication auth) {
        return Filtros.tieneRol(auth, Rol.CLIENTE) ? "/cliente/pedidos" : "/caja/pedidos";
    }
}

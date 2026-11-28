package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.exportacion.Documentos;
import co.edu.uts.timonweb.exportacion.PdfDocumentos;
import co.edu.uts.timonweb.form.CarritoVenta;
import co.edu.uts.timonweb.model.Devolucion;
import co.edu.uts.timonweb.model.DevolucionDetalle;
import co.edu.uts.timonweb.model.EstadoPedido;
import co.edu.uts.timonweb.model.EstadoTurno;
import co.edu.uts.timonweb.model.PedidoCliente;
import co.edu.uts.timonweb.model.PedidoDetalle;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.MovimientoInventario;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.ReglaNegocioException;
import co.edu.uts.timonweb.model.TipoMovimiento;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.model.Venta;
import co.edu.uts.timonweb.model.VentaDetalle;
import co.edu.uts.timonweb.repository.DevolucionRepository;
import co.edu.uts.timonweb.repository.MovimientoInventarioRepository;
import co.edu.uts.timonweb.repository.PedidoClienteRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.TurnoCajaRepository;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import co.edu.uts.timonweb.repository.VentaRepository;
import jakarta.servlet.http.HttpSession;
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

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Caja (Cajero y Administrador).
 * SDD-17: turno de caja; sin turno abierto no se vende ni se devuelve.
 * SDD-18: venta con varias líneas y medios de pago, en una sola transacción con bloqueo de stock.
 * SDD-19: si falta stock o el pago no cubre el total, no se guarda nada.
 * SDD-20: devolución contra la venta original; solo vuelve al stock lo que está en buen estado.
 * El carrito vive en la sesión HTTP: cada acción es un formulario normal, sin AJAX.
 */
@Controller
public class CajaController {

    static final BigDecimal BASE_MAXIMA = new BigDecimal("5000000");
    static final int MAX_LINEA = 999;
    /** Atributo de sesión: id del pedido web que se está cobrando en la caja. */
    static final String PEDIDO_EN_CAJA = "pedidoEnCaja";

    private final TurnoCajaRepository turnos;
    private final VentaRepository ventas;
    private final DevolucionRepository devoluciones;
    private final ProductoRepository productos;
    private final MovimientoInventarioRepository movimientos;
    private final PedidoClienteRepository pedidos;
    private final UsuarioRepository usuarios;
    private final TransactionTemplate tx;

    public CajaController(TurnoCajaRepository turnos, VentaRepository ventas, DevolucionRepository devoluciones,
                          ProductoRepository productos, MovimientoInventarioRepository movimientos,
                          PedidoClienteRepository pedidos, UsuarioRepository usuarios, TransactionTemplate tx) {
        this.turnos = turnos;
        this.ventas = ventas;
        this.devoluciones = devoluciones;
        this.productos = productos;
        this.movimientos = movimientos;
        this.pedidos = pedidos;
        this.usuarios = usuarios;
        this.tx = tx;
    }

    // ---------- SDD-17: turno ----------

    @GetMapping("/caja")
    public String panel(Authentication auth, Model model) {
        Usuario cajero = Filtros.usuarioActual(usuarios, auth);
        Optional<TurnoCaja> abierto = turnoAbierto(cajero);
        abierto.ifPresent(t -> resumenTurno(t, model));
        model.addAttribute("turno", abierto.orElse(null));
        model.addAttribute("anteriores", turnos.findTop10ByCajeroOrderByFechaAperturaDesc(cajero).stream()
                .filter(t -> !t.isAbierto()).limit(5).toList());
        return "caja/panel";
    }

    @PostMapping("/caja/turno/abrir")
    public String abrirTurno(@RequestParam(defaultValue = "") String base, Authentication auth, RedirectAttributes aviso) {
        Usuario cajero = Filtros.usuarioActual(usuarios, auth);
        BigDecimal monto = Filtros.pesos(base);
        if (turnoAbierto(cajero).isPresent()) {
            aviso.addFlashAttribute("error", "Ya tienes un turno abierto.");
        } else if (monto.signum() < 0 || monto.compareTo(BASE_MAXIMA) > 0) {
            aviso.addFlashAttribute("error", "La base debe ser un valor entre $0 y $5.000.000.");
        } else {
            turnos.save(new TurnoCaja(cajero, monto));
            aviso.addFlashAttribute("aviso", "Turno abierto con base de $" + Formato.pesos(monto) + ". Ya puedes vender.");
        }
        return "redirect:/caja";
    }

    /** SDD-24: cierre con arqueo. Si el contado no cuadra con el esperado, la nota es obligatoria. */
    @PostMapping("/caja/turno/cerrar")
    public String cerrarTurno(@RequestParam(defaultValue = "") String contado, @RequestParam(defaultValue = "") String nota,
                              Authentication auth, HttpSession sesion, RedirectAttributes aviso) {
        Usuario cajero = Filtros.usuarioActual(usuarios, auth);
        Optional<TurnoCaja> abierto = turnoAbierto(cajero);
        BigDecimal monto = Filtros.pesos(contado);
        String n = nota.trim();
        if (abierto.isEmpty()) {
            aviso.addFlashAttribute("error", "No tienes un turno abierto.");
        } else if (contado.isBlank() || monto.signum() < 0) {
            aviso.addFlashAttribute("error", "Escribe el efectivo que contaste en la caja.");
        } else if (n.length() > 300) {
            aviso.addFlashAttribute("error", "La nota no puede pasar de 300 caracteres.");
        } else {
            TurnoCaja t = abierto.get();
            BigDecimal esperado = efectivoEsperado(t);
            try {
                t.cerrar(esperado, monto, n);
            } catch (ReglaNegocioException e) {
                aviso.addFlashAttribute("error", "Esperado $" + Formato.pesos(esperado) + " y contaste $" + Formato.pesos(monto)
                        + ". " + e.getMessage());
                aviso.addFlashAttribute("contadoPrevio", contado);
                return "redirect:/caja";
            }
            turnos.save(t);
            carrito(sesion).vaciar();
            sesion.removeAttribute(PEDIDO_EN_CAJA);
            BigDecimal dif = t.getDiferencia();
            aviso.addFlashAttribute("aviso", "Turno cerrado. Esperado $" + Formato.pesos(esperado) + ", contado $"
                    + Formato.pesos(monto) + (dif.signum() == 0 ? ": la caja cuadra."
                    : dif.signum() > 0 ? ": sobran $" + Formato.pesos(dif) + "." : ": faltan $" + Formato.pesos(dif.negate()) + "."));
            aviso.addFlashAttribute("turnoCerrado", t.getIdTurno());
        }
        return "redirect:/caja";
    }

    /** SDD-24: arqueo del turno en PDF, con espacio para firmas. Solo el cajero del turno o un administrador. */
    @GetMapping("/caja/turnos/{id}/pdf")
    public ResponseEntity<byte[]> arqueoPdf(@PathVariable Long id, Authentication auth) {
        TurnoCaja t = turnos.findById(id).orElseThrow(() -> Filtros.noEncontrado("El turno"));
        if (!Filtros.tieneRol(auth, Rol.ADMIN) && !t.getCajero().getCorreo().equalsIgnoreCase(auth.getName())) {
            throw Filtros.noEncontrado("El turno");
        }
        byte[] pdf = PdfDocumentos.arqueoTurno(t, ventas.findByTurnoOrderByFechaDesc(t), devoluciones.findByTurnoOrderByFechaDesc(t));
        return Documentos.descarga(pdf, "Arqueo_turno_" + t.getIdTurno() + ".pdf", MediaType.APPLICATION_PDF);
    }

    // ---------- SDD-18 / SDD-19: punto de venta ----------

    @GetMapping("/caja/venta")
    public String puntoDeVenta(Authentication auth, HttpSession sesion, Model model, RedirectAttributes aviso) {
        if (turnoAbierto(Filtros.usuarioActual(usuarios, auth)).isEmpty()) {
            aviso.addFlashAttribute("error", "Para vender, primero abre tu turno de caja con la base de efectivo.");
            return "redirect:/caja";
        }
        model.addAttribute("carrito", carrito(sesion));
        model.addAttribute("productos", productos.findVendibles());
        Long idPedido = (Long) sesion.getAttribute(PEDIDO_EN_CAJA);
        if (idPedido != null) {
            pedidos.findById(idPedido).ifPresent(p -> model.addAttribute("pedidoEnCaja", p));
        }
        return "caja/venta";
    }

    @PostMapping("/caja/venta/agregar")
    public String agregar(@RequestParam(defaultValue = "") String codigo, @RequestParam(required = false) Long idProducto,
                          @RequestParam(defaultValue = "1") String cantidad, HttpSession sesion, RedirectAttributes aviso) {
        int cant = Filtros.entero(cantidad);
        Optional<Producto> encontrado = !codigo.isBlank()
                ? productos.findByCodigoAndActivoTrue(codigo.trim())
                : Optional.ofNullable(idProducto).flatMap(productos::findById).filter(Producto::isActivo);
        if (encontrado.isEmpty()) {
            aviso.addFlashAttribute("error", codigo.isBlank() ? "Elige un producto o escribe su código."
                    : "No hay un producto activo con el código " + codigo.trim() + ".");
        } else if (cant < 1 || cant > MAX_LINEA) {
            aviso.addFlashAttribute("error", "La cantidad debe estar entre 1 y " + MAX_LINEA + ".");
        } else {
            Producto p = encontrado.get();
            CarritoVenta c = carrito(sesion);
            int total = c.cantidadDe(p.getIdProducto()) + cant;
            if (p.getPrecioVenta().signum() <= 0) {
                aviso.addFlashAttribute("error", p.getNombre() + " no tiene precio asignado.");
            } else if (total > p.getStockActual()) {
                aviso.addFlashAttribute("error", "Stock insuficiente de " + p.getNombre() + ": hay "
                        + p.getStockActual() + " y la venta llevaría " + total + ".");
            } else {
                c.agregar(p, cant);
                desvincularPedido(sesion, aviso);
            }
        }
        return "redirect:/caja/venta";
    }

    @PostMapping("/caja/venta/quitar")
    public String quitar(@RequestParam Long idProducto, HttpSession sesion, RedirectAttributes aviso) {
        carrito(sesion).quitar(idProducto);
        desvincularPedido(sesion, aviso);
        return "redirect:/caja/venta";
    }

    /** Si el carrito cambia, deja de ser la entrega del pedido web: el pedido sigue pendiente. */
    private static void desvincularPedido(HttpSession sesion, RedirectAttributes aviso) {
        if (sesion.getAttribute(PEDIDO_EN_CAJA) != null) {
            sesion.removeAttribute(PEDIDO_EN_CAJA);
            aviso.addFlashAttribute("error", "Cambiaste los productos: esta venta ya no cuenta como entrega del pedido, "
                    + "que sigue pendiente. Para entregarlo, vacía la venta y vuelve a cargarlo.");
        }
    }

    @PostMapping("/caja/venta/vaciar")
    public String vaciar(HttpSession sesion) {
        carrito(sesion).vaciar();
        sesion.removeAttribute(PEDIDO_EN_CAJA);
        return "redirect:/caja/venta";
    }

    @PostMapping("/caja/venta/cobrar")
    public String cobrar(@RequestParam(defaultValue = "") String efectivo, @RequestParam(defaultValue = "") String tarjeta,
                         @RequestParam(defaultValue = "") String transferencia, Authentication auth,
                         HttpSession sesion, RedirectAttributes aviso) {
        CarritoVenta c = carrito(sesion);
        BigDecimal ef = Filtros.pesos(efectivo), ta = Filtros.pesos(tarjeta), tr = Filtros.pesos(transferencia);
        aviso.addFlashAttribute("pagoEfectivo", efectivo);
        aviso.addFlashAttribute("pagoTarjeta", tarjeta);
        aviso.addFlashAttribute("pagoTransferencia", transferencia);
        if (c.isVacio()) {
            aviso.addFlashAttribute("error", "Agrega al menos un producto antes de cobrar.");
            return "redirect:/caja/venta";
        }
        if (ef.signum() < 0 || ta.signum() < 0 || tr.signum() < 0) {
            aviso.addFlashAttribute("error", "Los pagos deben ser valores en pesos, cero o más.");
            return "redirect:/caja/venta";
        }
        Usuario cajero = Filtros.usuarioActual(usuarios, auth);
        Long idPedido = (Long) sesion.getAttribute(PEDIDO_EN_CAJA);
        try {
            Venta v = tx.execute(estado -> {
                TurnoCaja turno = turnoAbierto(cajero)
                        .orElseThrow(() -> new ReglaNegocioException("Tu turno de caja no está abierto."));
                Venta venta = new Venta(turno, cajero);
                Map<Producto, Integer> salidas = new LinkedHashMap<>();
                for (CarritoVenta.Linea l : c.getLineas()) {
                    // Bloquea la fila del producto: otra caja no puede venderlo hasta que esta termine.
                    Producto p = productos.findParaActualizar(l.getIdProducto())
                            .filter(x -> x.isActivo() && x.getPrecioVenta().signum() > 0)
                            .orElseThrow(() -> new ReglaNegocioException(l.getNombre() + " ya no está disponible para la venta."));
                    if (l.getCantidad() > p.getStockActual()) {
                        throw new ReglaNegocioException("Stock insuficiente de " + p.getNombre() + ": hay "
                                + p.getStockActual() + " y se intentan vender " + l.getCantidad() + ".");
                    }
                    venta.agregarLinea(new VentaDetalle(p, l.getCantidad()));
                    salidas.put(p, l.getCantidad());
                }
                venta.pagar(ef, ta, tr); // valida que el pago cubra el total
                venta = ventas.save(venta);
                venta.setNumero(String.format("V-%06d", venta.getIdVenta()));
                for (Map.Entry<Producto, Integer> s : salidas.entrySet()) {
                    movimientos.save(MovimientoInventario.registrar(s.getKey(), TipoMovimiento.SALIDA_VENTA,
                            -s.getValue(), cajero, venta.getNumero(), null));
                }
                // Si la venta es la entrega de un pedido web, el pedido queda ENTREGADO en la misma transacción,
                // solo si sigue pendiente y lo cobrado coincide exactamente con lo pedido.
                if (idPedido != null) {
                    PedidoCliente p = pedidos.findParaActualizar(idPedido)
                            .orElseThrow(() -> new ReglaNegocioException("El pedido que se estaba entregando ya no existe."));
                    if (!p.isModificable()) {
                        throw new ReglaNegocioException("El pedido " + p.getCodigo() + " ya está "
                                + p.getEstado().getEtiqueta().toLowerCase() + ". Vacía la venta y vuelve a empezar.");
                    }
                    Map<Long, Integer> pedido = new LinkedHashMap<>();
                    p.getDetalles().forEach(d -> pedido.merge(d.getProducto().getIdProducto(), d.getCantidad(), Integer::sum));
                    Map<Long, Integer> cobrado = new LinkedHashMap<>();
                    c.getLineas().forEach(l -> cobrado.put(l.getIdProducto(), l.getCantidad()));
                    if (!pedido.equals(cobrado)) {
                        throw new ReglaNegocioException("La venta no coincide con el pedido " + p.getCodigo()
                                + ". Vacía la venta y vuelve a cargar el pedido.");
                    }
                    p.setEstado(EstadoPedido.ENTREGADO);
                }
                return venta;
            });
            c.vaciar();
            sesion.removeAttribute(PEDIDO_EN_CAJA);
            aviso.addFlashAttribute("ventaNueva", true);
            return "redirect:/caja/ventas/" + v.getIdVenta();
        } catch (ReglaNegocioException e) {
            aviso.addFlashAttribute("error", e.getMessage() + " La venta no se guardó.");
            return "redirect:/caja/venta";
        }
    }

    @GetMapping("/caja/ventas")
    public String ventasDelTurno(Authentication auth, Model model) {
        Usuario cajero = Filtros.usuarioActual(usuarios, auth);
        Optional<TurnoCaja> abierto = turnoAbierto(cajero);
        abierto.ifPresent(t -> resumenTurno(t, model));
        model.addAttribute("turno", abierto.orElse(null));
        return "caja/ventas";
    }

    @GetMapping("/caja/ventas/{id}")
    public String verVenta(@PathVariable Long id, Model model) {
        Venta v = ventas.findById(id).orElseThrow(() -> Filtros.noEncontrado("La venta"));
        model.addAttribute("venta", v);
        model.addAttribute("devoluciones", devoluciones.findByVentaOrderByFechaDesc(v));
        return "caja/venta-detalle";
    }

    /** SDD-23: comprobante de la venta en PDF. */
    @GetMapping("/caja/ventas/{id}/pdf")
    public ResponseEntity<byte[]> ventaPdf(@PathVariable Long id) {
        Venta v = ventas.findById(id).orElseThrow(() -> Filtros.noEncontrado("La venta"));
        return Documentos.descarga(PdfDocumentos.comprobanteVenta(v), "Comprobante_" + v.getNumero() + ".pdf", MediaType.APPLICATION_PDF);
    }

    /**
     * SDD-29: el Administrador anula una venta con motivo. La venta se conserva marcada ANULADA y el
     * stock vuelve con movimientos REVERSION_VENTA en el kardex, todo en una sola transacción.
     */
    @PostMapping("/admin/ventas/{id}/anular")
    public String anular(@PathVariable Long id, @RequestParam(defaultValue = "") String motivo,
                         Authentication auth, RedirectAttributes aviso) {
        String m = motivo.trim();
        if (m.length() < 5 || m.length() > 300) {
            aviso.addFlashAttribute("error", "Escribe el motivo de la anulación (entre 5 y 300 caracteres).");
            return "redirect:/caja/ventas/" + id;
        }
        Usuario admin = Filtros.usuarioActual(usuarios, auth);
        try {
            Venta v = tx.execute(estado -> {
                Venta venta = ventas.findParaActualizar(id).orElseThrow(() -> Filtros.noEncontrado("La venta"));
                venta.anular(m, admin); // rechaza si ya está anulada o si tiene devoluciones
                for (VentaDetalle d : venta.getDetalles()) {
                    Producto p = productos.findParaActualizar(d.getProducto().getIdProducto()).orElseThrow();
                    movimientos.save(MovimientoInventario.registrar(p, TipoMovimiento.REVERSION_VENTA, d.getCantidad(),
                            admin, venta.getNumero(), "Anulación: " + m));
                }
                return venta;
            });
            int u = v.getTotalUnidades();
            aviso.addFlashAttribute("aviso", "Venta " + v.getNumero() + " anulada. "
                    + (u == 1 ? "La unidad volvió" : "Las " + u + " unidades volvieron")
                    + " al inventario y la reversión quedó en el kardex.");
        } catch (ReglaNegocioException e) {
            aviso.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/caja/ventas/" + id;
    }

    /**
     * Entrega de un pedido web: carga sus productos en la caja. Al cobrar la venta, el pedido
     * queda ENTREGADO. Los precios y la disponibilidad se validan de nuevo al cobrar.
     */
    @PostMapping("/caja/pedidos/{id}/cobrar")
    public String cobrarPedido(@PathVariable Long id, Authentication auth, HttpSession sesion, RedirectAttributes aviso) {
        PedidoCliente p = pedidos.findById(id).orElseThrow(() -> Filtros.noEncontrado("El pedido"));
        if (turnoAbierto(Filtros.usuarioActual(usuarios, auth)).isEmpty()) {
            aviso.addFlashAttribute("error", "Para entregar un pedido, primero abre tu turno de caja.");
            return "redirect:/caja/pedidos/" + id;
        }
        if (!p.isModificable()) {
            aviso.addFlashAttribute("error", "El pedido " + p.getCodigo() + " ya está " + p.getEstado().getEtiqueta().toLowerCase() + ".");
            return "redirect:/caja/pedidos/" + id;
        }
        CarritoVenta c = carrito(sesion);
        c.vaciar();
        for (PedidoDetalle d : p.getDetalles()) {
            Producto prod = productos.findById(d.getProducto().getIdProducto()).orElseThrow();
            c.agregar(prod, d.getCantidad());
        }
        sesion.setAttribute(PEDIDO_EN_CAJA, p.getIdPedido()); // la caja muestra el aviso del pedido en curso
        return "redirect:/caja/venta";
    }

    @GetMapping("/caja/ventas/buscar")
    public String buscarVenta(@RequestParam(defaultValue = "") String numero, RedirectAttributes aviso) {
        String n = numero.trim().toUpperCase();
        if (n.matches("\\d+")) n = String.format("V-%06d", Long.parseLong(n));
        Optional<Venta> v = ventas.findByNumeroIgnoreCase(n);
        if (v.isEmpty()) {
            aviso.addFlashAttribute("error", "No hay una venta con el número " + numero.trim() + ".");
            return "redirect:/caja/ventas";
        }
        return "redirect:/caja/ventas/" + v.get().getIdVenta();
    }

    // ---------- SDD-20: devoluciones ----------

    @GetMapping("/caja/ventas/{id}/devolucion")
    public String formularioDevolucion(@PathVariable Long id, Authentication auth, Model model, RedirectAttributes aviso) {
        if (turnoAbierto(Filtros.usuarioActual(usuarios, auth)).isEmpty()) {
            aviso.addFlashAttribute("error", "Para registrar una devolución, abre tu turno de caja: el reembolso sale del efectivo.");
            return "redirect:/caja/ventas/" + id;
        }
        Venta v = ventas.findById(id).orElseThrow(() -> Filtros.noEncontrado("La venta"));
        if (v.isAnulada()) {
            aviso.addFlashAttribute("error", "La venta " + v.getNumero() + " está anulada: no admite devoluciones.");
            return "redirect:/caja/ventas/" + id;
        }
        model.addAttribute("venta", v);
        return "caja/devolucion-form";
    }

    @PostMapping("/caja/ventas/{id}/devolucion")
    public String devolver(@PathVariable Long id, @RequestParam(defaultValue = "") String motivo,
                           @RequestParam Map<String, String> params, Authentication auth, RedirectAttributes aviso) {
        Map<Long, int[]> unidades = new LinkedHashMap<>();
        params.forEach((k, v) -> {
            int indice = k.startsWith("bueno_") ? 0 : k.startsWith("danado_") ? 1 : -1;
            if (indice < 0) return;
            try {
                Long idDetalle = Long.valueOf(k.substring(k.indexOf('_') + 1));
                unidades.computeIfAbsent(idDetalle, x -> new int[2])[indice] = Filtros.entero(v);
            } catch (NumberFormatException ignorado) { /* campo alterado */ }
        });
        String m = motivo.trim();
        String error = null;
        if (unidades.values().stream().anyMatch(u -> u[0] < 0 || u[1] < 0)) error = "Las cantidades deben ser números enteros, cero o más.";
        else if (unidades.values().stream().allMatch(u -> u[0] + u[1] == 0)) error = "Escribe cuántas unidades devuelve el cliente.";
        else if (m.length() < 5 || m.length() > 300) error = "Escribe el motivo de la devolución (entre 5 y 300 caracteres).";
        if (error != null) {
            aviso.addFlashAttribute("error", error);
            return "redirect:/caja/ventas/" + id + "/devolucion";
        }
        Usuario cajero = Filtros.usuarioActual(usuarios, auth);
        try {
            Devolucion d = tx.execute(estado -> {
                TurnoCaja turno = turnoAbierto(cajero)
                        .orElseThrow(() -> new ReglaNegocioException("Tu turno de caja no está abierto."));
                Venta venta = ventas.findParaActualizar(id).orElseThrow(() -> Filtros.noEncontrado("La venta"));
                if (venta.isAnulada()) {
                    throw new ReglaNegocioException("La venta " + venta.getNumero() + " está anulada: no admite devoluciones.");
                }
                Devolucion dev = new Devolucion(venta, turno, cajero, m);
                for (VentaDetalle det : venta.getDetalles()) {
                    int[] u = unidades.getOrDefault(det.getIdDetalle(), new int[2]);
                    // Cada valor ya llega entre 0 y Filtros.CANTIDAD_MAXIMA, así que la suma no se desborda.
                    int total = Math.addExact(u[0], u[1]);
                    if (total == 0) continue;
                    det.devolver(total); // rechaza cantidades no positivas o mayores que lo que queda por devolver
                    dev.agregar(new DevolucionDetalle(det, u[0], u[1]));
                }
                dev = devoluciones.save(dev);
                dev.setCodigo(String.format("DV-%05d", dev.getIdDevolucion()));
                for (DevolucionDetalle dd : dev.getDetalles()) {
                    if (dd.getCantidadBuenEstado() > 0) {
                        Producto p = productos.findParaActualizar(dd.getVentaDetalle().getProducto().getIdProducto()).orElseThrow();
                        movimientos.save(MovimientoInventario.registrar(p, TipoMovimiento.ENTRADA_DEVOLUCION,
                                dd.getCantidadBuenEstado(), cajero, dev.getCodigo(), "Devolución de " + venta.getNumero()));
                    }
                }
                ventas.save(venta);
                return dev;
            });
            int danadas = d.getDetalles().stream().mapToInt(DevolucionDetalle::getCantidadDanada).sum();
            aviso.addFlashAttribute("aviso", "Devolución " + d.getCodigo() + " registrada. Reembolsa $"
                    + Formato.pesos(d.getReembolso()) + " en efectivo."
                    + (danadas == 1 ? " La unidad dañada no vuelve al inventario."
                    : danadas > 1 ? " Las " + danadas + " unidades dañadas no vuelven al inventario." : ""));
            return "redirect:/caja/ventas/" + id;
        } catch (ReglaNegocioException e) {
            aviso.addFlashAttribute("error", e.getMessage() + " No se guardó la devolución.");
            return "redirect:/caja/ventas/" + id + "/devolucion";
        }
    }

    // ---------- apoyo ----------

    private Optional<TurnoCaja> turnoAbierto(Usuario cajero) {
        return turnos.findFirstByCajeroAndEstado(cajero, EstadoTurno.ABIERTO);
    }

    /**
     * Efectivo que debería haber: base + efectivo neto de las ventas − reembolsos de devoluciones.
     * Las ventas anuladas no cuentan: al anular, el dinero se le devuelve al cliente.
     */
    private BigDecimal efectivoEsperado(TurnoCaja t) {
        BigDecimal ventasEfectivo = ventas.findByTurnoOrderByFechaDesc(t).stream().filter(v -> !v.isAnulada())
                .map(Venta::getEfectivoNeto).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal reembolsos = devoluciones.findByTurnoOrderByFechaDesc(t).stream()
                .map(Devolucion::getReembolso).reduce(BigDecimal.ZERO, BigDecimal::add);
        return t.getBaseInicial().add(ventasEfectivo).subtract(reembolsos);
    }

    private void resumenTurno(TurnoCaja t, Model model) {
        List<Venta> lista = ventas.findByTurnoOrderByFechaDesc(t);
        List<Devolucion> devs = devoluciones.findByTurnoOrderByFechaDesc(t);
        model.addAttribute("ventas", lista);
        model.addAttribute("devolucionesTurno", devs);
        model.addAttribute("totalVendido", lista.stream().filter(v -> !v.isAnulada()).map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("totalReembolsado", devs.stream().map(Devolucion::getReembolso).reduce(BigDecimal.ZERO, BigDecimal::add));
        model.addAttribute("efectivoEsperado", efectivoEsperado(t));
    }

    static CarritoVenta carrito(HttpSession sesion) {
        CarritoVenta c = (CarritoVenta) sesion.getAttribute(CarritoVenta.ATRIBUTO);
        if (c == null) {
            c = new CarritoVenta();
            sesion.setAttribute(CarritoVenta.ATRIBUTO, c);
        }
        return c;
    }
}

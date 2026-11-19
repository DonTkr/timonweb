package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.model.EstadoCompra;
import co.edu.uts.timonweb.model.EstadoPedido;
import co.edu.uts.timonweb.model.EstadoTurno;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.repository.CompraRepository;
import co.edu.uts.timonweb.repository.PedidoClienteRepository;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ResumenVentas;
import co.edu.uts.timonweb.repository.TurnoCajaRepository;
import co.edu.uts.timonweb.repository.VentaDia;
import co.edu.uts.timonweb.repository.VentaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dashboard gerencial del Administrador (SDD-28). Cada cifra sale de una consulta agregada
 * JPA/JPQL con parámetros nombrados: ventas del día, productos bajo el mínimo, pedidos
 * pendientes, turnos abiertos, compras por recibir y ventas de los últimos 7 días.
 */
@Controller
public class DashboardController {

    private static final DateTimeFormatter DIA_CORTO = DateTimeFormatter.ofPattern("EEE d", Locale.forLanguageTag("es-CO"));

    private final VentaRepository ventas;
    private final ProductoRepository productos;
    private final PedidoClienteRepository pedidos;
    private final TurnoCajaRepository turnos;
    private final CompraRepository compras;

    public DashboardController(VentaRepository ventas, ProductoRepository productos, PedidoClienteRepository pedidos,
                               TurnoCajaRepository turnos, CompraRepository compras) {
        this.ventas = ventas;
        this.productos = productos;
        this.pedidos = pedidos;
        this.turnos = turnos;
        this.compras = compras;
    }

    @GetMapping({"/admin", "/admin/dashboard"})
    public String dashboard(Model model) {
        LocalDate hoy = LocalDate.now();
        LocalDateTime inicioHoy = hoy.atStartOfDay(), finHoy = hoy.plusDays(1).atStartOfDay();

        ResumenVentas deHoy = ventas.resumen(inicioHoy, finHoy);
        ResumenVentas deAyer = ventas.resumen(inicioHoy.minusDays(1), inicioHoy);
        model.addAttribute("hoy", hoy);
        model.addAttribute("ventasHoy", deHoy);
        model.addAttribute("unidadesHoy", ventas.unidadesVendidas(inicioHoy, finHoy));
        model.addAttribute("ticketHoy", deHoy.getCantidad() == 0 ? BigDecimal.ZERO
                : deHoy.getTotal().divide(BigDecimal.valueOf(deHoy.getCantidad()), 0, RoundingMode.HALF_UP));
        model.addAttribute("comparacion", comparacion(deHoy.getTotal(), deAyer.getTotal()));

        model.addAttribute("stockBajo", productos.findConStockBajo());
        model.addAttribute("pedidosPendientes", pedidos.countByEstado(EstadoPedido.PENDIENTE));
        model.addAttribute("pedidosHoy", pedidos.countByEstadoAndFechaRecogida(EstadoPedido.PENDIENTE, hoy));
        List<TurnoCaja> abiertos = turnos.findByEstadoOrderByFechaAperturaAsc(EstadoTurno.ABIERTO);
        model.addAttribute("turnosAbiertos", abiertos);
        model.addAttribute("comprasPorRecibir", compras.countByEstadoIn(EnumSet.of(EstadoCompra.CONFIRMADA, EstadoCompra.PARCIAL)));

        LocalDateTime inicioSemana = hoy.minusDays(6).atStartOfDay();
        model.addAttribute("barras", barras(ventas.porDia(inicioSemana, finHoy), hoy));
        model.addAttribute("ventasSemana", ventas.resumen(inicioSemana, finHoy));
        model.addAttribute("masVendidos", ventas.masVendidos(inicioSemana, finHoy).stream().limit(5).toList());
        return "panel/admin";
    }

    /** Una barra de la gráfica de 7 días; la altura va en porcentaje del día más alto. */
    public record Barra(String etiqueta, LocalDate dia, long ventas, BigDecimal total, int altura, boolean esHoy) {
    }

    /** Siempre 7 barras, incluso los días sin ventas (altura 0). */
    static List<Barra> barras(List<VentaDia> datos, LocalDate hoy) {
        Map<LocalDate, VentaDia> porDia = datos.stream().collect(Collectors.toMap(VentaDia::dia, Function.identity()));
        BigDecimal max = datos.stream().map(VentaDia::total).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        List<Barra> res = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = hoy.minusDays(i);
            VentaDia v = porDia.get(d);
            BigDecimal total = v == null ? BigDecimal.ZERO : v.total();
            int altura = max.signum() == 0 ? 0
                    : total.multiply(BigDecimal.valueOf(100)).divide(max, 0, RoundingMode.HALF_UP).intValue();
            String etiqueta = i == 0 ? "Hoy" : DIA_CORTO.format(d).replace(".", "");
            res.add(new Barra(etiqueta, d, v == null ? 0 : v.cantidad(), total, altura, i == 0));
        }
        return res;
    }

    /** Texto corto de comparación contra ayer, p. ej. "12 % más que ayer". */
    static String comparacion(BigDecimal hoy, BigDecimal ayer) {
        if (ayer.signum() == 0) return hoy.signum() == 0 ? "Sin ventas ayer ni hoy" : "Ayer no hubo ventas";
        BigDecimal pct = hoy.subtract(ayer).multiply(BigDecimal.valueOf(100)).divide(ayer, 0, RoundingMode.HALF_UP);
        if (pct.signum() == 0) return "Igual que ayer";
        return pct.abs() + " % " + (pct.signum() > 0 ? "más" : "menos") + " que ayer";
    }
}

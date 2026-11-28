package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.exportacion.Documentos;
import co.edu.uts.timonweb.exportacion.ExcelReportes;
import co.edu.uts.timonweb.exportacion.WordDocumentos;
import co.edu.uts.timonweb.model.Venta;
import co.edu.uts.timonweb.repository.ProductoRepository;
import co.edu.uts.timonweb.repository.ResumenVentas;
import co.edu.uts.timonweb.repository.VentaRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Reportes descargables (endpoints MVC que devuelven archivos binarios, no REST).
 * SDD-21: ventas en Excel. SDD-22: inventario valorizado en Excel. SDD-25: informe ejecutivo en Word.
 * Las rutas /reportes/** son del Administrador, salvo el inventario, que también usa el Bodeguero.
 */
@Controller
public class ReporteController {

    static final int DIAS_MAXIMOS = 366;

    private final VentaRepository ventas;
    private final ProductoRepository productos;

    public ReporteController(VentaRepository ventas, ProductoRepository productos) {
        this.ventas = ventas;
        this.productos = productos;
    }

    /** Página de reportes: resumen del rango elegido y botones de descarga. */
    @GetMapping("/reportes")
    public String pagina(@RequestParam(required = false) String desde, @RequestParam(required = false) String hasta, Model model) {
        Rango r = rango(desde, hasta);
        model.addAttribute("desde", r.desde());
        model.addAttribute("hasta", r.hasta());
        model.addAttribute("error", r.error());
        List<Venta> lista = ventas.enRango(r.inicio(), r.fin());
        ResumenVentas res = ventas.resumen(r.inicio(), r.fin());
        BigDecimal reembolsos = ventas.reembolsos(r.inicio(), r.fin());
        model.addAttribute("lista", lista);
        model.addAttribute("resumen", res);
        model.addAttribute("reembolsos", reembolsos);
        model.addAttribute("neto", res.getTotal().subtract(reembolsos));
        model.addAttribute("anuladas", lista.stream().filter(Venta::isAnulada).count());
        model.addAttribute("productos", ventas.masVendidos(r.inicio(), r.fin()).stream().limit(5).toList());
        return "reportes/index";
    }

    /** SDD-21: ventas del rango en Excel. */
    @GetMapping("/reportes/ventas/excel")
    public ResponseEntity<byte[]> ventasExcel(@RequestParam(required = false) String desde, @RequestParam(required = false) String hasta) {
        Rango r = rango(desde, hasta);
        byte[] xlsx = ExcelReportes.ventas(ventas.enRango(r.inicio(), r.fin()), ventas.masVendidos(r.inicio(), r.fin()),
                ventas.reembolsos(r.inicio(), r.fin()), r.desde(), r.hasta());
        return Documentos.descarga(xlsx, "Ventas_El_Ancla.xlsx", Documentos.XLSX);
    }

    /** SDD-22: inventario valorizado con productos en alerta resaltados (Administrador y Bodeguero). */
    @GetMapping("/reportes/inventario/excel")
    public ResponseEntity<byte[]> inventarioExcel() {
        return Documentos.descarga(ExcelReportes.inventario(productos.findByActivoTrueOrderByNombre()),
                "Inventario_El_Ancla_" + LocalDate.now() + ".xlsx", Documentos.XLSX);
    }

    /** SDD-25: informe ejecutivo editable en Word. */
    @GetMapping("/reportes/ejecutivo/word")
    public ResponseEntity<byte[]> ejecutivoWord(@RequestParam(required = false) String desde, @RequestParam(required = false) String hasta) {
        Rango r = rango(desde, hasta);
        ResumenVentas res = ventas.resumen(r.inicio(), r.fin());
        long anuladas = ventas.enRango(r.inicio(), r.fin()).stream().filter(Venta::isAnulada).count();
        WordDocumentos.Indicadores ind = new WordDocumentos.Indicadores(res.getCantidad(), res.getTotal(),
                ventas.reembolsos(r.inicio(), r.fin()), ventas.unidadesVendidas(r.inicio(), r.fin()), anuladas);
        byte[] docx = WordDocumentos.informeEjecutivo(r.desde(), r.hasta(), ind,
                ventas.porDia(r.inicio(), r.fin()), ventas.masVendidos(r.inicio(), r.fin()));
        return Documentos.descarga(docx, "Informe_ejecutivo_El_Ancla.docx", Documentos.DOCX);
    }

    /** Rango de fechas del filtro. Por defecto, del primer día del mes a hoy. */
    record Rango(LocalDate desde, LocalDate hasta, String error) {
        LocalDateTime inicio() { return desde.atStartOfDay(); }
        LocalDateTime fin() { return hasta.plusDays(1).atStartOfDay(); }
    }

    static Rango rango(String desde, String hasta) {
        LocalDate hoy = LocalDate.now();
        LocalDate d = hoy.withDayOfMonth(1), h = hoy;
        String error = null;
        try {
            if (desde != null && !desde.isBlank()) d = LocalDate.parse(desde);
            if (hasta != null && !hasta.isBlank()) h = LocalDate.parse(hasta);
        } catch (DateTimeParseException e) {
            error = "Una de las fechas no es válida. Se muestra el mes actual.";
            d = hoy.withDayOfMonth(1);
            h = hoy;
        }
        if (d.isAfter(h)) {
            error = "La fecha inicial era posterior a la final: se intercambiaron.";
            LocalDate x = d; d = h; h = x;
        }
        if (ChronoUnit.DAYS.between(d, h) > DIAS_MAXIMOS) {
            error = "El rango máximo es de un año: se ajustó la fecha inicial.";
            d = h.minusDays(DIAS_MAXIMOS);
        }
        return new Rango(d, h, error);
    }
}

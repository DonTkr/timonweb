package co.edu.uts.timonweb.exportacion;

import co.edu.uts.timonweb.model.MedioPago;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Venta;
import co.edu.uts.timonweb.repository.ProductoVendido;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Reportes en Excel (.xlsx) con Apache POI.
 * SDD-21: ventas de un rango de fechas. SDD-22: inventario valorizado con alertas de stock.
 * Los totales y valores se escriben como fórmulas de Excel para que el archivo siga calculando.
 */
public final class ExcelReportes {

    private ExcelReportes() {
    }

    // ---------- SDD-21 ----------

    public static byte[] ventas(List<Venta> ventas, List<ProductoVendido> productos, BigDecimal reembolsos,
                                LocalDate desde, LocalDate hasta) {
        try (XSSFWorkbook libro = new XSSFWorkbook()) {
            Estilos e = new Estilos(libro);

            // Hoja 1: resumen
            Sheet resumen = libro.createSheet("Resumen");
            int f = titulo(resumen, e, "Ventas del " + Documentos.NEGOCIO,
                    "Del " + Documentos.fecha(desde) + " al " + Documentos.fecha(hasta), 2);
            long validas = ventas.stream().filter(v -> !v.isAnulada()).count();
            BigDecimal bruto = ventas.stream().filter(v -> !v.isAnulada()).map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            f = dato(resumen, e, f, "Ventas válidas", validas, false);
            f = dato(resumen, e, f, "Ventas anuladas", ventas.size() - validas, false);
            f = datoPesos(resumen, e, f, "Total vendido", bruto);
            f = datoPesos(resumen, e, f, "Reembolsos por devoluciones", reembolsos);
            Row neto = resumen.createRow(f);
            celda(neto, 0, "Ventas netas", e.negrita);
            Cell c = neto.createCell(1);
            c.setCellFormula("B" + (f - 1) + "-B" + f);
            c.setCellStyle(e.pesosTotal);
            resumen.setColumnWidth(0, 34 * 256);
            resumen.setColumnWidth(1, 18 * 256);

            // Hoja 2: detalle de ventas
            Sheet hoja = libro.createSheet("Ventas");
            int fila = titulo(hoja, e, "Detalle de ventas", "Del " + Documentos.fecha(desde) + " al " + Documentos.fecha(hasta), 9);
            String[] cab = {"Tiquete", "Fecha", "Cajero", "Unidades", "Efectivo", "Tarjeta", "Transferencia", "Total", "Estado"};
            encabezado(hoja, e, fila++, cab);
            int primera = fila + 1;
            for (Venta v : ventas) {
                Row r = hoja.createRow(fila++);
                CellStyle tx = v.isAnulada() ? e.anulado : e.texto;
                celda(r, 0, v.getNumero(), tx);
                celda(r, 1, Documentos.fechaHora(v.getFecha()), tx);
                celda(r, 2, v.getCajero().getNombreCompleto(), tx);
                numero(r, 3, v.getTotalUnidades(), e.entero);
                pesos(r, 4, v.pagadoCon(MedioPago.EFECTIVO).subtract(v.getCambio()), e.pesos);
                pesos(r, 5, v.pagadoCon(MedioPago.TARJETA), e.pesos);
                pesos(r, 6, v.pagadoCon(MedioPago.TRANSFERENCIA), e.pesos);
                pesos(r, 7, v.getTotal(), e.pesos);
                celda(r, 8, v.isAnulada() ? "Anulada" : "Válida", tx);
            }
            if (!ventas.isEmpty()) {
                Row t = hoja.createRow(fila);
                celda(t, 0, "Total de ventas válidas", e.negrita);
                for (int col = 3; col <= 7; col++) {
                    String l = String.valueOf((char) ('A' + col));
                    Cell s = t.createCell(col);
                    s.setCellFormula("SUMIF($I$" + primera + ":$I$" + fila + ",\"Válida\"," + l + primera + ":" + l + fila + ")");
                    s.setCellStyle(col == 3 ? e.enteroTotal : e.pesosTotal);
                }
                hoja.setAutoFilter(new CellRangeAddress(primera - 2, fila - 1, 0, 8));
            }
            hoja.createFreezePane(0, primera - 1);
            anchos(hoja, 12, 22, 24, 11, 14, 14, 15, 15, 11);

            // Hoja 3: productos vendidos
            Sheet prod = libro.createSheet("Productos");
            int fp = titulo(prod, e, "Productos más vendidos", "Unidades netas, descontando devoluciones", 5);
            encabezado(prod, e, fp++, new String[]{"Producto", "Unidades", "Ingresos", "Costo", "Margen bruto"});
            for (ProductoVendido p : productos) {
                Row r = prod.createRow(fp);
                celda(r, 0, p.nombre(), e.texto);
                numero(r, 1, p.unidades(), e.entero);
                pesos(r, 2, p.ingresos(), e.pesos);
                pesos(r, 3, p.costo(), e.pesos);
                Cell m = r.createCell(4);
                m.setCellFormula("C" + (fp + 1) + "-D" + (fp + 1));
                m.setCellStyle(e.pesos);
                fp++;
            }
            anchos(prod, 32, 11, 15, 15, 15);
            return bytes(libro);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // ---------- SDD-22 ----------

    public static byte[] inventario(List<Producto> productos) {
        try (XSSFWorkbook libro = new XSSFWorkbook()) {
            Estilos e = new Estilos(libro);
            Sheet hoja = libro.createSheet("Inventario");
            int fila = titulo(hoja, e, "Inventario valorizado del " + Documentos.NEGOCIO,
                    "Corte del " + Documentos.fechaHora(LocalDateTime.now()) + " Las filas resaltadas están en o por debajo del stock mínimo.", 10);
            encabezado(hoja, e, fila++, new String[]{"Código", "Producto", "Categoría", "Stock", "Mínimo",
                    "Costo unitario", "Valor al costo", "Precio de venta", "Valor a precio de venta", "Estado"});
            int primera = fila + 1;
            for (Producto p : productos) {
                Row r = hoja.createRow(fila);
                boolean bajo = p.isStockBajo();
                int n = fila + 1;
                celda(r, 0, p.getCodigo(), bajo ? e.alerta : e.texto);
                celda(r, 1, p.getNombre(), bajo ? e.alerta : e.texto);
                celda(r, 2, p.getCategoria().getNombre(), bajo ? e.alerta : e.texto);
                numero(r, 3, p.getStockActual(), bajo ? e.enteroAlerta : e.entero);
                numero(r, 4, p.getStockMinimo(), bajo ? e.enteroAlerta : e.entero);
                pesos(r, 5, p.getCostoReferencia() == null ? BigDecimal.ZERO : p.getCostoReferencia(), bajo ? e.pesosAlerta : e.pesos);
                formula(r, 6, "D" + n + "*F" + n, bajo ? e.pesosAlerta : e.pesos);
                pesos(r, 7, p.getPrecioVenta(), bajo ? e.pesosAlerta : e.pesos);
                formula(r, 8, "D" + n + "*H" + n, bajo ? e.pesosAlerta : e.pesos);
                celda(r, 9, bajo ? "Reponer" : "Suficiente", bajo ? e.alertaNegrita : e.texto);
                fila++;
            }
            if (!productos.isEmpty()) {
                Row t = hoja.createRow(fila);
                celda(t, 0, "Totales", e.negrita);
                formula(t, 3, "SUM(D" + primera + ":D" + fila + ")", e.enteroTotal);
                formula(t, 6, "SUM(G" + primera + ":G" + fila + ")", e.pesosTotal);
                formula(t, 8, "SUM(I" + primera + ":I" + fila + ")", e.pesosTotal);
                formula(t, 9, "COUNTIF(J" + primera + ":J" + fila + ",\"Reponer\")&\" por reponer\"", e.negrita);
                hoja.setAutoFilter(new CellRangeAddress(primera - 2, fila - 1, 0, 9));
            }
            hoja.createFreezePane(2, primera - 1);
            anchos(hoja, 12, 30, 20, 9, 9, 14, 15, 15, 20, 12);

            // Segunda hoja: solo lo que hay que reponer, con cantidad sugerida
            Sheet bajos = libro.createSheet("Por reponer");
            int fb = titulo(bajos, e, "Productos por reponer", "Sugerido: lo necesario para llegar al doble del stock mínimo.", 5);
            encabezado(bajos, e, fb++, new String[]{"Código", "Producto", "Stock", "Mínimo", "Sugerido a pedir"});
            for (Producto p : productos.stream().filter(Producto::isStockBajo).toList()) {
                Row r = bajos.createRow(fb);
                celda(r, 0, p.getCodigo(), e.texto);
                celda(r, 1, p.getNombre(), e.texto);
                numero(r, 2, p.getStockActual(), e.entero);
                numero(r, 3, p.getStockMinimo(), e.entero);
                formula(r, 4, "MAX(D" + (fb + 1) + "*2-C" + (fb + 1) + ",0)", e.enteroTotal);
                fb++;
            }
            anchos(bajos, 12, 30, 9, 9, 16);
            return bytes(libro);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    // ---------- apoyo ----------

    private static int titulo(Sheet hoja, Estilos e, String titulo, String sub, int columnas) {
        Row r0 = hoja.createRow(0);
        r0.setHeightInPoints(26);
        celda(r0, 0, titulo, e.titulo);
        hoja.addMergedRegion(new CellRangeAddress(0, 0, 0, Math.max(columnas - 1, 1)));
        Row r1 = hoja.createRow(1);
        celda(r1, 0, sub, e.subtitulo);
        hoja.addMergedRegion(new CellRangeAddress(1, 1, 0, Math.max(columnas - 1, 1)));
        return 3;
    }

    private static void encabezado(Sheet hoja, Estilos e, int fila, String[] textos) {
        Row r = hoja.createRow(fila);
        r.setHeightInPoints(20);
        for (int i = 0; i < textos.length; i++) celda(r, i, textos[i], e.encabezado);
    }

    private static int dato(Sheet hoja, Estilos e, int fila, String etiqueta, long valor, boolean total) {
        Row r = hoja.createRow(fila);
        celda(r, 0, etiqueta, e.texto);
        numero(r, 1, valor, total ? e.enteroTotal : e.entero);
        return fila + 1;
    }

    private static int datoPesos(Sheet hoja, Estilos e, int fila, String etiqueta, BigDecimal valor) {
        Row r = hoja.createRow(fila);
        celda(r, 0, etiqueta, e.texto);
        pesos(r, 1, valor, e.pesos);
        return fila + 1;
    }

    private static void celda(Row r, int col, String valor, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellValue(valor);
        c.setCellStyle(estilo);
    }

    private static void numero(Row r, int col, long valor, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellValue(valor);
        c.setCellStyle(estilo);
    }

    private static void pesos(Row r, int col, BigDecimal valor, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellValue(valor == null ? 0 : valor.doubleValue());
        c.setCellStyle(estilo);
    }

    private static void formula(Row r, int col, String formula, CellStyle estilo) {
        Cell c = r.createCell(col);
        c.setCellFormula(formula);
        c.setCellStyle(estilo);
    }

    private static void anchos(Sheet hoja, int... caracteres) {
        for (int i = 0; i < caracteres.length; i++) hoja.setColumnWidth(i, caracteres[i] * 256);
    }

    private static byte[] bytes(XSSFWorkbook libro) throws IOException {
        libro.setForceFormulaRecalculation(true);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        libro.write(out);
        return out.toByteArray();
    }

    /** Estilos del libro: tipografía Arial, texto casi negro, encabezados con fondo gris claro. */
    private static final class Estilos {
        final CellStyle titulo, subtitulo, encabezado, texto, negrita, entero, enteroTotal, pesos, pesosTotal,
                anulado, alerta, alertaNegrita, enteroAlerta, pesosAlerta;

        Estilos(XSSFWorkbook libro) {
            XSSFColor tinta = color(0x1D, 0x1D, 0x1F), gris = color(0x6E, 0x6E, 0x73), fondo = color(0xF5, 0xF5, 0xF7),
                    rojoSuave = color(0xFD, 0xEC, 0xEC), rojo = color(0xD7, 0x00, 0x15), linea = color(0xD2, 0xD2, 0xD7);
            short fmtPesos = libro.createDataFormat().getFormat("\"$\"#,##0;-\"$\"#,##0");
            short fmtEntero = libro.createDataFormat().getFormat("#,##0");

            titulo = estilo(libro, fuente(libro, 16, true, tinta), null, null);
            subtitulo = estilo(libro, fuente(libro, 10, false, gris), null, null);
            encabezado = estilo(libro, fuente(libro, 10, true, tinta), fondo, linea);
            texto = estilo(libro, fuente(libro, 10, false, tinta), null, linea);
            negrita = estilo(libro, fuente(libro, 10, true, tinta), null, null);
            entero = numerico(libro, fuente(libro, 10, false, tinta), null, linea, fmtEntero);
            enteroTotal = numerico(libro, fuente(libro, 10, true, tinta), null, null, fmtEntero);
            pesos = numerico(libro, fuente(libro, 10, false, tinta), null, linea, fmtPesos);
            pesosTotal = numerico(libro, fuente(libro, 11, true, tinta), null, null, fmtPesos);
            anulado = estilo(libro, fuente(libro, 10, false, gris), null, linea);
            ((XSSFFont) libro.getFontAt(anulado.getFontIndex())).setStrikeout(true);
            alerta = estilo(libro, fuente(libro, 10, false, tinta), rojoSuave, linea);
            alertaNegrita = estilo(libro, fuente(libro, 10, true, rojo), rojoSuave, linea);
            enteroAlerta = numerico(libro, fuente(libro, 10, false, tinta), rojoSuave, linea, fmtEntero);
            pesosAlerta = numerico(libro, fuente(libro, 10, false, tinta), rojoSuave, linea, fmtPesos);
        }

        private static XSSFColor color(int r, int g, int b) {
            return new XSSFColor(new byte[]{(byte) r, (byte) g, (byte) b}, null);
        }

        private static Font fuente(XSSFWorkbook libro, int puntos, boolean negrita, XSSFColor color) {
            XSSFFont f = libro.createFont();
            f.setFontName("Arial");
            f.setFontHeightInPoints((short) puntos);
            f.setBold(negrita);
            f.setColor(color);
            return f;
        }

        private static CellStyle estilo(XSSFWorkbook libro, Font fuente, XSSFColor fondo, XSSFColor linea) {
            XSSFCellStyle s = libro.createCellStyle();
            s.setFont(fuente);
            if (fondo != null) {
                s.setFillForegroundColor(fondo);
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (linea != null) {
                s.setBorderBottom(BorderStyle.THIN);
                s.setBottomBorderColor(linea);
            }
            return s;
        }

        private static CellStyle numerico(XSSFWorkbook libro, Font fuente, XSSFColor fondo, XSSFColor linea, short formato) {
            CellStyle s = estilo(libro, fuente, fondo, linea);
            s.setDataFormat(formato);
            s.setAlignment(HorizontalAlignment.RIGHT);
            return s;
        }
    }
}

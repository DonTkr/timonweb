package co.edu.uts.timonweb.exportacion;

import co.edu.uts.timonweb.model.Compra;
import co.edu.uts.timonweb.model.CompraDetalle;
import co.edu.uts.timonweb.model.ConteoDetalle;
import co.edu.uts.timonweb.model.ConteoFisico;
import co.edu.uts.timonweb.repository.ProductoVendido;
import co.edu.uts.timonweb.repository.VentaDia;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.TableRowAlign;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Documentos Word (.docx) editables con Apache POI.
 * SDD-25: informe ejecutivo. SDD-26: acta de conteo físico. SDD-27: orden de compra para el proveedor.
 */
public final class WordDocumentos {

    private static final String FUENTE = "Arial";
    private static final String TINTA = "1D1D1F";
    private static final String GRIS = "6E6E73";
    private static final String AZUL = "0071E3";
    private static final String ROJO = "D70015";
    private static final String FONDO = "F5F5F7";
    private static final String LINEA = "D2D2D7";

    private WordDocumentos() {
    }

    // ---------- SDD-25: informe ejecutivo ----------

    public record Indicadores(long ventas, BigDecimal vendido, BigDecimal reembolsos, long unidades, long anuladas) {
    }

    public static byte[] informeEjecutivo(LocalDate desde, LocalDate hasta, Indicadores ind,
                                          List<VentaDia> porDia, List<ProductoVendido> productos) {
        return generar(doc -> {
            encabezado(doc, "Informe ejecutivo de ventas", "Del " + Documentos.fecha(desde) + " al " + Documentos.fecha(hasta));

            BigDecimal neto = ind.vendido().subtract(ind.reembolsos());
            BigDecimal ingresos = productos.stream().map(ProductoVendido::ingresos).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal costo = productos.stream().map(ProductoVendido::costo).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal margen = ingresos.subtract(costo);
            String pctMargen = ingresos.signum() == 0 ? "0 %"
                    : margen.multiply(BigDecimal.valueOf(100)).divide(ingresos, 1, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " %";
            BigDecimal ticket = ind.ventas() == 0 ? BigDecimal.ZERO
                    : ind.vendido().divide(BigDecimal.valueOf(ind.ventas()), 0, RoundingMode.HALF_UP);

            titulo2(doc, "Resumen");
            texto(doc, "En el periodo se registraron " + plural(ind.ventas(), "venta válida", "ventas válidas") + " por "
                    + Documentos.pesos(ind.vendido()) + ", con " + plural(ind.unidades(), "unidad vendida", "unidades vendidas")
                    + ". Después de reembolsos por devoluciones, las ventas netas fueron de " + Documentos.pesos(neto)
                    + ". El margen bruto estimado es de " + Documentos.pesos(margen) + " (" + pctMargen + " sobre lo vendido)."
                    + (ind.anuladas() == 1 ? " Se anuló 1 venta, que no suma en estas cifras."
                    : ind.anuladas() > 1 ? " Se anularon " + ind.anuladas() + " ventas, que no suman en estas cifras." : ""));

            XWPFTable kpi = tabla(doc, "Indicador", "Valor");
            fila(kpi, "Ventas válidas", String.valueOf(ind.ventas()));
            fila(kpi, "Total vendido", Documentos.pesos(ind.vendido()));
            fila(kpi, "Reembolsos por devoluciones", Documentos.pesos(ind.reembolsos()));
            fila(kpi, "Ventas netas", Documentos.pesos(neto));
            fila(kpi, "Ticket promedio", Documentos.pesos(ticket));
            fila(kpi, "Margen bruto estimado", Documentos.pesos(margen) + " (" + pctMargen + ")");
            alinearDerecha(kpi, 1);

            titulo2(doc, "Ventas por día");
            if (porDia.isEmpty()) {
                texto(doc, "No hubo ventas en el periodo.");
            } else {
                XWPFTable t = tabla(doc, "Día", "Ventas", "Total");
                for (VentaDia d : porDia) fila(t, Documentos.fecha(d.dia()), String.valueOf(d.cantidad()), Documentos.pesos(d.total()));
                alinearDerecha(t, 1, 2);
            }

            titulo2(doc, "Productos más vendidos y margen");
            if (productos.isEmpty()) {
                texto(doc, "No hubo productos vendidos en el periodo.");
            } else {
                XWPFTable t = tabla(doc, "Producto", "Unidades", "Ingresos", "Costo", "Margen");
                for (ProductoVendido p : productos.stream().limit(15).toList()) {
                    fila(t, p.nombre(), String.valueOf(p.unidades()), Documentos.pesos(p.ingresos()),
                            Documentos.pesos(p.costo()), Documentos.pesos(p.getMargen()));
                }
                alinearDerecha(t, 1, 2, 3, 4);
                nota(doc, "El margen usa el costo de referencia que tenía cada producto al momento de la venta. "
                        + "Los productos sin costo registrado cuentan con costo cero.");
            }
            pie(doc);
        });
    }

    // ---------- SDD-26: acta de conteo físico ----------

    public static byte[] actaConteo(ConteoFisico c) {
        return generar(doc -> {
            encabezado(doc, "Acta de conteo físico " + c.getCodigo(), "Categoría: " + c.getCategoria().getNombre());

            texto(doc, "El " + Documentos.fechaHora(c.getFecha()) + ", " + c.getResponsable().getNombreCompleto()
                    + " realizó el conteo físico de los productos de la categoría " + c.getCategoria().getNombre()
                    + " en la bodega del " + Documentos.NEGOCIO + ". Se " + (c.getDetalles().size() == 1 ? "contó 1 producto" : "contaron " + c.getDetalles().size() + " productos")
                    + (c.getConDiferencia() == 0 ? " y no se encontraron diferencias con el sistema."
                    : c.getConDiferencia() == 1 ? ". Uno tuvo diferencia frente al sistema y se ajustó en el kardex con la referencia " + c.getCodigo() + "."
                    : ". " + c.getConDiferencia() + " tuvieron diferencias frente al sistema y se ajustaron en el kardex con la referencia " + c.getCodigo() + "."));

            XWPFTable t = tabla(doc, "Código", "Producto", "Sistema", "Contado", "Diferencia");
            for (ConteoDetalle d : c.getDetalles()) {
                int dif = d.getDiferencia();
                XWPFTableRow r = fila(t, d.getProducto().getCodigo(), d.getProducto().getNombre(),
                        String.valueOf(d.getCantidadSistema()), String.valueOf(d.getCantidadContada()),
                        dif == 0 ? "Sin diferencia" : (dif > 0 ? "+" + dif : "−" + (-dif)));
                if (dif != 0) colorTexto(r.getCell(4), ROJO, true);
            }
            alinearDerecha(t, 2, 3, 4);

            if (c.getObservacion() != null) {
                titulo2(doc, "Observaciones");
                texto(doc, c.getObservacion());
            }
            firmas(doc, "Responsable del conteo", c.getResponsable().getNombreCompleto(), "Revisó", "Nombre y cargo");
            pie(doc);
        });
    }

    // ---------- SDD-27: orden de compra ----------

    public static byte[] ordenCompra(Compra c) {
        return generar(doc -> {
            encabezado(doc, "Orden de compra " + c.getCodigo(), "Emitida el " + Documentos.fecha(c.getFecha()));

            XWPFTable datos = tabla(doc, "Proveedor", "Datos de contacto");
            String contacto = String.join("\n", List.of(
                    c.getProveedor().getNit() == null ? "" : "NIT " + c.getProveedor().getNit(),
                    c.getProveedor().getTelefono() == null ? "" : "Tel. " + c.getProveedor().getTelefono(),
                    c.getProveedor().getCorreo() == null ? "" : c.getProveedor().getCorreo(),
                    c.getProveedor().getDireccion() == null ? "" : c.getProveedor().getDireccion()).stream().filter(s -> !s.isEmpty()).toList());
            fila(datos, c.getProveedor().getNombre(), contacto.isEmpty() ? "Sin datos de contacto registrados" : contacto);

            texto(doc, "Solicitamos el despacho de los siguientes productos al " + Documentos.NEGOCIO + ", "
                    + Documentos.DIRECCION + ", con los costos unitarios acordados:");

            XWPFTable t = tabla(doc, "Código", "Producto", "Cantidad", "Costo unitario", "Subtotal");
            for (CompraDetalle d : c.getDetalles()) {
                fila(t, d.getProducto().getCodigo(), d.getProducto().getNombre(), String.valueOf(d.getCantidadPedida()),
                        Documentos.pesos(d.getCostoUnitario()), Documentos.pesos(d.getSubtotal()));
            }
            XWPFTableRow total = fila(t, "", "Total de la orden", String.valueOf(c.getUnidadesPedidas()), "", Documentos.pesos(c.getTotal()));
            for (XWPFTableCell celda : total.getTableCells()) colorTexto(celda, TINTA, true);
            alinearDerecha(t, 2, 3, 4);

            if (c.getObservacion() != null) {
                titulo2(doc, "Observaciones");
                texto(doc, c.getObservacion());
            }
            firmas(doc, "Jefe de compras", c.getCreadoPor().getNombreCompleto(), "Recibido por el proveedor", "Nombre, firma y fecha");
            pie(doc);
        });
    }

    // ---------- apoyo ----------

    private static String plural(long n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    private interface Contenido {
        void escribir(XWPFDocument doc);
    }

    private static byte[] generar(Contenido contenido) {
        try (XWPFDocument doc = new XWPFDocument()) {
            contenido.escribir(doc);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void encabezado(XWPFDocument doc, String titulo, String subtitulo) {
        XWPFParagraph m = doc.createParagraph();
        run(m, Documentos.NEGOCIO.toUpperCase(), 9, true, AZUL);
        XWPFParagraph s = doc.createParagraph();
        s.setSpacingAfter(240);
        run(s, Documentos.SISTEMA + ", " + Documentos.DIRECCION, 9, false, GRIS);
        XWPFParagraph t = doc.createParagraph();
        t.setStyle("Title");
        t.setSpacingAfter(60);
        run(t, titulo, 22, true, TINTA);
        XWPFParagraph st = doc.createParagraph();
        st.setSpacingAfter(240);
        run(st, subtitulo, 11, false, GRIS);
    }

    private static void titulo2(XWPFDocument doc, String texto) {
        XWPFParagraph p = doc.createParagraph();
        p.setStyle("Heading2");
        p.setSpacingBefore(280);
        p.setSpacingAfter(100);
        run(p, texto, 13, true, TINTA);
    }

    private static void texto(XWPFDocument doc, String texto) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingAfter(160);
        p.setSpacingBetween(1.25);
        run(p, texto, 10.5, false, TINTA);
    }

    private static void nota(XWPFDocument doc, String texto) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(80);
        run(p, texto, 8.5, false, GRIS);
    }

    private static XWPFRun run(XWPFParagraph p, String texto, double puntos, boolean negrita, String color) {
        XWPFRun r = p.createRun();
        String[] lineas = texto.split("\n", -1);
        for (int i = 0; i < lineas.length; i++) {
            if (i > 0) r.addBreak();
            r.setText(lineas[i]);
        }
        r.setFontFamily(FUENTE);
        r.setFontSize(puntos);
        r.setBold(negrita);
        r.setColor(color);
        return r;
    }

    private static XWPFTable tabla(XWPFDocument doc, String... cabeceras) {
        XWPFTable t = doc.createTable(1, cabeceras.length);
        t.setWidth("100%");
        t.setTableAlignment(TableRowAlign.LEFT);
        t.setTopBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, LINEA);
        t.setLeftBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, LINEA);
        t.setRightBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, LINEA);
        t.setInsideVBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, LINEA);
        t.setInsideHBorder(XWPFTable.XWPFBorderType.SINGLE, 4, 0, LINEA);
        t.setBottomBorder(XWPFTable.XWPFBorderType.SINGLE, 4, 0, LINEA);
        t.setCellMargins(80, 100, 80, 100);
        XWPFTableRow cab = t.getRow(0);
        cab.setRepeatHeader(true);
        for (int i = 0; i < cabeceras.length; i++) {
            XWPFTableCell c = cab.getCell(i);
            c.setColor(FONDO);
            escribirCelda(c, cabeceras[i], 9, true, GRIS);
        }
        return t;
    }

    private static XWPFTableRow fila(XWPFTable t, String... valores) {
        XWPFTableRow r = t.createRow();
        for (int i = 0; i < valores.length; i++) escribirCelda(r.getCell(i), valores[i], 10, false, TINTA);
        return r;
    }

    private static void escribirCelda(XWPFTableCell c, String texto, double puntos, boolean negrita, String color) {
        XWPFParagraph p = c.getParagraphs().get(0);
        p.getRuns().forEach(r -> r.setText("", 0));
        while (!p.getRuns().isEmpty()) p.removeRun(0);
        p.setSpacingAfter(0);
        run(p, texto, puntos, negrita, color);
    }

    private static void colorTexto(XWPFTableCell c, String color, boolean negrita) {
        c.getParagraphs().forEach(p -> p.getRuns().forEach(r -> { r.setColor(color); r.setBold(negrita); }));
    }

    private static void alinearDerecha(XWPFTable t, int... columnas) {
        for (XWPFTableRow r : t.getRows()) {
            for (int col : columnas) {
                if (col < r.getTableCells().size()) {
                    r.getCell(col).getParagraphs().forEach(p -> p.setAlignment(ParagraphAlignment.RIGHT));
                }
            }
        }
    }

    private static void firmas(XWPFDocument doc, String rol1, String nombre1, String rol2, String nombre2) {
        XWPFParagraph espacio = doc.createParagraph();
        espacio.setSpacingBefore(900);
        XWPFTable t = doc.createTable(1, 2);
        t.setWidth("100%");
        t.removeBorders();
        String[][] datos = {{rol1, nombre1}, {rol2, nombre2}};
        for (int i = 0; i < 2; i++) {
            XWPFTableCell c = t.getRow(0).getCell(i);
            XWPFParagraph linea = c.getParagraphs().get(0);
            run(linea, "______________________________", 10, false, GRIS);
            XWPFParagraph rol = c.addParagraph();
            run(rol, datos[i][0], 10, true, TINTA);
            XWPFParagraph nom = c.addParagraph();
            run(nom, datos[i][1], 9, false, GRIS);
        }
    }

    private static void pie(XWPFDocument doc) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(360);
        run(p, "Generado por " + Documentos.SISTEMA + " el " + Documentos.fechaHora(LocalDateTime.now()), 8.5, false, GRIS);
    }
}

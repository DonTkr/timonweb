package co.edu.uts.timonweb.exportacion;

import co.edu.uts.timonweb.model.Devolucion;
import co.edu.uts.timonweb.model.MedioPago;
import co.edu.uts.timonweb.model.PagoVenta;
import co.edu.uts.timonweb.model.PedidoCliente;
import co.edu.uts.timonweb.model.PedidoDetalle;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Venta;
import co.edu.uts.timonweb.model.VentaDetalle;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

/**
 * Documentos PDF con OpenPDF.
 * SDD-23: comprobante de venta y de pedido (con la leyenda de que no es factura electrónica).
 * SDD-24: arqueo del cierre de turno con espacio para firmas.
 */
public final class PdfDocumentos {

    private static final Color TINTA = new Color(0x1D, 0x1D, 0x1F);
    private static final Color GRIS = new Color(0x6E, 0x6E, 0x73);
    private static final Color LINEA = new Color(0xD2, 0xD2, 0xD7);
    private static final Color FONDO = new Color(0xF5, 0xF5, 0xF7);
    private static final Color AZUL = new Color(0x00, 0x71, 0xE3);
    private static final Color ROJO = new Color(0xD7, 0x00, 0x15);

    private static final Font MARCA = new Font(Font.HELVETICA, 9, Font.BOLD, AZUL);
    private static final Font TITULO = new Font(Font.HELVETICA, 18, Font.BOLD, TINTA);
    private static final Font NORMAL = new Font(Font.HELVETICA, 10, Font.NORMAL, TINTA);
    private static final Font NEGRITA = new Font(Font.HELVETICA, 10, Font.BOLD, TINTA);
    private static final Font PEQUENA = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, GRIS);
    private static final Font ETIQUETA = new Font(Font.HELVETICA, 8.5f, Font.BOLD, GRIS);
    private static final Font TOTAL = new Font(Font.HELVETICA, 14, Font.BOLD, TINTA);

    private PdfDocumentos() {
    }

    // ---------- SDD-23: comprobante de venta ----------

    public static byte[] comprobanteVenta(Venta v) {
        return generar(PageSize.A5, (doc, escritor) -> {
            encabezado(doc, "Comprobante de venta", v.getNumero());
            if (v.isAnulada()) {
                marcaDeAgua(escritor, "ANULADA");
            }
            doc.add(ficha(new String[][]{
                    {"Fecha", Documentos.fechaHora(v.getFecha())},
                    {"Cajero", v.getCajero().getNombreCompleto()},
                    {"Tiquete", v.getNumero()}}));

            PdfPTable t = tabla(new float[]{5f, 1.2f, 2.2f, 1.3f, 2.4f}, "Producto", "Cant.", "Precio", "IVA", "Subtotal");
            for (VentaDetalle d : v.getDetalles()) {
                fila(t, d.getProducto().getNombre(), String.valueOf(d.getCantidad()), Documentos.pesos(d.getPrecioUnitario()),
                        d.getPorcentajeIva().intValue() + " %", Documentos.pesos(d.getSubtotal()));
            }
            doc.add(t);

            PdfPTable tot = totales();
            totalFila(tot, "Base gravable", Documentos.pesos(v.getBase()), false);
            totalFila(tot, "IVA incluido", Documentos.pesos(v.getIva()), false);
            totalFila(tot, "Total", Documentos.pesos(v.getTotal()), true);
            for (PagoVenta p : v.getPagos()) totalFila(tot, "Pago en " + p.getMedio().getEtiqueta().toLowerCase(), Documentos.pesos(p.getMonto()), false);
            totalFila(tot, "Cambio", Documentos.pesos(v.getCambio()), false);
            doc.add(tot);

            if (v.isAnulada()) {
                doc.add(aviso("Venta anulada el " + Documentos.fechaHora(v.getFechaAnulacion()) + " por "
                        + v.getAnuladaPor().getNombreCompleto() + ". Motivo: " + v.getMotivoAnulacion(), ROJO));
            }
            pie(doc);
        });
    }

    // ---------- SDD-23: comprobante de pedido ----------

    public static byte[] comprobantePedido(PedidoCliente p) {
        return generar(PageSize.A5, (doc, escritor) -> {
            encabezado(doc, "Pedido para recoger en tienda", p.getCodigo());
            if (p.getEstado().name().equals("CANCELADO")) {
                marcaDeAgua(escritor, "CANCELADO");
            }
            doc.add(ficha(new String[][]{
                    {"Cliente", p.getCliente().getNombreCompleto()},
                    {"Recoger el", Documentos.fecha(p.getFechaRecogida())},
                    {"Estado", p.getEstado().getEtiqueta()}}));

            PdfPTable t = tabla(new float[]{5.5f, 1.3f, 2.4f, 2.6f}, "Producto", "Cant.", "Precio", "Subtotal");
            for (PedidoDetalle d : p.getDetalles()) {
                fila(t, d.getProducto().getNombre(), String.valueOf(d.getCantidad()),
                        Documentos.pesos(d.getPrecioUnitario()), Documentos.pesos(d.getSubtotal()));
            }
            doc.add(t);
            PdfPTable tot = totales();
            totalFila(tot, "Total estimado", Documentos.pesos(p.getTotalEstimado()), true);
            doc.add(tot);
            doc.add(aviso("Presenta este comprobante en la caja. El valor final se confirma al pagar, según los precios del día.", GRIS));
            if (p.getMotivoCancelacion() != null) {
                doc.add(aviso("Cancelado: " + p.getMotivoCancelacion(), ROJO));
            }
            pie(doc);
        });
    }

    // ---------- SDD-24: arqueo de cierre de turno ----------

    public static byte[] arqueoTurno(TurnoCaja t, List<Venta> ventas, List<Devolucion> devoluciones) {
        return generar(PageSize.A4, (doc, escritor) -> {
            encabezado(doc, "Arqueo de caja", "Turno " + t.getIdTurno());
            doc.add(ficha(new String[][]{
                    {"Cajero", t.getCajero().getNombreCompleto()},
                    {"Apertura", Documentos.fechaHora(t.getFechaApertura())},
                    {"Cierre", t.getFechaCierre() == null ? "Turno abierto" : Documentos.fechaHora(t.getFechaCierre())}}));

            List<Venta> validas = ventas.stream().filter(v -> !v.isAnulada()).toList();
            BigDecimal efectivo = validas.stream().map(Venta::getEfectivoNeto).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal tarjeta = validas.stream().map(v -> v.pagadoCon(MedioPago.TARJETA)).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal transf = validas.stream().map(v -> v.pagadoCon(MedioPago.TRANSFERENCIA)).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal reembolsos = devoluciones.stream().map(Devolucion::getReembolso).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal vendido = validas.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

            doc.add(subtitulo("Movimiento del turno"));
            PdfPTable mov = tabla(new float[]{6f, 3f}, "Concepto", "Valor");
            fila(mov, "Ventas registradas (" + validas.size() + ")", Documentos.pesos(vendido));
            fila(mov, "Cobrado con tarjeta", Documentos.pesos(tarjeta));
            fila(mov, "Cobrado por transferencia", Documentos.pesos(transf));
            long anuladas = ventas.size() - validas.size();
            if (anuladas > 0) fila(mov, "Ventas anuladas (no suman)", String.valueOf(anuladas));
            doc.add(mov);

            doc.add(subtitulo("Efectivo"));
            PdfPTable ef = totales();
            totalFila(ef, "Base inicial", Documentos.pesos(t.getBaseInicial()), false);
            totalFila(ef, "Efectivo de ventas (menos cambio)", "+ " + Documentos.pesos(efectivo), false);
            totalFila(ef, "Reembolsos por devoluciones (" + devoluciones.size() + ")", "− " + Documentos.pesos(reembolsos), false);
            totalFila(ef, "Efectivo esperado", Documentos.pesos(t.getEfectivoEsperado()), true);
            totalFila(ef, "Efectivo contado", Documentos.pesos(t.getEfectivoContado()), true);
            BigDecimal dif = t.getDiferencia();
            String textoDif = dif == null ? "" : dif.signum() == 0 ? "Cuadra" : (dif.signum() > 0 ? "Sobran " : "Faltan ") + Documentos.pesos(dif.abs());
            totalFila(ef, "Diferencia", textoDif, true);
            doc.add(ef);

            if (t.getNota() != null) {
                doc.add(aviso("Nota del cajero: " + t.getNota(), dif != null && dif.signum() != 0 ? ROJO : GRIS));
            }

            // Espacio para firmas
            PdfPTable firmas = new PdfPTable(2);
            firmas.setWidthPercentage(100);
            firmas.setSpacingBefore(56);
            firmas.addCell(firma("Firma del cajero", t.getCajero().getNombreCompleto()));
            firmas.addCell(firma("Firma de quien recibe la caja", "Nombre y documento"));
            doc.add(firmas);
            pie(doc);
        });
    }

    // ---------- apoyo ----------

    private interface Contenido {
        void escribir(Document doc, PdfWriter escritor) throws Exception;
    }

    private static byte[] generar(Rectangle tamano, Contenido contenido) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(tamano, 36, 36, 36, 40);
        try {
            PdfWriter escritor = PdfWriter.getInstance(doc, out);
            doc.addTitle(Documentos.SISTEMA);
            doc.addCreator(Documentos.SISTEMA);
            doc.open();
            contenido.escribir(doc, escritor);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el PDF", e);
        } finally {
            if (doc.isOpen()) doc.close();
        }
        return out.toByteArray();
    }

    private static void encabezado(Document doc, String titulo, String codigo) throws Exception {
        Paragraph marca = new Paragraph(Documentos.NEGOCIO.toUpperCase(), MARCA);
        doc.add(marca);
        doc.add(new Paragraph(Documentos.SISTEMA + ", " + Documentos.DIRECCION, PEQUENA));
        Paragraph t = new Paragraph(titulo, TITULO);
        t.setSpacingBefore(14);
        doc.add(t);
        Paragraph c = new Paragraph(codigo, new Font(Font.HELVETICA, 11, Font.NORMAL, GRIS));
        c.setSpacingAfter(12);
        doc.add(c);
    }

    private static PdfPTable ficha(String[][] pares) {
        PdfPTable t = new PdfPTable(pares.length);
        t.setWidthPercentage(100);
        t.setSpacingAfter(14);
        for (String[] par : pares) {
            PdfPCell c = new PdfPCell();
            c.setBorder(Rectangle.NO_BORDER);
            c.setPaddingLeft(0);
            c.addElement(new Paragraph(par[0], ETIQUETA));
            c.addElement(new Paragraph(par[1], NORMAL));
            t.addCell(c);
        }
        return t;
    }

    private static Paragraph subtitulo(String texto) {
        Paragraph p = new Paragraph(texto, new Font(Font.HELVETICA, 12, Font.BOLD, TINTA));
        p.setSpacingBefore(12);
        p.setSpacingAfter(6);
        return p;
    }

    private static PdfPTable tabla(float[] anchos, String... cabeceras) throws Exception {
        PdfPTable t = new PdfPTable(anchos);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        for (int i = 0; i < cabeceras.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(cabeceras[i], ETIQUETA));
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(LINEA);
            c.setPaddingBottom(6);
            c.setPaddingLeft(i == 0 ? 0 : 4);
            c.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            t.addCell(c);
        }
        return t;
    }

    private static void fila(PdfPTable t, String... valores) {
        for (int i = 0; i < valores.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(valores[i], NORMAL));
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(LINEA);
            c.setPaddingTop(6);
            c.setPaddingBottom(7);
            c.setPaddingLeft(i == 0 ? 0 : 4);
            c.setHorizontalAlignment(i == 0 ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT);
            t.addCell(c);
        }
    }

    private static PdfPTable totales() throws Exception {
        PdfPTable t = new PdfPTable(new float[]{6f, 3f});
        t.setWidthPercentage(100);
        t.setSpacingBefore(8);
        return t;
    }

    private static void totalFila(PdfPTable t, String etiqueta, String valor, boolean destacado) {
        PdfPCell a = new PdfPCell(new Phrase(etiqueta, destacado ? NEGRITA : NORMAL));
        PdfPCell b = new PdfPCell(new Phrase(valor, destacado ? TOTAL : NORMAL));
        for (PdfPCell c : new PdfPCell[]{a, b}) {
            c.setBorder(Rectangle.NO_BORDER);
            c.setPaddingLeft(0);
            c.setPaddingTop(3);
            c.setPaddingBottom(3);
        }
        b.setHorizontalAlignment(Element.ALIGN_RIGHT);
        t.addCell(a);
        t.addCell(b);
    }

    private static PdfPTable aviso(String texto, Color color) {
        PdfPTable t = new PdfPTable(1);
        t.setWidthPercentage(100);
        t.setSpacingBefore(12);
        PdfPCell c = new PdfPCell(new Phrase(texto, new Font(Font.HELVETICA, 9, Font.NORMAL, color)));
        c.setBorder(Rectangle.NO_BORDER);
        c.setBackgroundColor(FONDO);
        c.setPadding(8);
        t.addCell(c);
        return t;
    }

    private static PdfPCell firma(String rol, String detalle) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingRight(18);
        c.addElement(new Chunk(new org.openpdf.text.pdf.draw.LineSeparator(0.6f, 100, GRIS, Element.ALIGN_LEFT, 0)));
        c.addElement(new Paragraph(rol, NEGRITA));
        c.addElement(new Paragraph(detalle, PEQUENA));
        return c;
    }

    private static void pie(Document doc) throws Exception {
        Paragraph p = new Paragraph(Documentos.NO_ES_FACTURA, PEQUENA);
        p.setSpacingBefore(18);
        doc.add(p);
        doc.add(new Paragraph("Generado por " + Documentos.SISTEMA + " el " + Documentos.fechaHora(java.time.LocalDateTime.now()), PEQUENA));
    }

    private static void marcaDeAgua(PdfWriter escritor, String texto) {
        PdfContentByte lienzo = escritor.getDirectContentUnder();
        Rectangle pagina = escritor.getPageSize();
        lienzo.saveState();
        org.openpdf.text.pdf.PdfGState transparencia = new org.openpdf.text.pdf.PdfGState();
        transparencia.setFillOpacity(0.12f);
        lienzo.setGState(transparencia);
        lienzo.beginText();
        lienzo.setColorFill(ROJO);
        lienzo.setFontAndSize(new Font(Font.HELVETICA).getCalculatedBaseFont(false), 64);
        lienzo.showTextAligned(Element.ALIGN_CENTER, texto, pagina.getWidth() / 2, pagina.getHeight() / 2, 35);
        lienzo.endText();
        lienzo.restoreState();
    }
}

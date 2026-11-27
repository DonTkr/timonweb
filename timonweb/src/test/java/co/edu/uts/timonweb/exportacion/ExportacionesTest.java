package co.edu.uts.timonweb.exportacion;

import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.model.Compra;
import co.edu.uts.timonweb.model.CompraDetalle;
import co.edu.uts.timonweb.model.ConteoDetalle;
import co.edu.uts.timonweb.model.ConteoFisico;
import co.edu.uts.timonweb.model.PedidoCliente;
import co.edu.uts.timonweb.model.PedidoDetalle;
import co.edu.uts.timonweb.model.Producto;
import co.edu.uts.timonweb.model.Proveedor;
import co.edu.uts.timonweb.model.Rol;
import co.edu.uts.timonweb.model.TurnoCaja;
import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.model.Venta;
import co.edu.uts.timonweb.model.VentaDetalle;
import co.edu.uts.timonweb.repository.ProductoVendido;
import co.edu.uts.timonweb.repository.VentaDia;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exportaciones del Sprint 3 (SDD-21 a SDD-27). Cada documento se genera en memoria y se vuelve
 * a abrir con la misma librería (POI u OpenPDF) para comprobar que es un archivo válido y que
 * trae los datos que pide su criterio. No usa base de datos.
 */
class ExportacionesTest {

    // ---------- datos de prueba ----------

    private static Usuario usuario(String nombre, String rol) {
        Usuario u = new Usuario();
        u.setNombreCompleto(nombre);
        u.setCorreo(rol.toLowerCase() + "@prueba.test");
        u.setRol(new Rol(rol, rol));
        return u;
    }

    private static Producto producto(long id, String nombre, String precio, String iva, int stock, int minimo) {
        Producto p = new Producto();
        ReflectionTestUtils.setField(p, "idProducto", id);
        p.setCodigo("770900" + id);
        p.setNombre(nombre);
        p.setCategoria(new Categoria("Granos"));
        p.setPrecioVenta(new BigDecimal(precio));
        p.setPorcentajeIva(new BigDecimal(iva));
        p.setCostoReferencia(new BigDecimal(precio).multiply(new BigDecimal("0.7")));
        p.setStockActual(stock);
        p.setStockMinimo(minimo);
        return p;
    }

    private static final Usuario CAJERO = usuario("Sofía Ardila", Rol.CAJERO);

    private static Venta venta(String numero, Producto p, int cantidad) {
        Venta v = new Venta(new TurnoCaja(CAJERO, new BigDecimal("100000")), CAJERO);
        v.setNumero(numero);
        v.agregarLinea(new VentaDetalle(p, cantidad));
        v.pagar(v.getTotal(), null, null);
        return v;
    }

    private static String textoPdf(byte[] pdf) throws Exception {
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        PdfReader lector = new PdfReader(pdf);
        StringBuilder sb = new StringBuilder();
        PdfTextExtractor extractor = new PdfTextExtractor(lector);
        for (int i = 1; i <= lector.getNumberOfPages(); i++) sb.append(extractor.getTextFromPage(i)).append('\n');
        lector.close();
        return sb.toString();
    }

    private static String textoWord(byte[] docx) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docx));
             XWPFWordExtractor ex = new XWPFWordExtractor(doc)) {
            return ex.getText();
        }
    }

    private static List<String> columna(Sheet hoja, int col) {
        List<String> res = new ArrayList<>();
        for (Row r : hoja) {
            if (r.getCell(col) != null) res.add(r.getCell(col).toString());
        }
        return res;
    }

    // ---------- SDD-21 ----------

    @Test
    @DisplayName("SDD-21: el Excel de ventas abre, separa las anuladas y lista cada venta")
    void excelVentas() throws Exception {
        Producto arroz = producto(1, "Arroz blanco 500 g", "3200", "0", 40, 10);
        Venta valida = venta("V-000101", arroz, 3);
        Venta anulada = venta("V-000102", arroz, 1);
        anulada.anular("Cobro duplicado", usuario("Administración", Rol.ADMIN));

        byte[] xlsx = ExcelReportes.ventas(List.of(valida, anulada),
                List.of(new ProductoVendido("Arroz blanco 500 g", 3L, new BigDecimal("9600"), new BigDecimal("6720"))),
                BigDecimal.ZERO, LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 18));

        try (Workbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet resumen = libro.getSheet("Resumen");
            assertThat(resumen).isNotNull();
            assertThat(valorDe(resumen, "Ventas válidas")).isEqualTo(1);
            assertThat(valorDe(resumen, "Ventas anuladas")).isEqualTo(1);
            assertThat(valorDe(resumen, "Total vendido")).isEqualTo(9600); // la anulada no suma

            Sheet detalle = libro.getSheet("Ventas");
            assertThat(columna(detalle, 0)).contains("V-000101", "V-000102");
            assertThat(columna(detalle, 8)).contains("Válida", "Anulada");
            assertThat(columna(libro.getSheet("Productos"), 0)).contains("Arroz blanco 500 g");
        }
        assertThat(descarga(xlsx, "Ventas_El_Ancla.xlsx", Documentos.XLSX).getHeaders().getContentDisposition().getFilename())
                .isEqualTo("Ventas_El_Ancla.xlsx");
    }

    // ---------- SDD-22 ----------

    @Test
    @DisplayName("SDD-22: el inventario valorizado resalta y lista aparte los productos en o bajo el mínimo")
    void excelInventario() throws Exception {
        Producto bajo = producto(1, "Lenteja 500 g", "4500", "0", 3, 10);
        Producto bien = producto(2, "Frijol 500 g", "6200", "0", 40, 10);

        byte[] xlsx = ExcelReportes.inventario(List.of(bajo, bien));

        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet hoja = libro.getSheet("Inventario");
            Row filaBajo = null, filaBien = null;
            for (Row r : hoja) {
                String nombre = r.getCell(1) == null ? "" : r.getCell(1).toString();
                if (nombre.equals("Lenteja 500 g")) filaBajo = r;
                if (nombre.equals("Frijol 500 g")) filaBien = r;
            }
            assertThat(filaBajo).isNotNull();
            assertThat(filaBien).isNotNull();
            assertThat(filaBajo.getCell(9).getStringCellValue()).isEqualTo("Reponer");
            assertThat(filaBien.getCell(9).getStringCellValue()).isEqualTo("Suficiente");
            // El valor al costo es una fórmula viva: stock × costo
            assertThat(filaBajo.getCell(6).getCellFormula()).isEqualTo("D" + (filaBajo.getRowNum() + 1) + "*F" + (filaBajo.getRowNum() + 1));
            // La fila en alerta tiene otro relleno que la fila normal
            XSSFCellStyle alerta = (XSSFCellStyle) filaBajo.getCell(1).getCellStyle();
            XSSFCellStyle normal = (XSSFCellStyle) filaBien.getCell(1).getCellStyle();
            assertThat(alerta.getFillForegroundXSSFColor()).isNotNull();
            assertThat(alerta.getIndex()).isNotEqualTo(normal.getIndex());

            assertThat(columna(libro.getSheet("Por reponer"), 1)).contains("Lenteja 500 g").doesNotContain("Frijol 500 g");
        }
    }

    // ---------- SDD-23 ----------

    @Test
    @DisplayName("SDD-23: el comprobante de venta en PDF trae consecutivo, productos, IVA y la leyenda de no factura")
    void pdfVenta() throws Exception {
        Venta v = venta("V-000103", producto(1, "Gaseosa 400 ml", "3600", "19", 20, 5), 2);

        String texto = textoPdf(PdfDocumentos.comprobanteVenta(v));

        assertThat(texto).contains("V-000103", "Gaseosa 400 ml", "IVA", "Total", "no es factura electr");
    }

    @Test
    @DisplayName("SDD-23: el comprobante de un pedido web en PDF trae código, cliente y total estimado")
    void pdfPedido() throws Exception {
        PedidoCliente p = new PedidoCliente();
        p.setCodigo("PW-00031");
        p.setCliente(usuario("Mariana Quintero", Rol.CLIENTE));
        p.setFechaRecogida(LocalDate.now().plusDays(1));
        p.reemplazarLineas(List.of(new PedidoDetalle(producto(2, "Leche entera 1 L", "4200", "0", 30, 5), 3)));

        String texto = textoPdf(PdfDocumentos.comprobantePedido(p));

        assertThat(texto).contains("PW-00031", "Mariana Quintero", "Leche entera 1 L", "Total estimado", "no es factura electr");
    }

    // ---------- SDD-24 ----------

    @Test
    @DisplayName("SDD-24: el arqueo en PDF muestra esperado, contado, la nota y el espacio para firma")
    void pdfArqueo() throws Exception {
        TurnoCaja t = new TurnoCaja(CAJERO, new BigDecimal("100000"));
        ReflectionTestUtils.setField(t, "idTurno", 9L);
        Venta v = new Venta(t, CAJERO);
        v.setNumero("V-000104");
        v.agregarLinea(new VentaDetalle(producto(1, "Arroz blanco 500 g", "3200", "0", 40, 10), 3));
        v.pagar(new BigDecimal("10000"), null, null);
        t.cerrar(new BigDecimal("109600"), new BigDecimal("107600"), "Faltan $2.000 por un cambio mal dado");

        String texto = textoPdf(PdfDocumentos.arqueoTurno(t, List.of(v), List.of()));

        assertThat(texto).contains("Arqueo de caja", "Turno 9", "Sofía Ardila", "Faltan $2.000 por un cambio mal dado");
        assertThat(texto.toLowerCase()).contains("firma");
    }

    // ---------- SDD-25 ----------

    @Test
    @DisplayName("SDD-25: el informe ejecutivo en Word es editable y trae ventas por día, margen y más vendidos")
    void wordEjecutivo() throws Exception {
        byte[] docx = WordDocumentos.informeEjecutivo(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 18),
                new WordDocumentos.Indicadores(12, new BigDecimal("250000"), new BigDecimal("8000"), 60, 1),
                List.of(new VentaDia(LocalDate.of(2026, 11, 16), 5L, new BigDecimal("100000")),
                        new VentaDia(LocalDate.of(2026, 11, 17), 7L, new BigDecimal("150000"))),
                List.of(new ProductoVendido("Arroz blanco 500 g", 30L, new BigDecimal("96000"), new BigDecimal("67200"))));

        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docx))) {
            assertThat(doc.getTables()).hasSizeGreaterThanOrEqualTo(3); // indicadores, ventas por día y productos
        }
        assertThat(textoWord(docx)).contains("Informe ejecutivo de ventas", "Ventas por día", "Margen bruto estimado",
                "Arroz blanco 500 g", "Se anuló 1 venta");
    }

    // ---------- SDD-26 ----------

    @Test
    @DisplayName("SDD-26: el acta de conteo en Word trae sistema, contado, diferencias, fecha y responsable")
    void wordActaConteo() throws Exception {
        ConteoFisico c = new ConteoFisico(new Categoria("Granos"), usuario("Tomás Bermúdez", Rol.BODEGUERO), "Bodega organizada");
        c.setCodigo("CF-00002");
        c.agregar(new ConteoDetalle(producto(1, "Lenteja 500 g", "4500", "0", 12, 5), 12, 14));
        c.agregar(new ConteoDetalle(producto(2, "Frijol 500 g", "6200", "0", 20, 5), 20, 17));
        c.agregar(new ConteoDetalle(producto(3, "Garbanzo 500 g", "5100", "0", 8, 5), 8, 8));

        String texto = textoWord(WordDocumentos.actaConteo(c));

        assertThat(texto).contains("Acta de conteo físico CF-00002", "Tomás Bermúdez", "Granos",
                "2 tuvieron diferencias", "+2", "−3", "Sin diferencia", "Responsable del conteo");
    }

    // ---------- SDD-27 ----------

    @Test
    @DisplayName("SDD-27: la orden de compra en Word trae proveedor, productos, cantidades, costos y total")
    void wordOrdenCompra() throws Exception {
        Compra c = new Compra();
        c.setCodigo("OC-00004");
        c.setProveedor(new Proveedor("Surtidora Cerro Azul S.A.S.", "900123456-7", "6075551234"));
        c.setCreadoPor(usuario("Valeria Pinzón", Rol.COMPRAS));
        c.agregar(new CompraDetalle(producto(1, "Arroz blanco 500 g", "3200", "0", 4, 10), 48, new BigDecimal("2500")));
        c.agregar(new CompraDetalle(producto(2, "Aceite de girasol 1 L", "9800", "19", 2, 6), 12, new BigDecimal("7000")));

        String texto = textoWord(WordDocumentos.ordenCompra(c));

        assertThat(texto).contains("Orden de compra OC-00004", "Surtidora Cerro Azul S.A.S.", "NIT 900123456-7",
                "Arroz blanco 500 g", "48", "Aceite de girasol 1 L", "Total de la orden", "204.000", "Valeria Pinzón");
    }

    // ---------- descarga ----------

    @Test
    @DisplayName("SDD-21 a 27: la descarga sale como adjunto con su tipo MIME y nombre de archivo")
    void cabecerasDeDescarga() {
        ResponseEntity<byte[]> r = descarga(new byte[]{1, 2}, "Orden_OC-00004.docx", Documentos.DOCX);

        assertThat(r.getHeaders().getContentType()).isEqualTo(Documentos.DOCX);
        assertThat(r.getHeaders().getContentDisposition().isAttachment()).isTrue();
        assertThat(r.getHeaders().getContentDisposition().getFilename()).isEqualTo("Orden_OC-00004.docx");
    }

    private static ResponseEntity<byte[]> descarga(byte[] b, String nombre, org.springframework.http.MediaType tipo) {
        return Documentos.descarga(b, nombre, tipo);
    }

    /** Valor numérico de la columna B en la fila cuya etiqueta (columna A) coincide. */
    private static double valorDe(Sheet hoja, String etiqueta) {
        for (Row r : hoja) {
            if (r.getCell(0) != null && r.getCell(0).toString().equals(etiqueta)) {
                return r.getCell(1).getNumericCellValue();
            }
        }
        throw new AssertionError("No está la fila " + etiqueta);
    }
}

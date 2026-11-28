package co.edu.uts.timonweb.exportacion;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Utilidades comunes de exportación: formatos de Colombia y la respuesta de descarga.
 * Las descargas son respuestas binarias de un endpoint MVC (ResponseEntity&lt;byte[]&gt;), no REST.
 */
public final class Documentos {

    public static final String NEGOCIO = "Minimercado El Ancla";
    public static final String SISTEMA = "TimónWeb";
    public static final String DIRECCION = "Cra. 12 # 34-56";
    public static final String NO_ES_FACTURA = "Este documento es un comprobante interno y no es factura electrónica.";

    public static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    public static final MediaType DOCX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private static final Locale CO = Locale.forLanguageTag("es-CO");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", CO);
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", CO);
    private static final DateTimeFormatter FECHA_CORTA = DateTimeFormatter.ofPattern("dd/MM/yyyy", CO);

    private Documentos() {
    }

    public static String pesos(BigDecimal valor) {
        if (valor == null) return "$0";
        DecimalFormatSymbols s = new DecimalFormatSymbols(CO);
        s.setGroupingSeparator('.');
        String n = new DecimalFormat("#,##0", s).format(valor.abs().setScale(0, RoundingMode.HALF_UP));
        return (valor.signum() < 0 ? "−$" : "$") + n;
    }

    public static String fecha(LocalDate f) { return f == null ? "" : FECHA.format(f); }
    public static String fecha(LocalDateTime f) { return f == null ? "" : FECHA.format(f); }
    public static String fechaHora(LocalDateTime f) { return f == null ? "" : FECHA_HORA.format(f); }
    public static String fechaCorta(LocalDate f) { return f == null ? "" : FECHA_CORTA.format(f); }

    /** Respuesta de descarga con el nombre de archivo indicado. */
    public static ResponseEntity<byte[]> descarga(byte[] contenido, String archivo, MediaType tipo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archivo, StandardCharsets.UTF_8).build().toString())
                .contentType(tipo)
                .contentLength(contenido.length)
                .body(contenido);
    }
}

package co.edu.uts.timonweb.model;

/** Tipos de movimiento del kardex. Cada uno indica si suma o resta existencias. */
public enum TipoMovimiento {
    ENTRADA_RECEPCION("Entrada por recepción"),
    SALIDA_VENTA("Salida por venta"),
    ENTRADA_DEVOLUCION("Entrada por devolución"),
    AJUSTE_ENTRADA("Ajuste: entrada"),
    AJUSTE_SALIDA("Ajuste: salida"),
    REVERSION_VENTA("Reversión por anulación de venta"),
    CONTEO_ENTRADA("Conteo físico: sobrante"),
    CONTEO_SALIDA("Conteo físico: faltante");

    private final String etiqueta;

    TipoMovimiento(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}

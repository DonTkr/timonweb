package co.edu.uts.timonweb.model;

/** Medios de pago aceptados en la caja. Solo el efectivo puede dar cambio. */
public enum MedioPago {
    EFECTIVO("Efectivo"),
    TARJETA("Tarjeta"),
    TRANSFERENCIA("Transferencia");

    private final String etiqueta;

    MedioPago(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}

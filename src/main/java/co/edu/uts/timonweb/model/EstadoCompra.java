package co.edu.uts.timonweb.model;

/** Estados de una orden de compra a proveedor. */
public enum EstadoCompra {
    CONFIRMADA("Por recibir"),
    PARCIAL("Recibida en parte"),
    RECIBIDA("Recibida");

    private final String etiqueta;

    EstadoCompra(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}

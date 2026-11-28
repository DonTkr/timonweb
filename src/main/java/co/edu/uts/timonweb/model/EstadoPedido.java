package co.edu.uts.timonweb.model;

/** Estados de un pedido web para recoger en tienda. */
public enum EstadoPedido {
    PENDIENTE("Pendiente"),
    ENTREGADO("Entregado"),
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoPedido(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}

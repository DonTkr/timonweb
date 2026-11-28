package co.edu.uts.timonweb.model;

/** Motivos permitidos para un ajuste manual de inventario. */
public enum MotivoAjuste {
    DANO("Producto dañado"),
    VENCIMIENTO("Producto vencido"),
    CONTEO("Diferencia en conteo físico"),
    OTRO("Otro motivo");

    private final String etiqueta;

    MotivoAjuste(String etiqueta) { this.etiqueta = etiqueta; }

    public String getEtiqueta() { return etiqueta; }
}

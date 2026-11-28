package co.edu.uts.timonweb.repository;

import java.math.BigDecimal;

/** Producto con unidades netas vendidas, ingresos y costo (para ranking y margen). */
public record ProductoVendido(String nombre, Long unidades, BigDecimal ingresos, BigDecimal costo) {

    public BigDecimal getMargen() {
        return (ingresos == null ? BigDecimal.ZERO : ingresos).subtract(costo == null ? BigDecimal.ZERO : costo);
    }
}

package co.edu.uts.timonweb.repository;

import java.math.BigDecimal;

/** Resultado de una consulta agregada: cuántas ventas y por cuánto. */
public record ResumenVentas(Long cantidad, BigDecimal total) {

    public BigDecimal getTotal() { return total == null ? BigDecimal.ZERO : total; }
    public long getCantidad() { return cantidad == null ? 0 : cantidad; }
}

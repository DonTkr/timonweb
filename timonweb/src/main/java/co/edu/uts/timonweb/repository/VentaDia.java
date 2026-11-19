package co.edu.uts.timonweb.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Ventas agrupadas por día. */
public record VentaDia(LocalDate dia, Long cantidad, BigDecimal total) {
}

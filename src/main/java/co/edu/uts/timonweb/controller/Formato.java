package co.edu.uts.timonweb.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

/** Formato de pesos colombianos para los mensajes: 10000 → "10.000". */
final class Formato {

    private Formato() {
    }

    static String pesos(BigDecimal valor) {
        DecimalFormatSymbols s = new DecimalFormatSymbols();
        s.setGroupingSeparator('.');
        return new DecimalFormat("#,##0", s).format(valor.setScale(0, RoundingMode.HALF_UP));
    }
}

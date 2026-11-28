package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.model.Usuario;
import co.edu.uts.timonweb.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

/** Utilidades compartidas por los listados de los CRUD. */
final class Filtros {

    private Filtros() {
    }

    /** Filtro de estado de los listados: "activos" (por defecto), "inactivos" o "todos". */
    static Boolean estado(String estado) {
        if ("todos".equals(estado)) return null;
        if ("inactivos".equals(estado)) return false;
        return true;
    }

    /** Normaliza el texto de búsqueda para comparar sin mayúsculas. */
    static String texto(String q) {
        return q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
    }

    static ResponseStatusException noEncontrado(String que) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, que + " no existe");
    }

    /** Usuario de la sesión actual, cargado desde la base. */
    static Usuario usuarioActual(UsuarioRepository usuarios, Authentication auth) {
        return usuarios.findByCorreoIgnoreCase(auth.getName())
                .orElseThrow(() -> new IllegalStateException("La sesión no corresponde a ningún usuario"));
    }

    static boolean tieneRol(Authentication auth, String rol) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + rol));
    }

    /** Límite de cualquier cantidad que llegue de un formulario: evita desbordes al sumar enteros. */
    static final int CANTIDAD_MAXIMA = 1_000_000;

    /**
     * Número entero de un campo de formulario. Vacío cuenta como 0; un valor inválido, negativo
     * o mayor que CANTIDAD_MAXIMA devuelve -1 para que el controlador lo rechace.
     */
    static int entero(String valor) {
        try {
            if (valor == null || valor.isBlank()) return 0;
            int n = Integer.parseInt(valor.trim());
            return n < 0 || n > CANTIDAD_MAXIMA ? -1 : n;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Monto en pesos de un campo numérico (el navegador lo envía como "10000" o "10000.5"). Vacío cuenta como 0. */
    static java.math.BigDecimal pesos(String valor) {
        if (valor == null || valor.isBlank()) return java.math.BigDecimal.ZERO;
        try {
            return new java.math.BigDecimal(valor.trim());
        } catch (NumberFormatException e) {
            return java.math.BigDecimal.valueOf(-1);
        }
    }
}

package co.edu.uts.timonweb.controller;

import org.springframework.http.HttpStatus;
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
}

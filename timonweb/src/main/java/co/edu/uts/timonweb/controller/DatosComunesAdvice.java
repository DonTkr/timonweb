package co.edu.uts.timonweb.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.HandlerMapping;

/** Datos que necesitan todas las vistas, por ejemplo para marcar la opción activa del menú. */
@ControllerAdvice
public class DatosComunesAdvice {

    /** Ruta pedida (p. ej. "/caja/ventas"). Spring MVC la guarda al elegir el controlador. */
    @ModelAttribute("rutaActual")
    public String rutaActual(WebRequest peticion) {
        Object ruta = peticion.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE,
                RequestAttributes.SCOPE_REQUEST);
        return ruta == null ? "" : ruta.toString();
    }
}

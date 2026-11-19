package co.edu.uts.timonweb.model;

/**
 * Una regla del negocio impide la operación (stock insuficiente, pago incompleto, etc.).
 * Se lanza dentro de una transacción para deshacerla; el controlador muestra el mensaje.
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}

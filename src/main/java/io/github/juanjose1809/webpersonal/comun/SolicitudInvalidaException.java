package io.github.juanjose1809.webpersonal.comun;

/** El dato que envió el usuario no cumple una regla. Se responde 400. */
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}

package io.github.juanjose1809.webpersonal.comun;

/** No existe o es de otra cuenta: hacia afuera es lo mismo. Se responde 404. */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}

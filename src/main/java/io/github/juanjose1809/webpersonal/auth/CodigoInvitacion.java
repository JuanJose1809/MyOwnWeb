package io.github.juanjose1809.webpersonal.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Regla 4 de docs/specs/login.md: en internet solo crea cuenta quien tenga el
 * código de invitación. Si allí falta configurarlo, nadie puede registrarse:
 * un olvido no debe dejar el registro abierto.
 */
@Component
public class CodigoInvitacion {

    private final String codigo;
    private final boolean obligatorio;

    public CodigoInvitacion(@Value("${registro.codigo}") String codigo,
                            @Value("${registro.codigo-obligatorio}") boolean obligatorio) {
        this.codigo = codigo.strip();
        this.obligatorio = obligatorio;
    }

    void comprobar(String recibido) {
        if (codigo.isEmpty() && !obligatorio) {
            return;
        }
        if (codigo.isEmpty() || recibido == null || !iguales(recibido.strip())) {
            throw new CodigoInvitacionInvalidoException("El código de invitación no es válido.");
        }
    }

    /** Tarda lo mismo acierte o no, para no dar pistas de cuánto coincide. */
    private boolean iguales(String recibido) {
        return MessageDigest.isEqual(codigo.getBytes(StandardCharsets.UTF_8),
                recibido.getBytes(StandardCharsets.UTF_8));
    }
}

package io.github.juanjose1809.webpersonal.comun;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Revisiones que comparten pendientes, hábitos y finanzas antes de guardar. */
public final class Validar {

    public static final int LARGO_TEXTO = 500;

    /** Lo que cabe en una columna numeric(14, 2). */
    private static final BigDecimal DINERO_MAXIMO = new BigDecimal("999999999999.99");

    private Validar() {
    }

    /** Devuelve el texto sin espacios alrededor. campo va en el mensaje, por ejemplo "El nombre". */
    public static String texto(String valor, String campo) {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty()) {
            throw new SolicitudInvalidaException(campo + " no puede quedar en blanco.");
        }
        if (limpio.length() > LARGO_TEXTO) {
            throw new SolicitudInvalidaException(campo + " no puede pasar de " + LARGO_TEXTO + " caracteres.");
        }
        return limpio;
    }

    /** Devuelve el valor con dos decimales. */
    public static BigDecimal dinero(BigDecimal valor, String campo) {
        if (valor == null) {
            throw new SolicitudInvalidaException(campo + " no puede quedar en blanco.");
        }
        if (valor.abs().compareTo(DINERO_MAXIMO) > 0) {
            throw new SolicitudInvalidaException(campo + " es demasiado grande.");
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}

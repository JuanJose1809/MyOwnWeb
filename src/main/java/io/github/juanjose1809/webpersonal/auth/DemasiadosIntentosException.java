package io.github.juanjose1809.webpersonal.auth;

import java.time.Duration;

public class DemasiadosIntentosException extends RuntimeException {

    private final Duration espera;

    public DemasiadosIntentosException(Duration espera) {
        super("Demasiados intentos. Espera " + enMinutos(espera) + " e intenta de nuevo.");
        this.espera = espera;
    }

    public Duration getEspera() {
        return espera;
    }

    private static String enMinutos(Duration espera) {
        long minutos = Math.max(1, espera.plusSeconds(59).toMinutes());
        return minutos == 1 ? "1 minuto" : minutos + " minutos";
    }
}

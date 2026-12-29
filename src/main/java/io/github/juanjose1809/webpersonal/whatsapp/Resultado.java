package io.github.juanjose1809.webpersonal.whatsapp;

/**
 * Qué pasó con una respuesta: un aviso (puede ser null), a dónde sigue la
 * conversación y, si se guardó algo, lo necesario para deshacerlo.
 */
record Resultado(String aviso, Estado siguiente, String deshacer) {

    static Resultado seguir(Estado siguiente) {
        return new Resultado(null, siguiente, null);
    }

    static Resultado avisar(String aviso, Estado siguiente) {
        return new Resultado(aviso, siguiente, null);
    }
}

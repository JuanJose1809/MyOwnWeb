package io.github.juanjose1809.webpersonal.bot;

/** Por dónde se habla con el bot. La conversación es la misma en los dos. */
enum Canal {
    WHATSAPP("WhatsApp"),
    TELEGRAM("Telegram");

    final String nombre;

    Canal(String nombre) {
        this.nombre = nombre;
    }
}

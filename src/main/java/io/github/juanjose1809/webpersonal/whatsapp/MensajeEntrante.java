package io.github.juanjose1809.webpersonal.whatsapp;

import java.time.Instant;

/**
 * telefono puede ser null: Meta no lo envía si la persona usa nombre de usuario.
 * texto es null cuando llega un audio, una foto u otra cosa.
 */
record MensajeEntrante(String id, String whatsappId, String telefono, String texto, Instant enviadoEn) {
}

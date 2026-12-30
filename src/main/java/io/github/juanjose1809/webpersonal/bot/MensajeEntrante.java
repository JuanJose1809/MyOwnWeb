package io.github.juanjose1809.webpersonal.bot;

import java.time.Instant;

/**
 * personaId identifica a quien escribe dentro de su canal. telefono solo existe
 * en WhatsApp, y puede ser null: Meta no lo envía si la persona usa nombre de
 * usuario. texto es null cuando llega un audio, una foto u otra cosa.
 */
record MensajeEntrante(Canal canal, String id, String personaId, String telefono, String texto, Instant enviadoEn) {
}

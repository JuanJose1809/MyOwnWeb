package io.github.juanjose1809.webpersonal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.function.Consumer;

/** Lo que pasa con un mensaje ya comprobado, venga de WhatsApp o de Telegram. */
@Component
class AtencionBot {

    private static final Logger registro = LoggerFactory.getLogger(AtencionBot.class);

    private final BotService bot;

    AtencionBot(BotService bot) {
        this.bot = bot;
    }

    void atender(MensajeEntrante mensaje, Consumer<String> responder) {
        Optional<String> respuesta;
        try {
            respuesta = bot.atender(mensaje);
        } catch (RuntimeException ex) {
            // Solo el tipo de error: su mensaje podría traer lo que escribió la persona.
            registro.error("Falló un mensaje del bot: {}", ex.getClass().getName());
            // Si la base no responde, esto también falla: el canal recibe un 500 y reintenta después.
            respuesta = bot.descartar(mensaje)
                    ? Optional.of("No pude guardarlo. Intenta de nuevo.") : Optional.empty();
        }
        respuesta.ifPresent(responder);
    }
}

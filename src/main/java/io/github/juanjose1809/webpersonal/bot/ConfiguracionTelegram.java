package io.github.juanjose1809.webpersonal.bot;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Solo hace falta el token de BotFather. Sin él, el bot de Telegram queda apagado y la web sigue igual. */
@Component
class ConfiguracionTelegram {

    static final String RUTA_WEBHOOK = "/api/telegram/webhook";

    final String token;
    final String urlPublica;
    final String apiUrl;

    ConfiguracionTelegram(@Value("${telegram.token}") String token,
                          @Value("${telegram.url-publica}") String urlPublica,
                          @Value("${telegram.api-url}") String apiUrl) {
        this.token = token.strip();
        this.urlPublica = urlPublica.strip();
        this.apiUrl = apiUrl.strip();
    }

    boolean activo() {
        return !token.isEmpty();
    }

    /**
     * Lo que Telegram repite en cada aviso para probar que es él. Sale del token,
     * que solo conocen Telegram y este servidor, para no pedir otra clave.
     */
    String secretoWebhook() {
        return FirmaWhatsapp.firmar("webhook".getBytes(StandardCharsets.UTF_8), token).replace("sha256=", "");
    }

    /** La parte del token anterior a ":" es el número público del bot. */
    String botId() {
        return token.split(":", 2)[0];
    }
}

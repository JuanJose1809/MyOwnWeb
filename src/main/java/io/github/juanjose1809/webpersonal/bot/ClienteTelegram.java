package io.github.juanjose1809.webpersonal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Llama a la API de Telegram. El token va en la dirección, así que ni la
 * dirección ni el mensaje de un error se escriben nunca en el registro.
 */
@Component
class ClienteTelegram {

    private static final Logger registro = LoggerFactory.getLogger(ClienteTelegram.class);
    private static final Duration ESPERA = Duration.ofSeconds(8);
    private static final int LARGO_MAXIMO = 4096;

    /** codigo es 200 si salió bien, el error de Telegram, o 0 si no hubo respuesta. */
    record Respuesta(int codigo, JsonNode resultado) {

        boolean bien() {
            return codigo == 200;
        }

        /** Telegram no reconoce el token: repetir no sirve. */
        boolean tokenInvalido() {
            return codigo == 401 || codigo == 404;
        }
    }

    private final ConfiguracionTelegram configuracion;
    private final ObjectMapper json;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(ESPERA).build();

    ClienteTelegram(ConfiguracionTelegram configuracion, ObjectMapper json) {
        this.configuracion = configuracion;
        this.json = json;
    }

    void responder(String chatId, String texto) {
        Respuesta respuesta = llamar("sendMessage", Map.of("chat_id", Long.parseLong(chatId),
                "text", texto.substring(0, Math.min(texto.length(), LARGO_MAXIMO))));
        if (respuesta.bien()) {
            registro.info("Telegram recibió la respuesta del bot");
        }
    }

    Respuesta datosDelBot() {
        return llamar("getMe", Map.of());
    }

    Respuesta registrarWebhook() {
        return llamar("setWebhook", Map.of(
                "url", configuracion.urlPublica + ConfiguracionTelegram.RUTA_WEBHOOK,
                "secret_token", configuracion.secretoWebhook(),
                "allowed_updates", List.of("message"),
                "max_connections", 5));
    }

    private Respuesta llamar(String metodo, Map<String, Object> cuerpo) {
        int codigo = 0;
        try {
            HttpRequest peticion = HttpRequest.newBuilder(
                            URI.create(configuracion.apiUrl + "/bot" + configuracion.token + "/" + metodo))
                    .timeout(ESPERA)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)))
                    .build();
            HttpResponse<String> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString());
            codigo = respuesta.statusCode();
            if (codigo == 200) {
                return new Respuesta(codigo, json.readTree(respuesta.body()).path("result"));
            }
            registro.warn("Telegram rechazó {}: error {}", metodo, codigo);
        } catch (IllegalArgumentException ex) {
            codigo = 401;
            registro.warn("No se pudo llamar a Telegram: TELEGRAM_TOKEN tiene caracteres no válidos");
        } catch (IOException | JacksonException ex) {
            codigo = 0;
            registro.warn("No se pudo completar {} en Telegram: {}", metodo, ex.getClass().getSimpleName());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return new Respuesta(codigo, json.nullNode());
    }
}

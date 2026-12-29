package io.github.juanjose1809.webpersonal.whatsapp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Envía la respuesta por la API de Meta. Si falla solo queda en el registro del
 * servidor, sin el número ni el texto: lo que se guardó ya está guardado.
 */
@Component
class EnviadorWhatsapp {

    private static final Logger registro = LoggerFactory.getLogger(EnviadorWhatsapp.class);
    private static final Duration ESPERA = Duration.ofSeconds(8);
    private static final int LARGO_MAXIMO = 4096;

    private final ConfiguracionWhatsapp configuracion;
    private final ObjectMapper json;
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(ESPERA).build();

    EnviadorWhatsapp(ConfiguracionWhatsapp configuracion, ObjectMapper json) {
        this.configuracion = configuracion;
        this.json = json;
    }

    void responder(MensajeEntrante mensaje, String texto) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("messaging_product", "whatsapp");
        cuerpo.put("recipient_type", "individual");
        // Con teléfono se usa "to"; si Meta no lo envió, su identificador va en "recipient".
        if (mensaje.telefono() != null) {
            cuerpo.put("to", mensaje.telefono());
        } else {
            cuerpo.put("recipient", mensaje.whatsappId());
        }
        cuerpo.put("type", "text");
        cuerpo.put("text", Map.of("body", texto.substring(0, Math.min(texto.length(), LARGO_MAXIMO))));

        HttpRequest peticion = HttpRequest.newBuilder(
                        URI.create(configuracion.apiUrl + "/" + configuracion.phoneNumberId + "/messages"))
                .timeout(ESPERA)
                .header("Authorization", "Bearer " + configuracion.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)))
                .build();
        try {
            HttpResponse<Void> respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.discarding());
            if (respuesta.statusCode() != 200) {
                registro.warn("Meta rechazó la respuesta del bot con el código {}", respuesta.statusCode());
            }
        } catch (IOException ex) {
            registro.warn("No se pudo enviar la respuesta del bot: {}", ex.getClass().getSimpleName());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}

package io.github.juanjose1809.webpersonal.bot;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * Aquí llegan los mensajes desde Telegram. Es pública y no usa el token CSRF: lo
 * que prueba el origen es el secreto, que se revisa antes de leer el contenido.
 */
@RestController
class WebhookTelegram {

    private static final Logger registro = LoggerFactory.getLogger(WebhookTelegram.class);
    private static final int TAMANO_MAXIMO = 1024 * 1024;

    private final ConfiguracionTelegram configuracion;
    private final AtencionBot atencion;
    private final ClienteTelegram cliente;
    private final ObjectMapper json;

    WebhookTelegram(ConfiguracionTelegram configuracion, AtencionBot atencion, ClienteTelegram cliente,
                    ObjectMapper json) {
        this.configuracion = configuracion;
        this.atencion = atencion;
        this.cliente = cliente;
        this.json = json;
    }

    @PostMapping(ConfiguracionTelegram.RUTA_WEBHOOK)
    ResponseEntity<Void> recibir(HttpServletRequest peticion,
                                 @RequestHeader(name = "X-Telegram-Bot-Api-Secret-Token", required = false) String secreto)
            throws IOException {
        if (!configuracion.activo()) {
            return ResponseEntity.notFound().build();
        }
        if (secreto == null || !FirmaWhatsapp.iguales(configuracion.secretoWebhook(), secreto)) {
            registro.warn("Aviso rechazado: no trae el secreto de Telegram");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        byte[] cuerpo = peticion.getInputStream().readNBytes(TAMANO_MAXIMO + 1);
        if (cuerpo.length > TAMANO_MAXIMO) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }
        try {
            leer(json.readTree(cuerpo)).ifPresent(mensaje ->
                    atencion.atender(mensaje, texto -> cliente.responder(mensaje.personaId(), texto)));
        } catch (JacksonException ex) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok().build();
    }

    /** Solo chats privados: en un grupo, los demás verían los datos de quien pregunta. */
    private Optional<MensajeEntrante> leer(JsonNode aviso) {
        JsonNode mensaje = aviso.path("message");
        JsonNode chat = mensaje.path("chat");
        if (!aviso.path("update_id").isIntegralNumber() || !chat.path("id").isIntegralNumber()
                || !"private".equals(chat.path("type").stringValue(""))) {
            registro.info("Aviso de Telegram ignorado: no es un mensaje de un chat privado");
            return Optional.empty();
        }
        registro.info("Mensaje de Telegram aceptado");
        JsonNode texto = mensaje.path("text");
        return Optional.of(new MensajeEntrante(Canal.TELEGRAM,
                "telegram:" + configuracion.botId() + ":" + aviso.path("update_id").longValue(),
                String.valueOf(chat.path("id").longValue()), null,
                texto.isString() ? orden(texto.stringValue()) : null, fecha(mensaje.path("date"))));
    }

    /**
     * El enlace de la web abre el bot con "/start CÓDIGO", y el botón Iniciar
     * envía "/start". Los demás comandos (/menu, /deshacer) valen sin la barra.
     */
    private static String orden(String texto) {
        String limpio = texto.strip();
        if (limpio.equals("/start")) {
            return "menú";
        }
        if (limpio.startsWith("/start ")) {
            return "conectar " + limpio.substring("/start ".length()).strip();
        }
        return limpio.matches("/[a-zA-Z]+") ? limpio.substring(1) : texto;
    }

    /** Cuándo se escribió, para que un mensaje que llega tarde quede en su día. */
    private static Instant fecha(JsonNode segundos) {
        Instant ahora = Instant.now();
        if (!segundos.isIntegralNumber()) {
            return ahora;
        }
        Instant enviado = Instant.ofEpochSecond(segundos.longValue());
        return enviado.isAfter(ahora) ? ahora : enviado;
    }
}

package io.github.juanjose1809.webpersonal.whatsapp;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Aquí llegan los mensajes desde Meta. Es pública y no usa el token CSRF: lo que
 * prueba el origen es la firma, que se revisa antes de leer el contenido.
 */
@RestController
@RequestMapping("/api/whatsapp/webhook")
class WebhookController {

    private static final Logger registro = LoggerFactory.getLogger(WebhookController.class);
    private static final int TAMANO_MAXIMO = 3 * 1024 * 1024;

    private final ConfiguracionWhatsapp configuracion;
    private final BotService bot;
    private final EnviadorWhatsapp enviador;
    private final ObjectMapper json;

    WebhookController(ConfiguracionWhatsapp configuracion, BotService bot, EnviadorWhatsapp enviador,
                      ObjectMapper json) {
        this.configuracion = configuracion;
        this.bot = bot;
        this.enviador = enviador;
        this.json = json;
    }

    /** Meta la llama una vez, al configurar la dirección, para comprobar que es nuestra. */
    @GetMapping(produces = "text/plain")
    ResponseEntity<String> verificar(@RequestParam("hub.mode") String modo,
                                     @RequestParam("hub.verify_token") String token,
                                     @RequestParam("hub.challenge") String reto) {
        if (!configuracion.activo()) {
            return ResponseEntity.notFound().build();
        }
        if (!modo.equals("subscribe") || !FirmaWhatsapp.iguales(configuracion.verifyToken, token)) {
            registro.warn("Verificación rechazada: el texto de Meta no coincide con WHATSAPP_VERIFY_TOKEN");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        registro.info("Verificación de la dirección aceptada");
        return ResponseEntity.ok(reto);
    }

    @PostMapping
    ResponseEntity<Void> recibir(HttpServletRequest peticion,
                                 @RequestHeader(name = "X-Hub-Signature-256", required = false) String firma)
            throws IOException {
        if (!configuracion.activo()) {
            return ResponseEntity.notFound().build();
        }
        byte[] cuerpo = peticion.getInputStream().readNBytes(TAMANO_MAXIMO + 1);
        if (cuerpo.length > TAMANO_MAXIMO) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).build();
        }
        if (!FirmaWhatsapp.esValida(cuerpo, firma, configuracion.appSecret)) {
            registro.warn("Aviso rechazado: {}", firma == null
                    ? "llegó sin firma, así que no es de Meta" : "la firma no coincide, revisa WHATSAPP_APP_SECRET");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        try {
            leer(json.readTree(cuerpo)).forEach(this::atender);
        } catch (JacksonException ex) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok().build();
    }

    private void atender(MensajeEntrante mensaje) {
        Optional<String> respuesta;
        try {
            respuesta = bot.atender(mensaje);
        } catch (RuntimeException ex) {
            // Solo el tipo de error: su mensaje podría traer lo que escribió la persona.
            registro.error("Falló un mensaje del bot: {}", ex.getClass().getName());
            // Si la base no responde, esto también falla, Meta recibe un 500 y reintenta después.
            respuesta = bot.descartar(mensaje)
                    ? Optional.of("No pude guardarlo. Intenta de nuevo.") : Optional.empty();
        }
        respuesta.ifPresent(texto -> enviador.responder(mensaje, texto));
    }

    /** Meta también avisa por aquí de entregas y lecturas; de eso solo se registran los fallos. */
    private List<MensajeEntrante> leer(JsonNode aviso) {
        List<MensajeEntrante> mensajes = new ArrayList<>();
        for (JsonNode entrada : aviso.path("entry")) {
            for (JsonNode cambio : entrada.path("changes")) {
                JsonNode valor = cambio.path("value");
                if (!configuracion.phoneNumberId.equals(texto(valor.path("metadata").path("phone_number_id")))) {
                    registro.warn("Aviso ignorado: es de otro número, revisa WHATSAPP_PHONE_NUMBER_ID");
                    continue;
                }
                registrarFallosDeEntrega(valor.path("statuses"));
                for (JsonNode mensaje : valor.path("messages")) {
                    leerMensaje(mensaje).ifPresent(mensajes::add);
                }
            }
        }
        registro.info("Aviso de Meta aceptado, con {} mensajes por atender", mensajes.size());
        return mensajes;
    }

    /** Meta puede aceptar una respuesta y avisar después que no la entregó. Solo se registra el número del error. */
    private static void registrarFallosDeEntrega(JsonNode estados) {
        for (JsonNode estado : estados) {
            if ("failed".equals(texto(estado.path("status")))) {
                JsonNode codigo = estado.path("errors").path(0).path("code");
                registro.warn("Meta no entregó una respuesta del bot: error {}",
                        codigo.isInt() ? codigo.toString() : "desconocido");
            }
        }
    }

    private static Optional<MensajeEntrante> leerMensaje(JsonNode mensaje) {
        String tipo = texto(mensaje.path("type"));
        String id = texto(mensaje.path("id"));
        String telefono = texto(mensaje.path("from"));
        String identificador = texto(mensaje.path("from_user_id"));
        String whatsappId = identificador != null ? identificador : telefono;
        // Las reacciones y los avisos del sistema no son algo que la persona espere que se conteste.
        if (id == null || whatsappId == null || "reaction".equals(tipo) || "system".equals(tipo)) {
            return Optional.empty();
        }
        return Optional.of(new MensajeEntrante(id, whatsappId, telefono,
                "text".equals(tipo) ? texto(mensaje.path("text").path("body")) : null,
                fecha(texto(mensaje.path("timestamp")))));
    }

    /** Cuándo se escribió, para que un mensaje que llega tarde quede en su día. */
    private static Instant fecha(String segundos) {
        Instant ahora = Instant.now();
        if (segundos == null || !segundos.matches("[0-9]{1,11}")) {
            return ahora;
        }
        Instant enviado = Instant.ofEpochSecond(Long.parseLong(segundos));
        return enviado.isAfter(ahora) ? ahora : enviado;
    }

    private static String texto(JsonNode nodo) {
        return nodo.isString() ? nodo.stringValue() : null;
    }
}

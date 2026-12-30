package io.github.juanjose1809.webpersonal.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Al abrir la web le dice a Telegram a qué dirección enviar los mensajes, para
 * que JuanJo no tenga que hacerlo a mano. Repetirlo en cada arranque no cambia nada.
 */
@Component
class InicioTelegram {

    private static final Logger registro = LoggerFactory.getLogger(InicioTelegram.class);
    private static final List<Duration> PAUSAS =
            List.of(Duration.ofSeconds(2), Duration.ofSeconds(15), Duration.ofMinutes(1), Duration.ofMinutes(5));

    private final ConfiguracionTelegram configuracion;
    private final ClienteTelegram cliente;

    /** El nombre de usuario del bot, o null mientras no esté listo. */
    private volatile String nombreBot;
    private volatile String aviso = "El bot se está conectando con Telegram. Recarga la página en un minuto.";

    InicioTelegram(ConfiguracionTelegram configuracion, ClienteTelegram cliente) {
        this.configuracion = configuracion;
        this.cliente = cliente;
    }

    String nombreBot() {
        return nombreBot;
    }

    /** Lo que la página muestra si el bot no está listo, o null si lo está. */
    String aviso() {
        if (!configuracion.activo()) {
            return "El bot todavía no está activado.";
        }
        return nombreBot == null ? aviso : null;
    }

    /** En otro hilo: la web no espera a Telegram para abrir. */
    @EventListener(ApplicationReadyEvent.class)
    void alAbrir() {
        if (configuracion.activo()) {
            Thread.startVirtualThread(() -> conectar(PAUSAS));
        }
    }

    void conectar(List<Duration> pausas) {
        if (configuracion.urlPublica.isEmpty()) {
            aviso = "El bot de Telegram solo funciona en la web publicada.";
            registro.warn("Bot de Telegram sin conectar: falta la dirección pública de la web");
            return;
        }
        for (int intento = 0; ; intento++) {
            ClienteTelegram.Respuesta bot = cliente.datosDelBot();
            ClienteTelegram.Respuesta webhook = bot.bien() ? cliente.registrarWebhook() : bot;
            if (webhook.bien()) {
                nombreBot = bot.resultado().path("username").stringValue("");
                registro.info("Bot de Telegram listo");
                return;
            }
            if (webhook.tokenInvalido()) {
                aviso = "Telegram no reconoce el token. Revisa TELEGRAM_TOKEN en Render.";
                return;
            }
            if (intento == pausas.size()) {
                aviso = "El bot no pudo conectarse con Telegram. Vuelve a desplegar la web en Render.";
                return;
            }
            try {
                Thread.sleep(pausas.get(intento));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}

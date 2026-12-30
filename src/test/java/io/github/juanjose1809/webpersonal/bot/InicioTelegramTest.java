package io.github.juanjose1809.webpersonal.bot;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Las llamadas reales, contra un servidor local que hace de Telegram. */
@ExtendWith(OutputCaptureExtension.class)
class InicioTelegramTest {

    private static final String TOKEN = "77:clave-inventada";

    private final ObjectMapper json = new ObjectMapper();
    private final List<String> rutas = new ArrayList<>();
    private HttpServer telegram;
    private int fallosAntes;
    private int codigoDeFallo = 500;
    private JsonNode recibido;

    @BeforeEach
    void levantar() throws Exception {
        telegram = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        telegram.createContext("/", intercambio -> {
            rutas.add(intercambio.getRequestURI().getPath());
            recibido = json.readTree(intercambio.getRequestBody().readAllBytes());
            boolean falla = fallosAntes-- > 0;
            byte[] respuesta = (falla ? "{\"ok\":false,\"description\":\"dato-privado\"}"
                    : "{\"ok\":true,\"result\":{\"username\":\"PruebaBot\"}}").getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(falla ? codigoDeFallo : 200, respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        telegram.start();
    }

    @AfterEach
    void apagar() {
        telegram.stop(0);
    }

    @Test
    void alAbrirRegistraLaDireccionYElSecreto() {
        InicioTelegram inicio = inicio(TOKEN, "https://web.example");
        inicio.conectar(List.of());

        assertThat(rutas).containsExactly("/bot" + TOKEN + "/getMe", "/bot" + TOKEN + "/setWebhook");
        assertThat(recibido.path("url").stringValue()).isEqualTo("https://web.example/api/telegram/webhook");
        assertThat(recibido.path("secret_token").stringValue()).matches("[0-9a-f]{64}");
        assertThat(inicio.nombreBot()).isEqualTo("PruebaBot");
        assertThat(inicio.aviso()).isNull();
    }

    @Test
    void siTelegramFallaUnaVezLoIntentaDeNuevo() {
        fallosAntes = 1;
        InicioTelegram inicio = inicio(TOKEN, "https://web.example");
        inicio.conectar(List.of(Duration.ofMillis(1)));
        assertThat(inicio.aviso()).isNull();
    }

    @Test
    void conUnTokenEquivocadoLaPaginaLoDiceYNoInsiste(CapturedOutput registro) {
        fallosAntes = 9;
        codigoDeFallo = 401;
        InicioTelegram inicio = inicio(TOKEN, "https://web.example");
        inicio.conectar(List.of(Duration.ofMillis(1)));

        assertThat(rutas).hasSize(1);
        assertThat(inicio.aviso()).contains("TELEGRAM_TOKEN");
        assertThat(registro).contains("error 401").doesNotContain("clave-inventada", "dato-privado");
    }

    @Test
    void unTokenMalCopiadoNoQuedaEnElRegistro(CapturedOutput registro) {
        InicioTelegram inicio = inicio("77:clave cortada", "https://web.example");
        inicio.conectar(List.of());
        assertThat(inicio.aviso()).contains("TELEGRAM_TOKEN");
        assertThat(registro).contains("caracteres no válidos").doesNotContain("cortada");
    }

    @Test
    void sinTokenOSinDireccionPublicaNoLlamaATelegram() {
        assertThat(inicio("", "").aviso()).isEqualTo("El bot todavía no está activado.");
        InicioTelegram inicio = inicio(TOKEN, "");
        inicio.conectar(List.of());
        assertThat(inicio.aviso()).contains("web publicada");
        assertThat(rutas).isEmpty();
    }

    @Test
    void responderEnviaElTextoYSiFallaNoSeCae(CapturedOutput registro) {
        ClienteTelegram cliente = cliente(TOKEN, "");
        cliente.responder("900000000001", "¿Qué quieres registrar?");
        assertThat(recibido.path("chat_id").longValue()).isEqualTo(900000000001L);
        assertThat(recibido.path("text").stringValue()).isEqualTo("¿Qué quieres registrar?");

        telegram.stop(0);
        cliente.responder("900000000001", "texto-privado");
        assertThat(registro).contains("No se pudo completar sendMessage")
                .doesNotContain("texto-privado", "clave-inventada", "900000000001");
    }

    private InicioTelegram inicio(String token, String url) {
        return new InicioTelegram(configuracion(token, url), cliente(token, url));
    }

    private ClienteTelegram cliente(String token, String url) {
        return new ClienteTelegram(configuracion(token, url), json);
    }

    private ConfiguracionTelegram configuracion(String token, String url) {
        return new ConfiguracionTelegram(token, url, "http://localhost:" + telegram.getAddress().getPort());
    }
}

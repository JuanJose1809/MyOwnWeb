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
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** El envío real, contra un servidor local que hace de Meta. */
@ExtendWith(OutputCaptureExtension.class)
class EnviadorWhatsappTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer meta;
    private int codigo = 200;
    private String cuerpo = "";
    private String ruta;
    private String autorizacion;
    private JsonNode recibido;

    @BeforeEach
    void levantar() throws Exception {
        meta = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        meta.createContext("/", intercambio -> {
            ruta = intercambio.getRequestURI().getPath();
            autorizacion = intercambio.getRequestHeaders().getFirst("Authorization");
            recibido = json.readTree(intercambio.getRequestBody().readAllBytes());
            byte[] respuesta = cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(codigo, respuesta.length == 0 ? -1 : respuesta.length);
            intercambio.getResponseBody().write(respuesta);
            intercambio.close();
        });
        meta.start();
    }

    @AfterEach
    void apagar() {
        meta.stop(0);
    }

    @Test
    void conTelefonoRespondeAlTelefono() {
        enviador().responder(mensaje("573000000000"), "¿Qué quieres registrar?");

        assertThat(ruta).isEqualTo("/1000/messages");
        assertThat(autorizacion).isEqualTo("Bearer token-inventado");
        assertThat(recibido.path("to").stringValue()).isEqualTo("573000000000");
        assertThat(recibido.has("recipient")).isFalse();
        assertThat(recibido.path("text").path("body").stringValue()).isEqualTo("¿Qué quieres registrar?");
    }

    @Test
    void sinTelefonoRespondeAlIdentificador() {
        enviador().responder(mensaje(null), "hola");

        assertThat(recibido.path("recipient").stringValue()).isEqualTo("CO.ana");
        assertThat(recibido.has("to")).isFalse();
    }

    @Test
    void siMetaRechazaONoRespondeNoSeCaeElBot() {
        codigo = 500;
        assertThatCode(() -> enviador().responder(mensaje(null), "hola")).doesNotThrowAnyException();
        EnviadorWhatsapp enviador = enviador();
        meta.stop(0);
        assertThatCode(() -> enviador.responder(mensaje(null), "hola")).doesNotThrowAnyException();
    }

    @Test
    void elRegistroDiceElErrorDeMetaSinDatosPersonales(CapturedOutput registro) {
        codigo = 401;
        cuerpo = "{\"error\":{\"code\":190,\"message\":\"dato-privado\"}}";
        enviador().responder(mensaje("573000000000"), "texto-privado");

        assertThat(registro).contains("HTTP 401, error 190")
                .doesNotContain("dato-privado", "texto-privado", "573000000000", "token-inventado");
    }

    @Test
    void unTokenMalCopiadoNoQuedaEnElRegistro(CapturedOutput registro) {
        enviador("token\ncortado").responder(mensaje(null), "hola");

        assertThat(registro).contains("WHATSAPP_TOKEN").doesNotContain("cortado");
    }

    private EnviadorWhatsapp enviador() {
        return enviador("token-inventado");
    }

    private EnviadorWhatsapp enviador(String token) {
        return new EnviadorWhatsapp(new ConfiguracionWhatsapp(token, "secreto", "verificacion", "1000",
                "http://localhost:" + meta.getAddress().getPort()), json);
    }

    private static MensajeEntrante mensaje(String telefono) {
        return new MensajeEntrante(Canal.WHATSAPP, "prueba-1", "CO.ana", telefono, "hola", Instant.now());
    }
}

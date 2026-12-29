package io.github.juanjose1809.webpersonal.whatsapp;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** El envío real, contra un servidor local que hace de Meta. */
class EnviadorWhatsappTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer meta;
    private int codigo = 200;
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
            intercambio.sendResponseHeaders(codigo, -1);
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

    private EnviadorWhatsapp enviador() {
        return new EnviadorWhatsapp(new ConfiguracionWhatsapp("token-inventado", "secreto", "verificacion", "1000",
                "http://localhost:" + meta.getAddress().getPort()), json);
    }

    private static MensajeEntrante mensaje(String telefono) {
        return new MensajeEntrante("prueba-1", "CO.ana", telefono, "hola", Instant.now());
    }
}

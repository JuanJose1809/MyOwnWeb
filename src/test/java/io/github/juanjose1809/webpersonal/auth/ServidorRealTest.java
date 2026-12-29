package io.github.juanjose1809.webpersonal.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Con el servidor levantado, porque MockMvc no pasa por la página interna
 * /error: ahí un 401 puede terminar convertido en una redirección.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ServidorRealTest {

    @Value("${local.server.port}")
    private int puerto;

    private final CookieManager cookies = new CookieManager();
    private final HttpClient navegador = HttpClient.newBuilder()
            .cookieHandler(cookies)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Test
    void laApiPrivadaSinSesionResponde401YNoRedirige() throws Exception {
        assertThat(enviar("GET", "/api/gym/ejercicios", "").statusCode()).isEqualTo(401);
        assertThat(enviar("GET", "/api/gym/historial", "").statusCode()).isEqualTo(401);
    }

    /** Con el servidor real, porque la página se sirve con un reenvío interno. */
    @Test
    void elPortafolioResponde200SinSesion() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", "/portafolio", "");

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.body()).contains("Juan José Vélez Arias");
    }

    @Test
    void laPaginaPrivadaSinSesionMandaAlLogin() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", "/pendientes/index.html", "");

        assertThat(respuesta.statusCode()).isEqualTo(302);
        assertThat(respuesta.headers().firstValue("Location").orElseThrow()).endsWith("/auth/login.html");
    }

    /** Usa un id imposible para no tocar datos aunque el bloqueo fallara. */
    @Test
    void laDemoRecibe403ConSuMensaje() throws Exception {
        enviar("GET", "/auth/login.html", ""); // entrega el token
        HttpResponse<String> login = enviar("POST", "/api/auth/login",
                "{\"nombreUsuario\":\"" + UsuarioDatosIniciales.USUARIO_DEMO
                        + "\",\"contrasena\":\"" + UsuarioDatosIniciales.CONTRASENA_DEMO + "\"}");
        assertThat(login.statusCode()).isEqualTo(200);

        HttpResponse<String> respuesta = enviar("DELETE", "/api/gym/series/-1", "");

        assertThat(respuesta.statusCode()).isEqualTo(403);
        assertThat(respuesta.body()).isEqualTo("{\"mensaje\":\"La cuenta demo es de solo lectura.\"}");
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo) throws Exception {
        HttpRequest peticion = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", token())
                .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        return navegador.send(peticion, HttpResponse.BodyHandlers.ofString());
    }

    private String token() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals("XSRF-TOKEN"))
                .map(HttpCookie::getValue).findFirst().orElse("");
    }
}

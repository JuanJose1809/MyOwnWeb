package io.github.juanjose1809.webpersonal.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regla 19 de docs/specs/login.md, con el servidor levantado y cookies reales,
 * tal como lo hace el navegador.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CsrfTest {

    private static final String PAGINA_VENCIDA =
            "{\"mensaje\":\"La página venció. Recárgala e intenta de nuevo.\"}";
    private static final String DEMO = "{\"nombreUsuario\":\"" + UsuarioDatosIniciales.USUARIO_DEMO
            + "\",\"contrasena\":\"" + UsuarioDatosIniciales.CONTRASENA_DEMO + "\"}";

    @Value("${local.server.port}")
    private int puerto;
    @Autowired
    private UsuarioRepository usuarioRepository;

    private final CookieManager cookies = new CookieManager();
    private final HttpClient navegador = HttpClient.newBuilder()
            .cookieHandler(cookies)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "PATCH", "DELETE"})
    void escribirSinTokenOConUnoFalsoDa403(String metodo) throws Exception {
        abrirLogin();
        for (String token : new String[]{null, "token-falso"}) {
            HttpResponse<String> respuesta = enviar(metodo, "/api/gym/ruta-inventada", "{}", token);
            assertThat(respuesta.statusCode()).isEqualTo(403);
            assertThat(respuesta.body()).isEqualTo(PAGINA_VENCIDA);
        }
        // Con el token pasa este control y llega al siguiente: falta iniciar sesión.
        assertThat(enviar(metodo, "/api/gym/ruta-inventada", "{}", token()).statusCode()).isEqualTo(401);
    }

    @Test
    void entrarYCrearCuentaTambienPidenToken() throws Exception {
        abrirLogin();
        String nueva = "{\"nombreUsuario\":\"sin_token\",\"contrasena\":\"clave-inventada-1\"}";

        assertThat(enviar("POST", "/api/auth/login", DEMO, null).statusCode()).isEqualTo(403);
        assertThat(enviar("POST", "/api/auth/registro", nueva, null).statusCode()).isEqualTo(403);

        assertThat(cookie("JSESSIONID")).isNull();
        assertThat(usuarioRepository.findByNombreUsuario("sin_token")).isEmpty();
    }

    @Test
    void cerrarSesionSinTokenNoLaCierra() throws Exception {
        abrirLogin();
        assertThat(enviar("POST", "/api/auth/login", DEMO, token()).statusCode()).isEqualTo(200);

        assertThat(enviar("POST", "/api/auth/logout", "", null).statusCode()).isEqualTo(403);
        assertThat(enviar("GET", "/api/auth/yo", "", null).statusCode()).isEqualTo(200);

        assertThat(enviar("POST", "/api/auth/logout", "", token()).statusCode()).isEqualTo(204);
        assertThat(enviar("GET", "/api/auth/yo", "", null).statusCode()).isEqualTo(401);
    }

    @Test
    void alEntrarYAlSalirCambianLaSesionYElToken() throws Exception {
        abrirLogin();
        String tokenAnonimo = token();
        enviar("POST", "/api/auth/login", DEMO, tokenAnonimo);
        String sesionDeAntes = cookie("JSESSIONID");
        String tokenDeAntes = token();
        assertThat(tokenDeAntes).isNotEqualTo(tokenAnonimo);

        assertThat(enviar("POST", "/api/auth/login", DEMO, tokenDeAntes).statusCode()).isEqualTo(200);
        assertThat(cookie("JSESSIONID")).isNotEqualTo(sesionDeAntes);
        assertThat(token()).isNotEqualTo(tokenDeAntes);
        assertThat(enviar("POST", "/api/auth/logout", "", tokenDeAntes).statusCode()).isEqualTo(403);

        String tokenDentro = token();
        assertThat(enviar("POST", "/api/auth/logout", "", tokenDentro).statusCode()).isEqualTo(204);
        assertThat(token()).isNotEqualTo(tokenDentro);
    }

    /** Para que una página nueva no quede enviando datos sin el token. */
    @Test
    void lasPaginasSoloEnvianDatosConElToken() throws Exception {
        PathMatchingResourcePatternResolver buscador = new PathMatchingResourcePatternResolver();
        for (Resource guion : buscador.getResources("classpath:/static/**/*.js")) {
            String codigo = guion.getContentAsString(StandardCharsets.UTF_8);
            if (codigo.contains("method:")) {
                assertThat(codigo).as(guion.getFilename()).contains("enviarConToken(");
                assertThat(codigo).as(guion.getFilename()).doesNotContainPattern("\\bfetch\\([^)]*method:");
            }
        }
        for (Resource pagina : buscador.getResources("classpath:/static/**/*.html")) {
            String html = pagina.getContentAsString(StandardCharsets.UTF_8);
            if (html.contains("<script")) {
                assertThat(html.indexOf("<script")).as(pagina.getDescription())
                        .isEqualTo(html.indexOf("<script src=\"/auth/csrf.js\"></script>"));
            }
        }
    }

    private void abrirLogin() throws Exception {
        assertThat(enviar("GET", "/auth/login.html", "", null).statusCode()).isEqualTo(200);
        assertThat(token()).isNotBlank();
    }

    private String token() {
        return cookie("XSRF-TOKEN");
    }

    private String cookie(String nombre) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals(nombre))
                .map(HttpCookie::getValue).findFirst().orElse(null);
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String cuerpo, String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Content-Type", "application/json")
                .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        if (token != null) {
            peticion.header("X-XSRF-TOKEN", token);
        }
        return navegador.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }
}

package io.github.juanjose1809.webpersonal.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * La configuración de internet (application-prod.properties), con el servidor
 * levantado y los encabezados que agrega Render. Usa la base de tests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${DB_URL}",
        "spring.datasource.username=${DB_USERNAME:dev}",
        "spring.datasource.password=${DB_PASSWORD:solo_local}",
        "registro.codigo=codigo-inventado"})
@ActiveProfiles("prod")
class PublicacionTest {

    @Value("${local.server.port}")
    private int puerto;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient navegador = HttpClient.newHttpClient();

    @Test
    void lasCookiesSoloViajanPorHttps() throws Exception {
        List<String> cookies = pedir("/pendientes/index.html").headers().allValues("Set-Cookie");

        assertThat(cookies).anyMatch(c -> c.startsWith("JSESSIONID=") && c.contains("HttpOnly"))
                .anyMatch(c -> c.startsWith("XSRF-TOKEN="))
                .allMatch(c -> c.contains("Secure") && c.contains("SameSite=Lax"));
    }

    /** Render consulta /portafolio para saber si la web está viva: no debe pedir sesión. */
    @Test
    void elPortafolioRespondeYExigeHttpsEnAdelante() throws Exception {
        HttpResponse<String> respuesta = pedir("/portafolio");

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.headers().firstValue("Strict-Transport-Security")).isPresent();
    }

    @Test
    void sinElCodigoNoSeCreaLaCuentaYConElSi() throws Exception {
        String nombre = "inv_" + Long.toString(System.nanoTime(), 36);
        try {
            for (String malo : new String[]{"null", "\"\"", "\"otro\""}) {
                HttpResponse<String> respuesta = registrar(nombre, malo);
                assertThat(respuesta.statusCode()).isEqualTo(403);
                assertThat(respuesta.body()).contains("El código de invitación no es válido.");
            }
            assertThat(usuarioRepository.findByNombreUsuario(nombre)).isEmpty();

            assertThat(registrar(nombre, "\" codigo-inventado \"").statusCode()).isEqualTo(201);
            assertThat(usuarioRepository.findByNombreUsuario(nombre)).isPresent();
        } finally {
            usuarioRepository.findByNombreUsuario(nombre).ifPresent(usuario -> {
                jdbc.update("delete from ejercicios where usuario_id = ?", usuario.getId());
                jdbc.update("delete from pendientes where usuario_id = ?", usuario.getId());
                usuarioRepository.delete(usuario);
            });
        }
    }

    @Test
    void siFaltaConfigurarElCodigoNadieSeRegistraEnInternet() {
        CodigoInvitacion olvidado = new CodigoInvitacion(" ", true);

        assertThatThrownBy(() -> olvidado.comprobar("")).isInstanceOf(CodigoInvitacionInvalidoException.class);
        assertThatThrownBy(() -> olvidado.comprobar(null)).isInstanceOf(CodigoInvitacionInvalidoException.class);
        assertThatCode(() -> new CodigoInvitacion("", false).comprobar(null)).doesNotThrowAnyException();
    }

    private HttpResponse<String> pedir(String ruta) throws Exception {
        return navegador.send(peticion(ruta).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> registrar(String nombre, String codigo) throws Exception {
        String token = "token-de-prueba";
        return navegador.send(peticion("/api/auth/registro")
                .header("Content-Type", "application/json")
                .header("Cookie", "XSRF-TOKEN=" + token)
                .header("X-XSRF-TOKEN", token)
                .POST(HttpRequest.BodyPublishers.ofString("{\"nombreUsuario\":\"" + nombre
                        + "\",\"contrasena\":\"clave-inventada-1\",\"codigoInvitacion\":" + codigo + "}"))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder peticion(String ruta) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "ejemplo.onrender.com");
    }
}

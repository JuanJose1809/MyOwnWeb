package io.github.juanjose1809.webpersonal.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Regla 20 de docs/specs/login.md. Cada test usa direcciones propias: la cuenta de fallos es compartida. */
@SpringBootTest(properties = "registro.codigo=codigo-inventado")
@Transactional
class LimiteIntentosTest {

    private static final String CLAVE = "clave-inventada-1";

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private RegistroService registroService;

    private MockMvc mockMvc;
    private String nombre;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(SecurityMockMvcConfigurers.springSecurity()).build();
        nombre = "lim_" + Long.toString(System.nanoTime(), 36);
        registroService.registrar(nombre, CLAVE);
    }

    @Test
    void trasDiezFallosEsaConexionEsperaPeroNoLaCuenta() throws Exception {
        for (int i = 0; i < 10; i++) {
            entrar(nombre, "equivocada", "203.0.113.1").andExpect(status().isUnauthorized());
        }
        entrar(nombre, CLAVE, "203.0.113.1")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.mensaje").value("Demasiados intentos. Espera 15 minutos e intenta de nuevo."));

        entrar(nombre, CLAVE, "203.0.113.2").andExpect(status().isOk());
    }

    @Test
    void laDemoAbreAunqueLaConexionEsteEnEspera() throws Exception {
        for (int i = 0; i < 10; i++) {
            entrar(nombre, "equivocada", "203.0.113.3");
        }
        entrar(UsuarioDatosIniciales.USUARIO_DEMO, UsuarioDatosIniciales.CONTRASENA_DEMO, "203.0.113.3")
                .andExpect(status().isOk());
    }

    @Test
    void entrarBienNoGastaIntentos() throws Exception {
        for (int i = 0; i < 12; i++) {
            entrar(nombre, CLAVE, "203.0.113.4").andExpect(status().isOk());
        }
    }

    @Test
    void losCodigosEquivocadosTambienCuentan() throws Exception {
        for (int i = 0; i < 10; i++) {
            registrar("otro", "203.0.113.5").andExpect(status().isForbidden());
        }
        registrar("codigo-inventado", "203.0.113.5").andExpect(status().isTooManyRequests());
        entrar(nombre, CLAVE, "203.0.113.5").andExpect(status().isTooManyRequests());
    }

    @Test
    void pasadosQuinceMinutosPuedeIntentarDeNuevo() {
        RelojDePrueba reloj = new RelojDePrueba();
        LimiteIntentos limite = new LimiteIntentos(reloj, "");
        MockHttpServletRequest visitante = desde("203.0.113.6");
        agotar(limite, visitante);

        reloj.avanzar(Duration.ofMinutes(14));
        assertThatThrownBy(() -> limite.contar(visitante)).hasMessageContaining("Espera 1 minuto e");
        reloj.avanzar(Duration.ofMinutes(1));
        assertThatCode(() -> limite.contar(visitante)).doesNotThrowAnyException();
    }

    @Test
    void enInternetUsaLaDireccionQuePoneCloudflareYNoLaInventada() {
        LimiteIntentos limite = new LimiteIntentos(new RelojDePrueba(), "CF-Connecting-IP");
        for (int i = 0; i < 10; i++) {
            limite.contar(porCloudflare("203.0.113.7", "10.0.0." + i));
        }
        assertThatThrownBy(() -> limite.contar(porCloudflare("203.0.113.7", "10.0.0.99")))
                .isInstanceOf(DemasiadosIntentosException.class);
        assertThatCode(() -> limite.contar(porCloudflare("203.0.113.8", "10.0.0.1"))).doesNotThrowAnyException();
    }

    @Test
    void enIpv6CambiarDeDireccionDentroDeLaMismaRedNoSirve() {
        LimiteIntentos limite = new LimiteIntentos(new RelojDePrueba(), "");
        agotar(limite, desde("2001:db8:1:1::1"));

        assertThatThrownBy(() -> limite.contar(desde("2001:db8:1:1:abcd::2")))
                .isInstanceOf(DemasiadosIntentosException.class);
        assertThatCode(() -> limite.contar(desde("2001:db8:1:2::1"))).doesNotThrowAnyException();
    }

    private static void agotar(LimiteIntentos limite, MockHttpServletRequest visitante) {
        for (int i = 0; i < LimiteIntentos.MAXIMO_DE_FALLOS; i++) {
            limite.contar(visitante);
        }
    }

    private static MockHttpServletRequest desde(String ip) {
        MockHttpServletRequest solicitud = new MockHttpServletRequest();
        solicitud.setRemoteAddr(ip);
        return solicitud;
    }

    /** Con forward-headers-strategy=framework, lo inventado en X-Forwarded-For llega como remoteAddr. */
    private static MockHttpServletRequest porCloudflare(String real, String inventada) {
        MockHttpServletRequest solicitud = desde(inventada);
        solicitud.addHeader("CF-Connecting-IP", real);
        return solicitud;
    }

    private ResultActions entrar(String usuario, String clave, String ip) throws Exception {
        return enviar("/api/auth/login",
                "{\"nombreUsuario\":\"" + usuario + "\",\"contrasena\":\"" + clave + "\"}", ip);
    }

    private ResultActions registrar(String codigo, String ip) throws Exception {
        return enviar("/api/auth/registro", "{\"nombreUsuario\":\"nueva_cuenta\",\"contrasena\":\"" + CLAVE
                + "\",\"codigoInvitacion\":\"" + codigo + "\"}", ip);
    }

    private ResultActions enviar(String ruta, String cuerpo, String ip) throws Exception {
        return mockMvc.perform(post(ruta).with(csrf()).with(solicitud -> {
            solicitud.setRemoteAddr(ip);
            return solicitud;
        }).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static class RelojDePrueba extends Clock {
        private Instant ahora = Instant.parse("2026-12-29T12:00:00Z");

        void avanzar(Duration cuanto) {
            ahora = ahora.plus(cuanto);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }
}

package io.github.juanjose1809.webpersonal.auth;

import io.github.juanjose1809.webpersonal.gym.CuadernoDeGymDePrueba;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reglas 6 y 14 de docs/specs/login.md: la cuenta demo solo lee. */
@SpringBootTest
@Transactional
@Import(CuadernoDeGymDePrueba.class)
class DemoSoloLecturaTest {

    private static final String CONTRASENA = "clave-inventada-1";

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private RegistroService registroService;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private CuadernoDeGymDePrueba cuaderno;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").with(csrf()))
                .build();
    }

    @AfterEach
    void limpiarSesion() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void laDemoNoPuedeCrearCorregirNiBorrarEnGymYNadaCambia() throws Exception {
        CuadernoDeGymDePrueba.Anotado anotado = cuaderno.anotarComo(UsuarioDatosIniciales.USUARIO_DEMO);
        MockHttpSession demo = entrarALaDemo();
        String historialAntes = leer("/api/gym/historial", demo);
        String ejerciciosAntes = leer("/api/gym/ejercicios", demo);

        rechaza(enviar(HttpMethod.POST, "/api/gym/ejercicios",
                "{\"nombre\":\"Inventado\",\"grupoMuscularId\":" + anotado.grupoId() + "}", demo));
        rechaza(enviar(HttpMethod.POST, "/api/gym/entrenamientos", "{\"fecha\":\"2020-01-01\"}", demo));
        rechaza(enviar(HttpMethod.POST, "/api/gym/entrenamientos/" + anotado.entrenamientoId() + "/series",
                "{\"ejercicioId\":" + anotado.ejercicioId() + ",\"peso\":10}", demo));
        rechaza(enviar(HttpMethod.PUT, "/api/gym/series/" + anotado.serieId(), "{\"peso\":999}", demo));
        rechaza(enviar(HttpMethod.DELETE, "/api/gym/series/" + anotado.serieId(), "", demo));
        rechaza(enviar(HttpMethod.DELETE, "/api/gym/ejercicios/" + anotado.ejercicioId(), "", demo));

        assertThat(leer("/api/gym/historial", demo)).isEqualTo(historialAntes);
        assertThat(leer("/api/gym/ejercicios", demo)).isEqualTo(ejerciciosAntes);
    }

    @Test
    void unaCuentaNormalSiPuede() throws Exception {
        String nombre = "prueba_" + Long.toString(System.nanoTime(), 36);
        registroService.registrar(nombre, CONTRASENA);
        CuadernoDeGymDePrueba.Anotado anotado = cuaderno.anotarComo(nombre);
        MockHttpSession sesion = entrar(nombre, CONTRASENA);

        enviar(HttpMethod.POST, "/api/gym/entrenamientos/" + anotado.entrenamientoId() + "/series",
                "{\"ejercicioId\":" + anotado.ejercicioId() + ",\"peso\":10}", sesion)
                .andExpect(status().isCreated());
        enviar(HttpMethod.PUT, "/api/gym/series/" + anotado.serieId(), "{\"peso\":95}", sesion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").value(95));
        enviar(HttpMethod.DELETE, "/api/gym/series/" + anotado.serieId(), "", sesion)
                .andExpect(status().isNoContent());
    }

    /** La ruta no existe: el bloqueo no depende de una lista de endpoints. */
    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "PATCH", "DELETE"})
    void elBloqueoCubreEndpointsFuturos(String metodo) throws Exception {
        rechaza(enviar(HttpMethod.valueOf(metodo), "/api/modulo-futuro/1", "{}", entrarALaDemo()));
    }

    @Test
    void laDemoNoPuedeRegistrarOtraCuenta() throws Exception {
        long cuantos = usuarioRepository.count();

        rechaza(enviar(HttpMethod.POST, "/api/auth/registro",
                "{\"nombreUsuario\":\"desde_demo\",\"contrasena\":\"" + CONTRASENA + "\"}", entrarALaDemo()));

        assertThat(usuarioRepository.count()).isEqualTo(cuantos);
    }

    @Test
    void laDemoPuedeCerrarSesionYVolverAEntrar() throws Exception {
        MockHttpSession demo = entrarALaDemo();
        mockMvc.perform(get("/api/auth/yo").session(demo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.esDemo").value(true));

        // Con la demo abierta también se puede iniciar sesión otra vez.
        enviar(HttpMethod.POST, "/api/auth/login", credencialesDemo(), demo).andExpect(status().isOk());

        enviar(HttpMethod.POST, "/api/auth/logout", "", demo).andExpect(status().isNoContent());
        assertThat(demo.isInvalid()).isTrue();
        entrarALaDemo();
    }

    private void rechaza(ResultActions resultado) throws Exception {
        resultado.andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("La cuenta demo es de solo lectura."));
    }

    private String leer(String ruta, MockHttpSession sesion) throws Exception {
        return mockMvc.perform(get(ruta).session(sesion))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions enviar(HttpMethod metodo, String ruta, String cuerpo, MockHttpSession sesion)
            throws Exception {
        return mockMvc.perform(request(metodo, ruta)
                .session(sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private MockHttpSession entrarALaDemo() throws Exception {
        return entrar(UsuarioDatosIniciales.USUARIO_DEMO, UsuarioDatosIniciales.CONTRASENA_DEMO);
    }

    private MockHttpSession entrar(String nombre, String contrasena) throws Exception {
        MockHttpSession sesion = new MockHttpSession();
        enviar(HttpMethod.POST, "/api/auth/login",
                "{\"nombreUsuario\":\"" + nombre + "\",\"contrasena\":\"" + contrasena + "\"}", sesion)
                .andExpect(status().isOk());
        return sesion;
    }

    private static String credencialesDemo() {
        return "{\"nombreUsuario\":\"" + UsuarioDatosIniciales.USUARIO_DEMO
                + "\",\"contrasena\":\"" + UsuarioDatosIniciales.CONTRASENA_DEMO + "\"}";
    }
}

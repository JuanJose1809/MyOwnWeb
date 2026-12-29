package io.github.juanjose1809.webpersonal.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro, inicio y cierre de sesión: reglas de docs/specs/login.md. */
@SpringBootTest
@Transactional
class LoginIntegrationTest {

    private static final String CONTRASENA = "clave-inventada-1";

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private String nombre;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").with(csrf()))
                .build();
        nombre = "prueba_" + Long.toString(System.nanoTime(), 36);
    }

    @Test
    void registroValidoCreaLaCuentaYPermiteEntrar() throws Exception {
        registrar(nombre, CONTRASENA).andExpect(status().isCreated());

        MockHttpSession sesion = new MockHttpSession();
        entrar(nombre, CONTRASENA, sesion).andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/yo").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreUsuario").value(nombre))
                .andExpect(jsonPath("$.esDemo").value(false));
    }

    @Test
    void usuarioRepetidoDevuelve409YNoCambiaLaCuentaOriginal() throws Exception {
        registrar(nombre, CONTRASENA).andExpect(status().isCreated());
        long cuantos = usuarioRepository.count();

        registrar(nombre, "otra-clave-inventada")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("Ese nombre de usuario ya existe."));

        assertThat(usuarioRepository.count()).isEqualTo(cuantos);
        entrar(nombre, CONTRASENA, new MockHttpSession()).andExpect(status().isOk());
    }

    @Test
    void contrasenaIncorrectaDevuelve401YNoAbreSesion() throws Exception {
        registrar(nombre, CONTRASENA).andExpect(status().isCreated());

        MockHttpSession sesion = new MockHttpSession();
        entrar(nombre, "no-es-la-clave", sesion)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Usuario o contraseña incorrectos."));

        mockMvc.perform(get("/api/auth/yo").session(sesion)).andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioInexistenteDaElMismoMensajeQueContrasenaIncorrecta() throws Exception {
        entrar(nombre, CONTRASENA, new MockHttpSession())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Usuario o contraseña incorrectos."));
    }

    @Test
    void laContrasenaSeGuardaComoHash() throws Exception {
        registrar(nombre, CONTRASENA).andExpect(status().isCreated());

        String guardada = usuarioRepository.findByNombreUsuario(nombre).orElseThrow().getContrasenaHash();

        assertThat(guardada).doesNotContain(CONTRASENA).startsWith("$2");
        assertThat(passwordEncoder.matches(CONTRASENA, guardada)).isTrue();
    }

    @Test
    void nombreOContrasenaCortosDevuelven400() throws Exception {
        registrar("ab", CONTRASENA).andExpect(status().isBadRequest());
        registrar("con espacio", CONTRASENA).andExpect(status().isBadRequest());
        registrar(nombre, "1234567").andExpect(status().isBadRequest());

        assertThat(usuarioRepository.findByNombreUsuario(nombre)).isEmpty();
    }

    @Test
    void rutaPrivadaSinSesion() throws Exception {
        mockMvc.perform(get("/api/gym/historial")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/respaldo/index.html")).andExpect(redirectedUrl("/auth/login.html"));
        mockMvc.perform(get("/almacen/datos-demo.js")).andExpect(redirectedUrl("/auth/login.html"));
    }

    // Regla 18: después de entrar se llega al calendario de Pendientes.

    @Test
    void despuesDeEntrarSeLlegaAlCalendarioDePendientes() throws Exception {
        for (String guion : new String[]{"/auth/login.js", "/auth/registro.js"}) {
            assertThat(leerPublico(guion))
                    .contains("window.location.href = '/pendientes/calendario.html'")
                    .doesNotContain("/gym/");
        }
        assertThat(leerPublico("/portafolio/index.html"))
                .contains("<a href=\"/pendientes/calendario.html\" class=\"entrar\">");
    }

    private String leerPublico(String ruta) throws Exception {
        return mockMvc.perform(get(ruta)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions registrar(String nombreUsuario, String contrasena) throws Exception {
        return mockMvc.perform(post("/api/auth/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credenciales(nombreUsuario, contrasena)));
    }

    private ResultActions entrar(String nombreUsuario, String contrasena, MockHttpSession sesion) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .session(sesion)
                .contentType(MediaType.APPLICATION_JSON)
                .content(credenciales(nombreUsuario, contrasena)));
    }

    private static String credenciales(String nombreUsuario, String contrasena) {
        return "{\"nombreUsuario\":\"" + nombreUsuario + "\",\"contrasena\":\"" + contrasena + "\"}";
    }
}

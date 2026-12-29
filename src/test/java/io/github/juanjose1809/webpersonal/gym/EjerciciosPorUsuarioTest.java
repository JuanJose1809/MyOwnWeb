package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reglas 3, 7 y 10 de gym.md con dos cuentas reales contra la API: la lista de
 * ejercicios no se comparte y nadie puede ver, usar ni borrar lo de otro.
 */
@SpringBootTest
@Transactional
class EjerciciosPorUsuarioTest {

    private static final String ANA = "ana_prueba";
    private static final String BETO = "beto_prueba";

    @Autowired
    private WebApplicationContext webApplicationContext;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private GrupoMuscularRepository grupoMuscularRepository;

    private MockMvc mockMvc;
    private long grupoId;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").with(csrf()))
                .build();
        usuarioRepository.save(new Usuario(ANA, "hash-no-importa-en-tests"));
        usuarioRepository.save(new Usuario(BETO, "hash-no-importa-en-tests"));
        grupoId = grupoMuscularRepository.save(new GrupoMuscular("Pecho-test-" + System.nanoTime())).getId();
    }

    @Test
    void cadaUsuarioVeSoloSusEjercicios() throws Exception {
        long deAna = crearEjercicio(ANA, "Press de Ana");
        long deBeto = crearEjercicio(BETO, "Press de Beto");

        // Con filtro de grupo y sin él: son dos consultas distintas.
        for (String ruta : new String[]{"/api/gym/ejercicios", "/api/gym/ejercicios?grupoMuscularId=" + grupoId}) {
            como(ANA, get(ruta)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == " + deAna + ")]").isNotEmpty())
                    .andExpect(jsonPath("$[?(@.id == " + deBeto + ")]").isEmpty());
            como(BETO, get(ruta)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.id == " + deBeto + ")]").isNotEmpty())
                    .andExpect(jsonPath("$[?(@.id == " + deAna + ")]").isEmpty());
        }
    }

    @Test
    void borrarElEjercicioDeOtroDa404YNoLoCambia() throws Exception {
        long deAna = crearEjercicio(ANA, "Press banca");

        como(BETO, delete("/api/gym/ejercicios/" + deAna))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("Ejercicio no encontrado."));

        como(ANA, get("/api/gym/ejercicios"))
                .andExpect(jsonPath("$[?(@.id == " + deAna + ")]").isNotEmpty());
    }

    @Test
    void cadaUsuarioPuedeBorrarElSuyo() throws Exception {
        long deAna = crearEjercicio(ANA, "Press banca");

        como(ANA, delete("/api/gym/ejercicios/" + deAna)).andExpect(status().isNoContent());

        como(ANA, get("/api/gym/ejercicios"))
                .andExpect(jsonPath("$[?(@.id == " + deAna + ")]").isEmpty());
    }

    @Test
    void dosUsuariosPuedenTenerUnEjercicioConElMismoNombre() throws Exception {
        long deAna = crearEjercicio(ANA, "Press banca");
        long deBeto = crearEjercicio(BETO, "press  BANCA ");
        assertThat(deBeto).isNotEqualTo(deAna);

        // Si Beto borra el suyo, el de Ana sigue activo.
        como(BETO, delete("/api/gym/ejercicios/" + deBeto)).andExpect(status().isNoContent());
        como(ANA, get("/api/gym/ejercicios"))
                .andExpect(jsonPath("$[?(@.id == " + deAna + ")]").isNotEmpty());
    }

    @Test
    void noSePuedeCrearUnaSerieConElEjercicioDeOtro() throws Exception {
        long deAna = crearEjercicio(ANA, "Press banca");
        long entrenamientoDeBeto = crearEntrenamiento(BETO);

        crearSerie(BETO, entrenamientoDeBeto, deAna)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("Ejercicio no encontrado."));
    }

    @Test
    void noSePuedeCorregirUnaSerieHaciaElEjercicioDeOtro() throws Exception {
        long deAna = crearEjercicio(ANA, "Press de Ana");
        long deBeto = crearEjercicio(BETO, "Press de Beto");
        long serieDeBeto = id(crearSerie(BETO, crearEntrenamiento(BETO), deBeto).andExpect(status().isCreated()));

        como(BETO, put("/api/gym/series/" + serieDeBeto)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CorregirSerieRequest(deAna, null))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("Ejercicio no encontrado."));
    }

    private ResultActions como(String usuario, MockHttpServletRequestBuilder peticion) throws Exception {
        return mockMvc.perform(peticion.with(user(usuario)));
    }

    private long crearEjercicio(String usuario, String nombre) throws Exception {
        return id(como(usuario, post("/api/gym/ejercicios")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CrearEjercicioRequest(nombre, grupoId))))
                .andExpect(status().isCreated()));
    }

    private long crearEntrenamiento(String usuario) throws Exception {
        return id(como(usuario, post("/api/gym/entrenamientos")).andExpect(status().isCreated()));
    }

    private ResultActions crearSerie(String usuario, long entrenamientoId, long ejercicioId) throws Exception {
        return como(usuario, post("/api/gym/entrenamientos/" + entrenamientoId + "/series")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CrearSerieRequest(ejercicioId, new BigDecimal("50")))));
    }

    private long id(ResultActions respuesta) throws Exception {
        return objectMapper.readTree(respuesta.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }
}

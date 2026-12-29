package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
@WithMockUser(username = "usuaria-integracion")
class GymIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").with(csrf()))
                .build();
        if (usuarioRepository.findByNombreUsuario("usuaria-integracion").isEmpty()) {
            usuarioRepository.save(new Usuario("usuaria-integracion", passwordEncoder.encode("irrelevante1234")));
        }
    }

    @Test
    void listaElCatalogoDeGruposMusculares() throws Exception {
        mockMvc.perform(get("/api/gym/grupos-musculares"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Pierna')]").isNotEmpty());
    }

    @Test
    void crearEjercicioDuplicadoEscritoDistintoDevuelveElMismo() throws Exception {
        long grupoPiernaId = idDeGrupoMuscular("Pierna");

        long idOriginal = crearEjercicio("Sentadilla búlgara", grupoPiernaId);
        long idRepetido = crearEjercicio("  sentadilla   búlgara ", grupoPiernaId);

        org.junit.jupiter.api.Assertions.assertEquals(idOriginal, idRepetido);
    }

    @Test
    void registrarSerieYLuegoVerUltimoEntrenamientoDelGrupo() throws Exception {
        long grupoPiernaId = idDeGrupoMuscular("Pierna");
        long ejercicioId = crearEjercicio("Sentadilla-" + System.nanoTime(), grupoPiernaId);
        long entrenamientoId = crearEntrenamiento();

        mockMvc.perform(post("/api/gym/entrenamientos/" + entrenamientoId + "/series")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CrearSerieRequest(ejercicioId, new java.math.BigDecimal("90")))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.peso").value(90));

        mockMvc.perform(get("/api/gym/grupos-musculares/" + grupoPiernaId + "/ultimo-entrenamiento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.series[0].ejercicio").value(org.hamcrest.Matchers.startsWith("Sentadilla-")))
                .andExpect(jsonPath("$.series[0].peso").value(90));
    }

    @Test
    void registrarSerieYVerlaEnElHistorial() throws Exception {
        long grupoPechoId = idDeGrupoMuscular("Pecho");
        long ejercicioId = crearEjercicio("Press banca-" + System.nanoTime(), grupoPechoId);
        long entrenamientoId = crearEntrenamiento();

        mockMvc.perform(post("/api/gym/entrenamientos/" + entrenamientoId + "/series")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CrearSerieRequest(ejercicioId, new java.math.BigDecimal("40")))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/gym/historial"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + entrenamientoId + ")]").isNotEmpty());
    }

    @Test
    void corregirYBorrarUnaSerie() throws Exception {
        long grupoEspaldaId = idDeGrupoMuscular("Espalda");
        long ejercicioId = crearEjercicio("Remo-" + System.nanoTime(), grupoEspaldaId);
        long entrenamientoId = crearEntrenamiento();

        String respuesta = mockMvc.perform(post("/api/gym/entrenamientos/" + entrenamientoId + "/series")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CrearSerieRequest(ejercicioId, new java.math.BigDecimal("50")))))
                .andReturn().getResponse().getContentAsString();
        long serieId = objectMapper.readTree(respuesta).get("id").asLong();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/gym/series/" + serieId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CorregirSerieRequest(null, new java.math.BigDecimal("55")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peso").value(55));

        mockMvc.perform(delete("/api/gym/series/" + serieId))
                .andExpect(status().isNoContent());
    }

    @Test
    void pesoNegativoDevuelveError400() throws Exception {
        long grupoBrazoId = idDeGrupoMuscular("Brazo");
        long ejercicioId = crearEjercicio("Curl-" + System.nanoTime(), grupoBrazoId);
        long entrenamientoId = crearEntrenamiento();

        mockMvc.perform(post("/api/gym/entrenamientos/" + entrenamientoId + "/series")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CrearSerieRequest(ejercicioId, new java.math.BigDecimal("-5")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El peso debe ser 0 o mayor."));
    }

    @Test
    void entrenamientoConFechaFuturaDevuelveError400() throws Exception {
        mockMvc.perform(post("/api/gym/entrenamientos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CrearEntrenamientoRequest(java.time.LocalDate.now().plusDays(1)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("No se puede registrar un entrenamiento en el futuro."));
    }

    private long idDeGrupoMuscular(String nombre) throws Exception {
        String respuesta = mockMvc.perform(get("/api/gym/grupos-musculares"))
                .andReturn().getResponse().getContentAsString();
        for (JsonNode nodo : objectMapper.readTree(respuesta)) {
            if (nodo.get("nombre").asText().equals(nombre)) {
                return nodo.get("id").asLong();
            }
        }
        throw new IllegalStateException("Grupo muscular sembrado no encontrado: " + nombre);
    }

    private long crearEjercicio(String nombre, long grupoMuscularId) throws Exception {
        String respuesta = mockMvc.perform(post("/api/gym/ejercicios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CrearEjercicioRequest(nombre, grupoMuscularId))))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("id").asLong();
    }

    private long crearEntrenamiento() throws Exception {
        String respuesta = mockMvc.perform(post("/api/gym/entrenamientos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CrearEntrenamientoRequest(null))))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("id").asLong();
    }
}

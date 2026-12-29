package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.RegistroService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reglas 14, 15 y 16 de docs/specs/gym.md, probadas por los endpoints. */
@SpringBootTest
@Transactional
@WithMockUser(username = "cuenta_reglas")
class ReglasDeRegistroGymTest {

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private RegistroService registroService;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").with(csrf()))
                .build();
        registroService.registrar("cuenta_reglas", "clave-inventada");
    }

    // Regla 14: lista inicial de ejercicios al crear la cuenta.

    @Test
    void laCuentaNuevaRecibeLaListaInicialPorGrupo() throws Exception {
        assertThat(nombresDelGrupo("Pierna")).containsExactlyInAnyOrder("Sentadilla", "Prensa",
                "Peso muerto rumano", "Extensión de cuádriceps", "Curl femoral", "Elevación de talones");
        assertThat(nombresDelGrupo("Pecho")).containsExactlyInAnyOrder("Press banca", "Press inclinado",
                "Aperturas", "Fondos");
        assertThat(nombresDelGrupo("Espalda")).containsExactlyInAnyOrder("Jalón al pecho", "Remo con barra",
                "Remo en polea", "Dominadas");
        assertThat(nombresDelGrupo("Hombro")).containsExactlyInAnyOrder("Press militar",
                "Elevaciones laterales", "Pájaros", "Face pull");
        assertThat(nombresDelGrupo("Brazo")).containsExactlyInAnyOrder("Curl con barra", "Curl martillo",
                "Extensión de tríceps en polea", "Press francés");
        assertThat(nombresDelGrupo("Abdomen")).containsExactlyInAnyOrder("Crunch en polea",
                "Elevación de piernas", "Crunch en máquina");
    }

    @Test
    void crearUnEjercicioDeLaListaInicialUsaElExistente() throws Exception {
        long sembrado = idDeEjercicio("Press banca");

        JsonNode repetido = enviar(post("/api/gym/ejercicios"),
                new CrearEjercicioRequest("  PRESS   banca ", idDeGrupo("Pecho")), 201);

        assertThat(repetido.get("id").asLong()).isEqualTo(sembrado);
    }

    // Regla 15: un solo entrenamiento por fecha.

    @Test
    void pedirUnEntrenamientoQueYaExisteLoDevuelveConSusSeries() throws Exception {
        long entrenamiento = entrenamientoDeHoy();
        agregarSerie(entrenamiento, idDeEjercicio("Sentadilla"), 90);

        JsonNode otraVez = enviar(post("/api/gym/entrenamientos"), new CrearEntrenamientoRequest(null), 200);

        assertThat(otraVez.get("id").asLong()).isEqualTo(entrenamiento);
        assertThat(otraVez.get("series")).hasSize(1);
        assertThat(otraVez.get("series").get(0).get("peso").asInt()).isEqualTo(90);
    }

    // Regla 16: orden de cada serie dentro de su ejercicio y entrenamiento.

    @Test
    void cadaEjercicioLlevaSuPropiaCuentaAunqueSeAlternen() throws Exception {
        long entrenamiento = entrenamientoDeHoy();
        long sentadilla = idDeEjercicio("Sentadilla");
        long prensa = idDeEjercicio("Prensa");

        assertThat(orden(agregarSerie(entrenamiento, sentadilla, 90))).isEqualTo(1);
        assertThat(orden(agregarSerie(entrenamiento, prensa, 200))).isEqualTo(1);
        assertThat(orden(agregarSerie(entrenamiento, sentadilla, 95))).isEqualTo(2);
        assertThat(orden(agregarSerie(entrenamiento, prensa, 210))).isEqualTo(2);
        assertThat(orden(agregarSerie(entrenamiento, sentadilla, 100))).isEqualTo(3);

        List<String> esperado = List.of("Sentadilla 1: 90", "Sentadilla 2: 95", "Sentadilla 3: 100",
                "Prensa 1: 200", "Prensa 2: 210");
        assertThat(historial()).isEqualTo(esperado);
        assertThat(ultimoDePierna()).isEqualTo(esperado);
    }

    @Test
    void laCuentaEmpiezaDeNuevoEnOtroEntrenamiento() throws Exception {
        long sentadilla = idDeEjercicio("Sentadilla");
        agregarSerie(entrenamientoDeHoy(), sentadilla, 90);
        long deAntes = enviar(post("/api/gym/entrenamientos"),
                new CrearEntrenamientoRequest(java.time.LocalDate.of(2026, 1, 5)), 201).get("id").asLong();

        assertThat(orden(agregarSerie(deAntes, sentadilla, 80))).isEqualTo(1);
    }

    @Test
    void borrarUnaSerieRenumeraLasQueQuedan() throws Exception {
        long entrenamiento = entrenamientoDeHoy();
        long sentadilla = idDeEjercicio("Sentadilla");
        long primera = agregarSerie(entrenamiento, sentadilla, 90).get("id").asLong();
        agregarSerie(entrenamiento, sentadilla, 95);
        agregarSerie(entrenamiento, sentadilla, 100);

        mockMvc.perform(delete("/api/gym/series/" + primera)).andExpect(status().isNoContent());

        assertThat(historial()).containsExactly("Sentadilla 1: 95", "Sentadilla 2: 100");
        assertThat(orden(agregarSerie(entrenamiento, sentadilla, 105))).isEqualTo(3);
    }

    @Test
    void cambiarElEjercicioLaDejaDeUltimaYRenumeraElAnterior() throws Exception {
        long entrenamiento = entrenamientoDeHoy();
        long sentadilla = idDeEjercicio("Sentadilla");
        long prensa = idDeEjercicio("Prensa");
        long primera = agregarSerie(entrenamiento, sentadilla, 90).get("id").asLong();
        agregarSerie(entrenamiento, sentadilla, 95);
        agregarSerie(entrenamiento, prensa, 200);

        JsonNode corregida = enviar(put("/api/gym/series/" + primera), new CorregirSerieRequest(prensa, null), 200);

        assertThat(orden(corregida)).isEqualTo(2);
        assertThat(historial()).containsExactlyInAnyOrder("Sentadilla 1: 95", "Prensa 1: 200", "Prensa 2: 90");
    }

    @Test
    void corregirElPesoOEnviarElMismoEjercicioNoCambiaElOrden() throws Exception {
        long entrenamiento = entrenamientoDeHoy();
        long sentadilla = idDeEjercicio("Sentadilla");
        long primera = agregarSerie(entrenamiento, sentadilla, 90).get("id").asLong();
        agregarSerie(entrenamiento, sentadilla, 95);

        enviar(put("/api/gym/series/" + primera),
                new CorregirSerieRequest(sentadilla, new java.math.BigDecimal("92")), 200);

        assertThat(historial()).containsExactly("Sentadilla 1: 92", "Sentadilla 2: 95");
    }

    private int orden(JsonNode serie) {
        return serie.path("orden").asInt(-1);
    }

    private String describir(JsonNode serie, String campoEjercicio) {
        return serie.get(campoEjercicio).asString() + " " + orden(serie) + ": " + serie.get("peso").asInt();
    }

    private List<String> historial() throws Exception {
        List<String> series = new ArrayList<>();
        for (JsonNode serie : leer("/api/gym/historial").get(0).get("series")) {
            series.add(describir(serie, "ejercicioNombre"));
        }
        return series;
    }

    private List<String> ultimoDePierna() throws Exception {
        List<String> series = new ArrayList<>();
        for (JsonNode serie : leer("/api/gym/grupos-musculares/" + idDeGrupo("Pierna") + "/ultimo-entrenamiento")
                .get("series")) {
            series.add(describir(serie, "ejercicio"));
        }
        return series;
    }

    private long entrenamientoDeHoy() throws Exception {
        return enviar(post("/api/gym/entrenamientos"), new CrearEntrenamientoRequest(null), 201).get("id").asLong();
    }

    private JsonNode agregarSerie(long entrenamiento, long ejercicio, int peso) throws Exception {
        return enviar(post("/api/gym/entrenamientos/" + entrenamiento + "/series"),
                new CrearSerieRequest(ejercicio, java.math.BigDecimal.valueOf(peso)), 201);
    }

    private long idDeGrupo(String nombre) throws Exception {
        return idPorNombre("/api/gym/grupos-musculares", nombre);
    }

    private long idDeEjercicio(String nombre) throws Exception {
        return idPorNombre("/api/gym/ejercicios", nombre);
    }

    private long idPorNombre(String url, String nombre) throws Exception {
        for (JsonNode nodo : leer(url)) {
            if (nodo.get("nombre").asString().equals(nombre)) {
                return nodo.get("id").asLong();
            }
        }
        throw new AssertionError("No aparece \"" + nombre + "\" en " + url);
    }

    private HashSet<String> nombresDelGrupo(String grupo) throws Exception {
        HashSet<String> nombres = new HashSet<>();
        leer("/api/gym/ejercicios?grupoMuscularId=" + idDeGrupo(grupo))
                .forEach(nodo -> nombres.add(nodo.get("nombre").asString()));
        return nombres;
    }

    private JsonNode leer(String url) throws Exception {
        return json.readTree(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    private JsonNode enviar(MockHttpServletRequestBuilder peticion, Object cuerpo, int estado) throws Exception {
        return json.readTree(mockMvc.perform(peticion.contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(cuerpo)))
                .andExpect(status().is(estado))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}

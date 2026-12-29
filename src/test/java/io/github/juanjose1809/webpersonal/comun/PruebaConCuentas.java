package io.github.juanjose1809.webpersonal.comun;

import io.github.juanjose1809.webpersonal.auth.RegistroService;
import io.github.juanjose1809.webpersonal.auth.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dos cuentas nuevas por test y peticiones HTTP a nombre de cada una. Todo se deshace al terminar. */
@SpringBootTest
@Transactional
public abstract class PruebaConCuentas {

    protected static final String ANA = "ana_modulos";
    protected static final String BETO = "beto_modulos";

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private RegistroService registroService;
    @Autowired
    private ObjectMapper json;

    private MockMvc mockMvc;
    protected Usuario ana;
    protected Usuario beto;

    @BeforeEach
    void crearCuentas() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .defaultRequest(get("/").with(csrf()))
                .build();
        ana = registroService.registrar(ANA, "clave-inventada-1");
        beto = registroService.registrar(BETO, "clave-inventada-1");
    }

    protected ResultActions pedir(String cuenta, HttpMethod metodo, String ruta, String cuerpo) throws Exception {
        return mockMvc.perform(request(metodo, ruta).with(user(cuenta))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    /** Hace la petición, exige que salga bien y devuelve la respuesta. */
    protected JsonNode bien(String cuenta, HttpMethod metodo, String ruta, String cuerpo) throws Exception {
        String respuesta = pedir(cuenta, metodo, ruta, cuerpo)
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return respuesta.isEmpty() ? null : json.readTree(respuesta);
    }

    protected JsonNode leer(String cuenta, String ruta) throws Exception {
        return bien(cuenta, HttpMethod.GET, ruta, "");
    }

    protected void rechaza(String cuenta, HttpMethod metodo, String ruta, String cuerpo, int estado, String mensaje)
            throws Exception {
        pedir(cuenta, metodo, ruta, cuerpo)
                .andExpect(status().is(estado))
                .andExpect(jsonPath("$.mensaje").value(mensaje));
    }

    /** La demo lee datos en la ruta, pero no puede cambiar nada con los demás métodos. */
    protected JsonNode laDemoSoloLee(String ruta) throws Exception {
        RequestPostProcessor demo = user("demo").authorities(new SimpleGrantedAuthority("DEMO"));
        for (HttpMethod metodo : new HttpMethod[]{HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE}) {
            mockMvc.perform(request(metodo, ruta).with(demo).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.mensaje").value("La cuenta demo es de solo lectura."));
        }
        JsonNode datos = leer("demo", ruta);
        assertThat(datos.isEmpty()).isFalse();
        return datos;
    }
}

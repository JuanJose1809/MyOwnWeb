package io.github.juanjose1809.webpersonal.portafolio;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reglas de docs/specs/portafolio.md. Todas las peticiones van sin sesión. */
@SpringBootTest
class PortafolioIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    // Reglas 1 y 2: el portafolio vive en /portafolio y la raíz lleva allí.

    @Test
    void elPortafolioSeVeSinSesion() throws Exception {
        mockMvc.perform(get("/portafolio"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/portafolio/index.html"));

        assertThat(pagina()).contains("Juan José Vélez Arias");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/portafolio/"})
    void laRaizLlevaAlPortafolio(String ruta) throws Exception {
        mockMvc.perform(get(ruta))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portafolio"));
    }

    // Regla 6: primero web personal, finca y bodegas.

    @Test
    void losProyectosPrincipalesVanPrimeroYEnOrden() throws Exception {
        assertThat(pagina()).containsSubsequence(
                "<h3>Web personal", "<h3>Gestión de finca porcina", "<h3>Manejo de bodegas", "<h3>SIVVE");
    }

    // Regla 10: el botón de la hoja de vida solo existe si existe el PDF.

    @Test
    void elBotonDeHojaDeVidaApareceSoloSiEstaElPdf() throws Exception {
        String ruta = "/portafolio/hoja-de-vida.pdf";
        boolean hayPdf = new ClassPathResource("static" + ruta).exists();

        assertThat(pagina().contains("href=\"" + ruta + "\"")).isEqualTo(hayPdf);
        if (hayPdf) {
            mockMvc.perform(get(ruta)).andExpect(status().isOk());
        }
    }

    // Regla 11: sin teléfono en la página.

    @Test
    void laPaginaNoMuestraUnTelefono() throws Exception {
        assertThat(pagina()).doesNotContain("tel:")
                .doesNotContainPattern("\\b3\\d{2}[ .-]?\\d{3}[ .-]?\\d{2}[ .-]?\\d{2}\\b");
    }

    /** Meta la revisa sin iniciar sesión antes de publicar la app de WhatsApp. */
    @Test
    void laPaginaDePrivacidadSeVeSinSesion() throws Exception {
        mockMvc.perform(get("/privacidad"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/privacidad/index.html"));

        assertThat(mockMvc.perform(get("/privacidad/index.html")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("Política de privacidad", "id=\"borrar\"", "id=\"condiciones\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/portafolio/portafolio.css", "/auth/login.html", "/auth/registro.html"})
    void losDemasRecursosPublicosRespondenSinSesion(String ruta) throws Exception {
        mockMvc.perform(get(ruta)).andExpect(status().isOk());
    }

    // Todo lo demás sigue pidiendo sesión.

    @ParameterizedTest
    @ValueSource(strings = {
            "/gym/index.html", "/gym/historial.html",
            "/pendientes/index.html", "/pendientes/calendario.html",
            "/habitos/index.html", "/finanzas/index.html", "/inicio/index.html"})
    void lasPaginasPrivadasMandanAlLogin(String ruta) throws Exception {
        mockMvc.perform(get(ruta))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/auth/login.html"));
    }

    @Test
    void laApiPrivadaResponde401SinSesion() throws Exception {
        mockMvc.perform(get("/api/gym/historial")).andExpect(status().isUnauthorized());
    }

    private String pagina() throws Exception {
        return mockMvc.perform(get("/portafolio/index.html"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}

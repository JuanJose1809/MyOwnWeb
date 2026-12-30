package io.github.juanjose1809.webpersonal.bot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Casos de docs/specs/telegram.md, entrando por la misma dirección que usa Telegram. */
@TestPropertySource(properties = {"telegram.token=77:token-inventado", "telegram.url-publica="})
class TelegramTest extends ConversacionDePrueba {

    private static final String WEBHOOK_TELEGRAM = "/api/telegram/webhook";
    private static final long TG_ANA = 900000000001L;
    private static final long TG_LUIS = 900000000002L;

    @Autowired
    private ConfiguracionTelegram configuracion;
    @MockitoBean
    private ClienteTelegram cliente;
    @MockitoBean
    private InicioTelegram inicio;

    @BeforeEach
    void botListo() {
        base.update("delete from whatsapp_mensajes where id like 'telegram:77:%'");
        when(inicio.nombreBot()).thenReturn("PruebaBot");
    }

    @Test
    void sinElSecretoResponde401YNoCambiaNada() throws Exception {
        conectarTelegram(ANA, TG_ANA);
        byte[] cuerpo = aviso(TG_ANA, "private", "1", ++consecutivo);

        for (String secreto : new String[]{null, "", "otro", "77:token-inventado"}) {
            assertThat(entregarTelegram(cuerpo, secreto).getStatus()).isEqualTo(401);
        }
        assertThat(paso(ANA)).isEqualTo("menu");
        assertThat(entregarTelegram(cuerpo, configuracion.secretoWebhook()).getStatus()).isEqualTo(200);
        assertThat(paso(ANA)).isEqualTo("gym.grupo");
    }

    @Test
    void elEnlaceDeLaWebConectaYMuestraElMenu() throws Exception {
        JsonNode datos = pedirCodigoTelegram(ANA);
        String codigo = datos.get("codigo").stringValue();
        assertThat(datos.get("enlace").stringValue()).isEqualTo("https://t.me/PruebaBot?start=" + codigo);

        assertThat(decir(TG_ANA, "/start " + codigo))
                .startsWith("Listo, este Telegram quedó conectado a la cuenta " + ANA).contains("1. Gym", "4. Finanzas");
        assertThat(estado(ANA).get("conectado").booleanValue()).isTrue();
        assertThat(decir(TG_LUIS, "/start " + codigo)).isNull();
    }

    @Test
    void aAlguienSinConectarNoLeContesta() throws Exception {
        assertThat(decir(TG_ANA, "/start")).isNull();
        assertThat(decir(TG_ANA, "hola")).isNull();
        assertThat(decir(TG_ANA, "/start ABCDEFGH")).isNull();
        assertThat(decir(TG_ANA, null)).isNull();
    }

    @Test
    void registrarYDeshacerEnGymSoloTocaSuCuenta() throws Exception {
        conectarTelegram(ANA, TG_ANA);
        conectarTelegram(LUIS, TG_LUIS);
        for (String texto : List.of("1", "2", "1")) {
            decir(TG_ANA, texto);
        }
        assertThat(decir(TG_ANA, "135 135 140")).startsWith("Guardado: Press banca");
        assertThat(pesos(ANA)).containsExactly("135.00", "135.00", "140.00");
        assertThat(pesos(LUIS)).isEmpty();

        decir(TG_ANA, "/deshacer");
        assertThat(pesos(ANA)).isEmpty();
        assertThat(decir(TG_ANA, "/menu")).startsWith("¿Qué quieres registrar?");
        assertThat(decir(TG_ANA, null)).isEqualTo("Solo entiendo texto.");
    }

    @Test
    void tocarOtraVezElEnlaceNoGuardaElCodigoComoDato() throws Exception {
        conectarTelegram(ANA, TG_ANA);
        decir(TG_ANA, "2");
        decir(TG_ANA, "2");
        assertThat(decir(TG_ANA, "/start ABCDEFGH")).startsWith("¿Qué quieres registrar?");
        assertThat(paso(ANA)).isEqualTo("menu");
    }

    @Test
    void unCodigoSoloSirveEnSuCanal() throws Exception {
        String deTelegram = pedirCodigoTelegram(ANA).get("codigo").stringValue();
        String deWhatsapp = pedirCodigo(ANA);

        assertThat(escribir(WA_ANA, "conectar " + deTelegram)).isNull();
        assertThat(decir(TG_ANA, "conectar " + deWhatsapp)).isNull();
        assertThat(contar("whatsapp_conexiones", ANA)).isZero();
    }

    @Test
    void losDosCanalesSeUsanALaVezSinMezclarse() throws Exception {
        conectar(ANA, WA_ANA);
        conectarTelegram(ANA, TG_ANA);
        decir(TG_ANA, "1");
        assertThat(escribir(WA_ANA, "hola")).startsWith("¿Qué quieres registrar?");
        assertThat(decir(TG_ANA, "2")).contains("Press banca");

        assertThat(web.perform(delete("/api/telegram/conexion").with(user(ANA)).with(csrf()))
                .andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(decir(TG_ANA, "hola")).isNull();
        assertThat(escribir(WA_ANA, "hola")).startsWith("¿Qué quieres registrar?");
    }

    @Test
    void enUnGrupoNoContesta() throws Exception {
        conectarTelegram(ANA, TG_ANA);
        reset(cliente);
        for (String tipo : List.of("group", "supergroup", "channel")) {
            entregarTelegram(aviso(TG_ANA, tipo, "1", ++consecutivo), configuracion.secretoWebhook());
        }
        verifyNoInteractions(cliente);
        assertThat(paso(ANA)).isEqualTo("menu");
    }

    @Test
    void elMismoAvisoDosVecesSoloSeAtiendeUna() throws Exception {
        conectarTelegram(ANA, TG_ANA);
        for (String texto : List.of("1", "2", "1")) {
            decir(TG_ANA, texto);
        }
        byte[] cuerpo = aviso(TG_ANA, "private", "135", ++consecutivo);
        entregarTelegram(cuerpo, configuracion.secretoWebhook());
        entregarTelegram(cuerpo, configuracion.secretoWebhook());
        assertThat(pesos(ANA)).containsExactly("135.00");
    }

    @Test
    void siElBotNoEstaListoLaPaginaDicePorQue() throws Exception {
        when(inicio.aviso()).thenReturn("Telegram no reconoce el token.");
        assertThat(estado(ANA).get("disponible").booleanValue()).isFalse();
        assertThat(estado(ANA).get("aviso").stringValue()).isEqualTo("Telegram no reconoce el token.");
        assertThat(web.perform(post("/api/telegram/codigo").with(user(ANA)).with(csrf()))
                .andReturn().getResponse().getStatus()).isEqualTo(503);
    }

    private void conectarTelegram(String cuenta, long persona) throws Exception {
        assertThat(decir(persona, "/start " + pedirCodigoTelegram(cuenta).get("codigo").stringValue())).startsWith("Listo");
    }

    private JsonNode pedirCodigoTelegram(String cuenta) throws Exception {
        return json.readTree(web.perform(post("/api/telegram/codigo").with(user(cuenta)).with(csrf()))
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode estado(String cuenta) throws Exception {
        return json.readTree(web.perform(get("/api/telegram/conexion").with(user(cuenta)))
                .andReturn().getResponse().getContentAsString());
    }

    /** Lo que contesta el bot, o null si no contesta. Con texto null se simula un audio. */
    private String decir(long persona, String texto) throws Exception {
        reset(cliente);
        assertThat(entregarTelegram(aviso(persona, "private", texto, ++consecutivo), configuracion.secretoWebhook())
                .getStatus()).isEqualTo(200);
        ArgumentCaptor<String> respuesta = ArgumentCaptor.forClass(String.class);
        verify(cliente, atLeast(0)).responder(eq(String.valueOf(persona)), respuesta.capture());
        verify(cliente, atLeast(0)).responder(any(), any());
        assertThat(respuesta.getAllValues()).hasSizeLessThanOrEqualTo(1);
        return respuesta.getAllValues().isEmpty() ? null : respuesta.getValue();
    }

    private MockHttpServletResponse entregarTelegram(byte[] cuerpo, String secreto) throws Exception {
        var peticion = post(WEBHOOK_TELEGRAM).contentType("application/json").content(cuerpo);
        if (secreto != null) {
            peticion.header("X-Telegram-Bot-Api-Secret-Token", secreto);
        }
        return web.perform(peticion).andReturn().getResponse();
    }

    private byte[] aviso(long persona, String tipo, String texto, int numero) {
        Map<String, Object> mensaje = new HashMap<>(Map.of("message_id", numero, "date", Instant.now().getEpochSecond(),
                "from", Map.of("id", persona, "is_bot", false), "chat", Map.of("id", persona, "type", tipo)));
        if (texto != null) {
            mensaje.put("text", texto);
        }
        return json.writeValueAsBytes(Map.of("update_id", numero, "message", mensaje));
    }
}

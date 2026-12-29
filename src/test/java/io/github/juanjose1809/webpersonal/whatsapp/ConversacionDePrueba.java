package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.auth.RegistroService;
import io.github.juanjose1809.webpersonal.gym.SerieService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Escribe al bot por la misma dirección que usa Meta. Solo se simula el envío de la respuesta. */
@SpringBootTest(properties = {
        "whatsapp.token=token-inventado",
        "whatsapp.app-secret=secreto-inventado",
        "whatsapp.verify-token=verificacion-inventada",
        "whatsapp.phone-number-id=1000"})
abstract class ConversacionDePrueba {

    static final String WEBHOOK = "/api/whatsapp/webhook";
    static final String ANA = "bot_ana";
    static final String LUIS = "bot_luis";
    static final String WA_ANA = "CO.ana";
    static final String WA_LUIS = "CO.luis";

    @Autowired
    WebApplicationContext contexto;
    @Autowired
    RegistroService registroService;
    @Autowired
    JdbcTemplate base;
    @Autowired
    ObjectMapper json;
    @MockitoBean
    EnviadorWhatsapp enviador;
    @MockitoSpyBean
    SerieService serieService;

    MockMvc web;
    int consecutivo;

    @BeforeEach
    void preparar() {
        web = MockMvcBuilders.webAppContextSetup(contexto).apply(SecurityMockMvcConfigurers.springSecurity()).build();
        limpiar();
        registroService.registrar(ANA, "clave-inventada-1");
        registroService.registrar(LUIS, "clave-inventada-1");
    }

    @AfterEach
    void limpiar() {
        base.update("delete from whatsapp_mensajes where id like 'prueba-%'");
        for (String cuenta : List.of(ANA, LUIS)) {
            String suya = " where usuario_id = (select id from usuarios where nombre_usuario = ?)";
            base.update("delete from series where entrenamiento_id in (select id from entrenamientos" + suya + ")", cuenta);
            base.update("delete from habitos_marcas where habito_id in (select h.id from habitos h join habitos_hojas j "
                    + "on j.id = h.hoja_id" + suya.replace("usuario_id", "j.usuario_id") + ")", cuenta);
            base.update("delete from habitos where hoja_id in (select id from habitos_hojas" + suya + ")", cuenta);
            base.update("delete from movimientos where fondo_id in (select id from fondos" + suya + ")", cuenta);
            base.update("delete from deudas_personas where deuda_id in (select id from deudas" + suya + ")", cuenta);
            for (String tabla : List.of("entrenamientos", "ejercicios", "pendientes",
                    "pendientes_con_fecha", "pendientes_ajustes", "habitos_hojas", "fondos", "deudas",
                    "whatsapp_conexiones", "whatsapp_codigos")) {
                base.update("delete from " + tabla + suya, cuenta);
            }
            base.update("delete from usuarios where nombre_usuario = ?", cuenta);
        }
    }

    void guardarPressBanca(String whatsapp, String pesos) throws Exception {
        for (String texto : List.of("1", "2", "1")) {
            escribir(whatsapp, texto);
        }
        assertThat(escribir(whatsapp, pesos)).startsWith("Guardado: Press banca");
    }

    void conectar(String cuenta, String whatsapp) throws Exception {
        assertThat(escribir(whatsapp, "conectar " + pedirCodigo(cuenta))).startsWith("Listo");
    }

    String pedirCodigo(String cuenta) throws Exception {
        return json.readTree(pedir(cuenta).getContentAsString()).get("codigo").stringValue();
    }

    MockHttpServletResponse pedir(String cuenta) throws Exception {
        return web.perform(post("/api/whatsapp/codigo").with(user(cuenta)).with(csrf())).andReturn().getResponse();
    }

    MockHttpServletResponse verificar(String token) throws Exception {
        return web.perform(get(WEBHOOK).param("hub.mode", "subscribe").param("hub.verify_token", token)
                .param("hub.challenge", "12345")).andReturn().getResponse();
    }

    /** Lo que contesta el bot, o null si no contesta. Con texto null se simula un audio. */
    String escribir(String whatsapp, String texto) throws Exception {
        return enviar(whatsapp, texto, Instant.now());
    }

    String enviar(String whatsapp, String texto, Instant cuando) throws Exception {
        reset(enviador);
        byte[] cuerpo = aviso(whatsapp, "prueba-" + ++consecutivo, texto, cuando);
        assertThat(entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "secreto-inventado")).getStatus()).isEqualTo(200);
        ArgumentCaptor<String> respuesta = ArgumentCaptor.forClass(String.class);
        verify(enviador, atLeast(0)).responder(any(), respuesta.capture());
        assertThat(respuesta.getAllValues()).hasSizeLessThanOrEqualTo(1);
        return respuesta.getAllValues().isEmpty() ? null : respuesta.getValue();
    }

    MockHttpServletResponse entregar(byte[] cuerpo, String firma) throws Exception {
        var peticion = post(WEBHOOK).contentType("application/json").content(cuerpo);
        if (firma != null) {
            peticion.header("X-Hub-Signature-256", firma);
        }
        return web.perform(peticion).andReturn().getResponse();
    }

    byte[] aviso(String whatsapp, String id, String texto, Instant cuando) {
        Map<String, Object> mensaje = new HashMap<>(Map.of("id", id, "from_user_id", whatsapp,
                "timestamp", String.valueOf(cuando.getEpochSecond()), "type", texto == null ? "audio" : "text"));
        if (texto != null) {
            mensaje.put("text", Map.of("body", texto));
        }
        return json.writeValueAsBytes(Map.of("object", "whatsapp_business_account", "entry", List.of(Map.of(
                "changes", List.of(Map.of("field", "messages", "value", Map.of(
                        "metadata", Map.of("phone_number_id", "1000"), "messages", List.of(mensaje))))))));
    }

    void retroceder(int minutos) {
        base.update("update whatsapp_conexiones set ultimo_mensaje = now() - make_interval(mins => ?) "
                + "where whatsapp_id = ?", minutos, WA_ANA);
    }

    String paso(String cuenta) {
        return base.queryForObject("select c.paso from whatsapp_conexiones c join usuarios u on u.id = c.usuario_id "
                + "where u.nombre_usuario = ?", String.class, cuenta);
    }

    long contar(String tabla, String cuenta) {
        return base.queryForObject("select count(*) from " + tabla + " t join usuarios u on u.id = t.usuario_id "
                + "where u.nombre_usuario = ?", Long.class, cuenta);
    }

    List<String> pesos(String cuenta) {
        return new ArrayList<>(base.queryForList("select s.peso::text from series s join entrenamientos e "
                + "on e.id = s.entrenamiento_id join usuarios u on u.id = e.usuario_id "
                + "where u.nombre_usuario = ? order by s.id", String.class, cuenta));
    }

    static LocalDate hoy() {
        return LocalDate.now(ZoneId.of("America/Bogota"));
    }
}

package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.auth.RegistroService;
import io.github.juanjose1809.webpersonal.gym.SerieService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Reglas de docs/specs/whatsapp.md, entrando por la misma dirección que usa Meta
 * y con la base real. Lo único simulado es el envío de la respuesta.
 */
@SpringBootTest(properties = {
        "whatsapp.token=token-inventado",
        "whatsapp.app-secret=secreto-inventado",
        "whatsapp.verify-token=verificacion-inventada",
        "whatsapp.phone-number-id=1000"})
class BotWhatsappTest {

    private static final String WEBHOOK = "/api/whatsapp/webhook";
    private static final String ANA = "bot_ana";
    private static final String LUIS = "bot_luis";
    private static final String WA_ANA = "CO.ana";
    private static final String WA_LUIS = "CO.luis";

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private RegistroService registroService;
    @Autowired
    private JdbcTemplate base;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private EnviadorWhatsapp enviador;
    @MockitoSpyBean
    private SerieService serieService;

    private MockMvc web;
    private int consecutivo;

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
            for (String tabla : List.of("entrenamientos", "ejercicios", "pendientes",
                    "whatsapp_conexiones", "whatsapp_codigos")) {
                base.update("delete from " + tabla + suya, cuenta);
            }
            base.update("delete from usuarios where nombre_usuario = ?", cuenta);
        }
    }

    // Seguridad

    @Test
    void sinFirmaOConFirmaFalsaResponde401YNoCambiaNada() throws Exception {
        conectar(ANA, WA_ANA);
        byte[] cuerpo = aviso(WA_ANA, "prueba-falsa", "1", Instant.now());

        for (String firma : new String[]{null, "", "sha256=00", FirmaWhatsapp.firmar(cuerpo, "otro-secreto")}) {
            assertThat(entregar(cuerpo, firma).getStatus()).isEqualTo(401);
        }
        assertThat(paso(ANA)).isEqualTo("menu");
        assertThat(entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "secreto-inventado")).getStatus()).isEqualTo(200);
        assertThat(paso(ANA)).isEqualTo("gym.grupo");
    }

    @Test
    void metaCompruebaLaDireccionConElTokenDeVerificacion() throws Exception {
        MockHttpServletResponse bien = verificar("verificacion-inventada");
        assertThat(bien.getStatus()).isEqualTo(200);
        assertThat(bien.getContentAsString()).isEqualTo("12345");
        assertThat(verificar("otra").getStatus()).isEqualTo(403);
    }

    @Test
    void aUnNumeroNoRegistradoNoLeContesta() throws Exception {
        assertThat(escribir("CO.desconocido", "hola")).isNull();
        assertThat(escribir("CO.desconocido", "conectar ABCDEFGH")).isNull();
        assertThat(escribir("CO.desconocido", null)).isNull();
    }

    @Test
    void losMensajesDirigidosAOtroNumeroDelBotSeIgnoran() throws Exception {
        conectar(ANA, WA_ANA);
        byte[] cuerpo = new String(aviso(WA_ANA, "prueba-otro", "1", Instant.now()), StandardCharsets.UTF_8)
                .replace("\"1000\"", "\"2000\"").getBytes(StandardCharsets.UTF_8);

        assertThat(entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "secreto-inventado")).getStatus()).isEqualTo(200);
        assertThat(paso(ANA)).isEqualTo("menu");
    }

    @Test
    void cadaWhatsappSoloTocaLosDatosDeSuCuenta() throws Exception {
        conectar(ANA, WA_ANA);
        conectar(LUIS, WA_LUIS);
        guardarPressBanca(WA_ANA, "135 135 140");

        assertThat(pesos(ANA)).containsExactly("135.00", "135.00", "140.00");
        assertThat(pesos(LUIS)).isEmpty();
        escribir(WA_LUIS, "1");
        assertThat(escribir(WA_LUIS, "2")).startsWith("Pecho: todavía no hay registros.");
    }

    // Conectar

    @Test
    void elCodigoSirveUnaSolaVez() throws Exception {
        String codigo = pedirCodigo(ANA);

        assertThat(escribir(WA_ANA, "Conectar " + codigo.toLowerCase()))
                .startsWith("Listo, este WhatsApp quedó conectado a la cuenta " + ANA).contains("1. Gym");
        assertThat(escribir(WA_LUIS, "conectar " + codigo)).isNull();
    }

    @Test
    void unCodigoVencidoOReemplazadoNoConecta() throws Exception {
        String reemplazado = pedirCodigo(ANA);
        String vencido = pedirCodigo(ANA);
        assertThat(escribir(WA_ANA, "conectar " + reemplazado)).isNull();

        base.update("update whatsapp_codigos set vence_en = now() - interval '1 second'");
        assertThat(escribir(WA_ANA, "conectar " + vencido)).isNull();
        assertThat(contar("whatsapp_conexiones", ANA)).isZero();
    }

    @Test
    void unWhatsappConectadoNoPasaAOtraCuenta() throws Exception {
        conectar(ANA, WA_ANA);
        String codigo = pedirCodigo(LUIS);

        escribir(WA_ANA, "conectar " + codigo);

        assertThat(contar("whatsapp_conexiones", ANA)).isEqualTo(1);
        assertThat(contar("whatsapp_conexiones", LUIS)).isZero();
    }

    @Test
    void laCuentaConectadaNoPideOtroCodigoHastaDesconectar() throws Exception {
        conectar(ANA, WA_ANA);
        assertThat(pedir(ANA).getStatus()).isEqualTo(409);

        assertThat(web.perform(delete("/api/whatsapp/conexion").with(user(ANA)).with(csrf()))
                .andReturn().getResponse().getStatus()).isEqualTo(204);

        assertThat(escribir(WA_ANA, "hola")).isNull();
        assertThat(pedir(ANA).getStatus()).isEqualTo(201);
    }

    @Test
    void laDemoNoPuedeConectarWhatsapp() throws Exception {
        assertThat(web.perform(post("/api/whatsapp/codigo").with(csrf())
                        .with(user("demo").authorities(new org.springframework.security.core.authority
                                .SimpleGrantedAuthority("DEMO"))))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(contar("whatsapp_codigos", "demo")).isZero();
    }

    @Test
    void soloElWebhookFuncionaSinTokenNiSesion() throws Exception {
        assertThat(web.perform(post("/api/whatsapp/codigo").with(user(ANA)))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(web.perform(get("/api/whatsapp/conexion")).andReturn().getResponse().getStatus()).isEqualTo(401);
    }

    // Conversación

    @Test
    void laConversacionDeGymDeLaEspecificacion() throws Exception {
        conectar(ANA, WA_ANA);

        assertThat(escribir(WA_ANA, "hola")).isEqualTo("¿Qué quieres registrar?\n1. Gym");
        assertThat(escribir(WA_ANA, "1")).startsWith("Grupo muscular:\n1. Pierna\n2. Pecho").endsWith("0. Volver");
        assertThat(escribir(WA_ANA, "2")).isEqualTo("""
                Pecho: todavía no hay registros.

                Ejercicio:
                1. Press banca
                2. Press inclinado
                3. Aperturas
                4. Fondos
                5. Crear otro
                0. Volver""");
        assertThat(escribir(WA_ANA, "1")).startsWith("Press banca. Peso de cada serie, en libras");
        assertThat(escribir(WA_ANA, "135 135 140"))
                .startsWith("Guardado: Press banca 135, 135 y 140 lb.")
                .contains("Otro ejercicio de Pecho:\n1. Press banca");

        assertThat(base.queryForList("""
                select concat_ws(' ', ej.nombre, s.peso, s.orden, e.fecha) from series s
                join entrenamientos e on e.id = s.entrenamiento_id
                join ejercicios ej on ej.id = s.ejercicio_id
                join usuarios u on u.id = e.usuario_id where u.nombre_usuario = ? order by s.id""", String.class, ANA))
                .containsExactly("Press banca 135.00 1 " + hoy(), "Press banca 135.00 2 " + hoy(),
                        "Press banca 140.00 3 " + hoy());

        escribir(WA_ANA, "3");
        escribir(WA_ANA, "42,5, 40");
        escribir(WA_ANA, "0");
        assertThat(escribir(WA_ANA, "2")).startsWith("Pecho, última vez (" + Textos.fecha(hoy())
                + "):\nPress banca: 135 135 140\nAperturas: 42.5 40\n\nEjercicio:");
    }

    @Test
    void siUnPesoNoSirveNoSeGuardaNinguno() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        escribir(WA_ANA, "1");

        for (String malo : List.of("135 abc 140", "135 -5", "99999", "135x3", "1.234")) {
            assertThat(escribir(WA_ANA, malo)).as(malo)
                    .startsWith("Escribe solo pesos de 0 o más").contains("Press banca. Peso de cada serie");
        }
        assertThat(pesos(ANA)).isEmpty();
        assertThat(contar("entrenamientos", ANA)).isZero();
    }

    @Test
    void ceroVuelveUnPasoYMenuLlevaAlPrincipio() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        escribir(WA_ANA, "5");
        assertThat(paso(ANA)).isEqualTo("gym.nuevo");

        escribir(WA_ANA, "0");
        assertThat(paso(ANA)).isEqualTo("gym.ejercicio");
        escribir(WA_ANA, "volver");
        assertThat(paso(ANA)).isEqualTo("gym.grupo");
        escribir(WA_ANA, "0");
        assertThat(paso(ANA)).isEqualTo("menu");

        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        assertThat(escribir(WA_ANA, " Menú ")).startsWith("¿Qué quieres registrar?");
    }

    @Test
    void unaOpcionQueNoExisteRepiteLaPregunta() throws Exception {
        conectar(ANA, WA_ANA);
        assertThat(escribir(WA_ANA, "9")).startsWith("Elige un número de la lista.");
        escribir(WA_ANA, "1");
        for (String mala : List.of("7", "pecho", "99999999999")) {
            assertThat(escribir(WA_ANA, mala)).startsWith("Elige un número de la lista.\n\nGrupo muscular:");
        }
    }

    @Test
    void losAudiosYFotosNoCambianElPaso() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        assertThat(escribir(WA_ANA, null)).isEqualTo("Solo entiendo texto.");
        assertThat(paso(ANA)).isEqualTo("gym.grupo");
    }

    @Test
    void despuesDe30MinutosVuelveAlMenuYNoSePuedeDeshacer() throws Exception {
        conectar(ANA, WA_ANA);
        guardarPressBanca(WA_ANA, "135");
        retroceder(29);
        assertThat(escribir(WA_ANA, "1")).startsWith("Press banca. Peso");

        retroceder(31);
        assertThat(escribir(WA_ANA, "135")).startsWith("¿Qué quieres registrar?");
        assertThat(escribir(WA_ANA, "deshacer")).startsWith("No hay nada para deshacer.");
        assertThat(pesos(ANA)).containsExactly("135.00");
    }

    @Test
    void crearUnEjercicioYRegistrarlo() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        escribir(WA_ANA, "5");
        assertThat(escribir(WA_ANA, "Pec  deck")).startsWith("Ejercicio creado.\n\nPec deck. Peso");
        escribir(WA_ANA, "80");
        assertThat(pesos(ANA)).containsExactly("80.00");

        escribir(WA_ANA, "6");
        assertThat(escribir(WA_ANA, "SENTADILLA")).startsWith("Ya lo tenías en Pierna.\n\nSentadilla. Peso");
    }

    // Deshacer

    @Test
    void deshacerBorraSoloLoUltimo() throws Exception {
        conectar(ANA, WA_ANA);
        guardarPressBanca(WA_ANA, "100 105");
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "135 135 140");

        assertThat(escribir(WA_ANA, "Deshacer")).startsWith("Listo, borré lo último que guardaste.");
        assertThat(pesos(ANA)).containsExactly("100.00", "105.00");
        assertThat(escribir(WA_ANA, "deshacer")).startsWith("No hay nada para deshacer.");
        assertThat(pesos(ANA)).containsExactly("100.00", "105.00");
    }

    @Test
    void deshacerNoFallaSiYaSeBorroEnLaWeb() throws Exception {
        conectar(ANA, WA_ANA);
        guardarPressBanca(WA_ANA, "135");
        base.update("delete from series where entrenamiento_id in (select e.id from entrenamientos e "
                + "join usuarios u on u.id = e.usuario_id where u.nombre_usuario = ?)", ANA);

        assertThat(escribir(WA_ANA, "deshacer")).startsWith("Esas series ya no estaban.");
    }

    @Test
    void deshacerUnEjercicioRecienCreadoLoQuitaDeLaLista() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        escribir(WA_ANA, "5");
        escribir(WA_ANA, "Pec deck");

        assertThat(escribir(WA_ANA, "deshacer")).startsWith("Listo, quité el ejercicio que creaste.");
        assertThat(escribir(WA_ANA, "80")).startsWith("Ese ejercicio ya no está en tu lista.")
                .doesNotContain("Pec deck");
        assertThat(pesos(ANA)).isEmpty();
    }

    // Entregas repetidas, tardías y fallos

    @Test
    void elMismoMensajeEntregadoVariasVecesSoloSeGuardaUnaVez() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        escribir(WA_ANA, "1");
        byte[] cuerpo = aviso(WA_ANA, "prueba-repetido", "135 140", Instant.now());
        String firma = FirmaWhatsapp.firmar(cuerpo, "secreto-inventado");

        try (ExecutorService hilos = Executors.newFixedThreadPool(4)) {
            Callable<Integer> entrega = () -> entregar(cuerpo, firma).getStatus();
            for (var futuro : hilos.invokeAll(List.of(entrega, entrega, entrega, entrega))) {
                assertThat(futuro.get()).isEqualTo(200);
            }
        }
        assertThat(pesos(ANA)).containsExactly("135.00", "140.00");
        assertThat(paso(ANA)).isEqualTo("gym.ejercicio");
    }

    /** El servidor pudo estar apagado: vale el día en que se escribió, no el de llegada. */
    @Test
    void unMensajeQueLlegaTardeQuedaEnElDiaEnQueSeEscribio() throws Exception {
        conectar(ANA, WA_ANA);
        // 11:30 p. m. en Colombia, que en UTC ya es el día siguiente.
        LocalDate dia = hoy().minusDays(2);
        Instant noche = dia.atTime(23, 30).atZone(ZoneId.of("America/Bogota")).toInstant();
        base.update("update whatsapp_conexiones set ultimo_mensaje = ? where whatsapp_id = ?",
                java.sql.Timestamp.from(noche), WA_ANA);
        for (String texto : List.of("1", "2", "1", "135")) {
            enviar(WA_ANA, texto, noche);
        }
        assertThat(base.queryForList("select e.fecha from entrenamientos e join usuarios u on u.id = e.usuario_id "
                + "where u.nombre_usuario = ?", LocalDate.class, ANA)).containsExactly(dia);
    }

    @Test
    void siFallaAMitadNoGuardaNadaYLoDice() throws Exception {
        conectar(ANA, WA_ANA);
        escribir(WA_ANA, "1");
        escribir(WA_ANA, "2");
        escribir(WA_ANA, "1");
        doThrow(new IllegalStateException("fallo inventado")).when(serieService)
                .crear(any(), any(), org.mockito.ArgumentMatchers.eq(new java.math.BigDecimal("140")));

        assertThat(escribir(WA_ANA, "135 140")).isEqualTo("No pude guardarlo. Intenta de nuevo.");
        assertThat(pesos(ANA)).isEmpty();
        assertThat(paso(ANA)).isEqualTo("gym.series");

        reset(serieService);
        assertThat(escribir(WA_ANA, "135 140")).startsWith("Guardado");
    }

    @Test
    void losAvisosDeEntregaSeIgnoran() throws Exception {
        byte[] cuerpo = ("{\"entry\":[{\"changes\":[{\"value\":{\"metadata\":{\"phone_number_id\":\"1000\"},"
                + "\"statuses\":[{\"id\":\"x\",\"status\":\"read\"}]}}]}]}").getBytes(StandardCharsets.UTF_8);
        assertThat(entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "secreto-inventado")).getStatus()).isEqualTo(200);
    }

    // Ayudas

    private void guardarPressBanca(String whatsapp, String pesos) throws Exception {
        for (String texto : List.of("1", "2", "1")) {
            escribir(whatsapp, texto);
        }
        assertThat(escribir(whatsapp, pesos)).startsWith("Guardado: Press banca");
    }

    private void conectar(String cuenta, String whatsapp) throws Exception {
        assertThat(escribir(whatsapp, "conectar " + pedirCodigo(cuenta))).startsWith("Listo");
    }

    private String pedirCodigo(String cuenta) throws Exception {
        return json.readTree(pedir(cuenta).getContentAsString()).get("codigo").stringValue();
    }

    private MockHttpServletResponse pedir(String cuenta) throws Exception {
        return web.perform(post("/api/whatsapp/codigo").with(user(cuenta)).with(csrf())).andReturn().getResponse();
    }

    private MockHttpServletResponse verificar(String token) throws Exception {
        return web.perform(get(WEBHOOK).param("hub.mode", "subscribe").param("hub.verify_token", token)
                .param("hub.challenge", "12345")).andReturn().getResponse();
    }

    /** Lo que contesta el bot, o null si no contesta. Con texto null se simula un audio. */
    private String escribir(String whatsapp, String texto) throws Exception {
        return enviar(whatsapp, texto, Instant.now());
    }

    private String enviar(String whatsapp, String texto, Instant cuando) throws Exception {
        reset(enviador);
        byte[] cuerpo = aviso(whatsapp, "prueba-" + ++consecutivo, texto, cuando);
        assertThat(entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "secreto-inventado")).getStatus()).isEqualTo(200);
        ArgumentCaptor<String> respuesta = ArgumentCaptor.forClass(String.class);
        verify(enviador, atLeast(0)).responder(any(), respuesta.capture());
        assertThat(respuesta.getAllValues()).hasSizeLessThanOrEqualTo(1);
        return respuesta.getAllValues().isEmpty() ? null : respuesta.getValue();
    }

    private MockHttpServletResponse entregar(byte[] cuerpo, String firma) throws Exception {
        var peticion = post(WEBHOOK).contentType("application/json").content(cuerpo);
        if (firma != null) {
            peticion.header("X-Hub-Signature-256", firma);
        }
        return web.perform(peticion).andReturn().getResponse();
    }

    private byte[] aviso(String whatsapp, String id, String texto, Instant cuando) {
        Map<String, Object> mensaje = new HashMap<>(Map.of("id", id, "from_user_id", whatsapp,
                "timestamp", String.valueOf(cuando.getEpochSecond()), "type", texto == null ? "audio" : "text"));
        if (texto != null) {
            mensaje.put("text", Map.of("body", texto));
        }
        return json.writeValueAsBytes(Map.of("object", "whatsapp_business_account", "entry", List.of(Map.of(
                "changes", List.of(Map.of("field", "messages", "value", Map.of(
                        "metadata", Map.of("phone_number_id", "1000"), "messages", List.of(mensaje))))))));
    }

    private void retroceder(int minutos) {
        base.update("update whatsapp_conexiones set ultimo_mensaje = now() - make_interval(mins => ?) "
                + "where whatsapp_id = ?", minutos, WA_ANA);
    }

    private String paso(String cuenta) {
        return base.queryForObject("select c.paso from whatsapp_conexiones c join usuarios u on u.id = c.usuario_id "
                + "where u.nombre_usuario = ?", String.class, cuenta);
    }

    private long contar(String tabla, String cuenta) {
        return base.queryForObject("select count(*) from " + tabla + " t join usuarios u on u.id = t.usuario_id "
                + "where u.nombre_usuario = ?", Long.class, cuenta);
    }

    private List<String> pesos(String cuenta) {
        return new ArrayList<>(base.queryForList("select s.peso::text from series s join entrenamientos e "
                + "on e.id = s.entrenamiento_id join usuarios u on u.id = e.usuario_id "
                + "where u.nombre_usuario = ? order by s.id", String.class, cuenta));
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZoneId.of("America/Bogota"));
    }
}

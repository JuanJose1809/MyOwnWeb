package io.github.juanjose1809.webpersonal.whatsapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Reglas de docs/specs/whatsapp.md, entrando por la misma dirección que usa Meta
 * y con la base real. Lo único simulado es el envío de la respuesta.
 */
@ExtendWith(OutputCaptureExtension.class)
class BotWhatsappTest extends ConversacionDePrueba {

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

        assertThat(escribir(WA_ANA, "hola")).isEqualTo("¿Qué quieres registrar?\n1. Gym\n2. Pendientes\n3. Hábitos\n4. Finanzas");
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

    @Test
    void elRegistroDiceDondeSeDetuvoCadaMensajeSinDatosPersonales(CapturedOutput registro) throws Exception {
        byte[] cuerpo = aviso(WA_ANA, "prueba-registro", "texto-privado", Instant.now());
        entregar(cuerpo, null);
        assertThat(registro).contains("llegó sin firma");
        entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "otro-secreto"));
        assertThat(registro).contains("revisa WHATSAPP_APP_SECRET").doesNotContain("Aviso de Meta aceptado");

        escribir(WA_ANA, "texto-privado");
        assertThat(registro).contains("Aviso de Meta aceptado, con 1 mensajes", "el WhatsApp no está conectado");
        escribir(WA_ANA, "conectar ABCDEFGH");
        assertThat(registro).contains("el código no existe, ya se usó o venció");
        String codigo = pedirCodigo(ANA);
        escribir(WA_ANA, "conectar " + codigo);
        assertThat(registro).contains("WhatsApp conectado a una cuenta");

        assertThat(registro).doesNotContain("texto-privado", WA_ANA, "ABCDEFGH", codigo, "secreto-inventado");
    }

    @Test
    void siMetaNoEntregaUnaRespuestaQuedaElNumeroDelError(CapturedOutput registro) throws Exception {
        byte[] cuerpo = ("{\"entry\":[{\"changes\":[{\"value\":{\"metadata\":{\"phone_number_id\":\"1000\"},"
                + "\"statuses\":[{\"status\":\"failed\",\"recipient_id\":\"573000000000\","
                + "\"errors\":[{\"code\":131042,\"title\":\"dato-privado\"}]}]}}]}]}").getBytes(StandardCharsets.UTF_8);

        assertThat(entregar(cuerpo, FirmaWhatsapp.firmar(cuerpo, "secreto-inventado")).getStatus()).isEqualTo(200);
        assertThat(registro).contains("no entregó una respuesta del bot: error 131042")
                .doesNotContain("573000000000", "dato-privado");
    }
}

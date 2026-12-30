package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.PruebaConCuentas;
import io.github.juanjose1809.webpersonal.comun.RenovadorDeDemo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.security.test.context.support.WithMockUser;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

/** Reglas de docs/specs/pendientes.md, por HTTP y con dos cuentas. */
class PendientesTest extends PruebaConCuentas {

    private static final String SIN_FECHA = "/api/pendientes/sin-fecha";
    private static final String CON_FECHA = "/api/pendientes/con-fecha";
    private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

    @Autowired
    private PendienteRepository pendienteRepository;
    @Autowired
    private AjustesPendientesRepository ajustesRepository;
    @Autowired
    private UsuarioActualProvider usuarioActualProvider;
    @Autowired
    private RenovadorDeDemo renovadorDeDemo;

    @Test
    void cadaCuentaEmpiezaConLosEjemplosDeEstudioYPuedeCambiarElTitulo() throws Exception {
        JsonNode inicial = leer(ANA, SIN_FECHA);
        assertThat(inicial.get("tituloEstudio").asString()).isEqualTo("Estudio");
        assertThat(textos(inicial.get("pendientes"), "texto"))
                .containsExactly("Semestre 5", "Hábitos Atómicos", "Claude Code");

        bien(ANA, PUT, SIN_FECHA + "/titulo-estudio", "{\"titulo\":\"  Semestre 6 \"}");
        assertThat(leer(ANA, SIN_FECHA).get("tituloEstudio").asString()).isEqualTo("Semestre 6");
        assertThat(leer(BETO, SIN_FECHA).get("tituloEstudio").asString()).isEqualTo("Estudio");

        bien(ANA, PUT, SIN_FECHA + "/titulo-estudio", "{\"titulo\":\" \"}");
        assertThat(leer(ANA, SIN_FECHA).get("tituloEstudio").asString()).isEqualTo("Estudio");
    }

    @Test
    void alLlegarACeroQuedaBorradoSinDesaparecerYAlSubirDejaDeEstarlo() throws Exception {
        JsonNode item = agregar("INTERES", "{\"texto\":\"Cine\"}");
        assertThat(item.get("numero").asInt()).isEqualTo(1);
        String ruta = SIN_FECHA + "/" + item.get("id").asLong();

        JsonNode enCero = bien(ANA, POST, ruta + "/restar", "");
        assertThat(enCero.get("numero").asInt()).isZero();
        assertThat(enCero.get("borrado").asBoolean()).isTrue();
        assertThat(enCero.get("mesCompletado").asString()).isEqualTo(YearMonth.now(COLOMBIA).toString());
        assertThat(bien(ANA, POST, ruta + "/restar", "").get("numero").asInt()).isZero();
        assertThat(textos(leer(ANA, SIN_FECHA).get("pendientes"), "texto")).contains("Cine");

        JsonNode deNuevo = bien(ANA, POST, ruta + "/sumar", "");
        assertThat(deNuevo.get("numero").asInt()).isEqualTo(1);
        assertThat(deNuevo.get("borrado").asBoolean()).isFalse();
    }

    /** Regla 28: el avance va de 0 a 100, de 10 en 10, y completarlo no tacha el pendiente. */
    @Test
    void elAvanceDeEstudioSubeYBajaDeDiezEnDiezSinSalirseDeCeroACien() throws Exception {
        JsonNode estudio = agregar("ESTUDIO", "{\"texto\":\"Redes\"}");
        assertThat(estudio.get("avance").asInt()).isZero();
        assertThat(estudio.get("numero").isNull()).isTrue();
        String ruta = SIN_FECHA + "/" + estudio.get("id").asLong();

        assertThat(bien(ANA, POST, ruta + "/restar", "").get("avance").asInt()).isZero();
        assertThat(bien(ANA, POST, ruta + "/sumar", "").get("avance").asInt()).isEqualTo(10);
        for (int i = 0; i < 10; i++) {
            bien(ANA, POST, ruta + "/sumar", "");
        }
        JsonNode completo = bien(ANA, PUT, ruta, "{\"texto\":\"Redes 2\"}");
        assertThat(completo.get("avance").asInt()).isEqualTo(100);
        assertThat(completo.get("borrado").asBoolean()).isFalse();
        assertThat(bien(ANA, POST, ruta + "/restar", "").get("avance").asInt()).isEqualTo(90);
        rechaza(BETO, POST, ruta + "/sumar", "", 404, "Pendiente no encontrado.");
        assertThat(agregar("CP", "{\"texto\":\"Llamar\"}").get("avance").isNull()).isTrue();
    }

    /** Regla 9: solo Interés lleva número, y uno guardado de antes en Proyectos ya no se puede cambiar. */
    @Test
    void losProyectosNoLlevanNumero() throws Exception {
        JsonNode proyecto = agregar("PROYECTOS", "{\"texto\":\"Huerta\",\"numero\":4}");
        assertThat(proyecto.get("numero").isNull()).isTrue();
        rechaza(ANA, POST, SIN_FECHA + "/" + proyecto.get("id").asLong() + "/restar", "", 400,
                "Ese pendiente no lleva número.");
    }

    @Test
    void borrarTachaYEliminarQuita() throws Exception {
        String ruta = SIN_FECHA + "/" + agregar("CP", "{\"texto\":\"Llamar\"}").get("id").asLong();

        assertThat(bien(ANA, PUT, ruta + "/borrado", "").get("borrado").asBoolean()).isTrue();
        assertThat(textos(leer(ANA, SIN_FECHA).get("pendientes"), "texto")).contains("Llamar");
        assertThat(bien(ANA, DELETE, ruta + "/borrado", "").get("borrado").asBoolean()).isFalse();

        bien(ANA, DELETE, ruta, "");
        assertThat(textos(leer(ANA, SIN_FECHA).get("pendientes"), "texto")).doesNotContain("Llamar");
    }

    /** Reglas 15 y 16: lo pendiente no queda atado a ningún mes; lo borrado conserva el suyo. */
    @Test
    @WithMockUser(ANA)
    void loBorradoConservaElMesEnQueSeCompletoSegunLaHoraDeColombia() {
        // 1 de enero en UTC, pero todavía 31 de diciembre en Colombia.
        PendienteService enDiciembre = servicioEn("2027-01-01T03:00:00Z");
        PendienteService enFebrero = servicioEn("2027-02-10T12:00:00Z");
        Pendiente hecho = enDiciembre.agregar(ListaPendientes.LP, "Hecho", null, null);
        Pendiente sinHacer = enDiciembre.agregar(ListaPendientes.LP, "Sin hacer", null, null);

        enDiciembre.cambiarBorrado(hecho.getId(), true);
        enFebrero.cambiarBorrado(hecho.getId(), true);

        assertThat(hecho.getMesCompletado()).isEqualTo(YearMonth.of(2026, 12));
        assertThat(sinHacer.getMesCompletado()).isNull();
        enFebrero.cambiarBorrado(sinHacer.getId(), true);
        assertThat(sinHacer.getMesCompletado()).isEqualTo(YearMonth.of(2027, 2));
    }

    @Test
    void lasComprasLlevanPrecioYLosDatosInvalidosSeRechazan() throws Exception {
        assertThat(agregar("COMPRAS", "{\"texto\":\"Morral\",\"precio\":120000.5}").get("precio").asDouble())
                .isEqualTo(120000.5);

        String compras = SIN_FECHA + "/listas/COMPRAS";
        rechaza(ANA, POST, compras, "{\"texto\":\"Morral\"}", 400, "El precio no puede quedar en blanco.");
        rechaza(ANA, POST, compras, "{\"texto\":\"Morral\",\"precio\":-1}", 400, "El precio debe ser 0 o mayor.");
        rechaza(ANA, POST, compras, "{\"texto\":\"Morral\",\"precio\":1e15}", 400, "El precio es demasiado grande.");
        rechaza(ANA, POST, SIN_FECHA + "/listas/CP", "{\"texto\":\"  \"}", 400, "El texto no puede quedar en blanco.");
        rechaza(ANA, POST, SIN_FECHA + "/listas/CP", "{\"texto\":\"" + "a".repeat(501) + "\"}", 400,
                "El texto no puede pasar de 500 caracteres.");
        String sinNumero = SIN_FECHA + "/" + agregar("CP", "{\"texto\":\"Llamar\"}").get("id").asLong() + "/sumar";
        rechaza(ANA, POST, sinNumero, "", 400, "Ese pendiente no lleva número.");
    }

    @Test
    void elDiaSeOrdenaPorUrgenciaYLuegoPorLlegada() throws Exception {
        agendar("2027-03-05", "Tres", 3);
        agendar("2027-03-05", "Diez", 10);
        agendar("2027-03-05", "Ocho", 8);
        agendar("2027-03-05", "Otro ocho", 8);
        agendar("2027-04-01", "Otro mes", 9);

        assertThat(textos(leer(ANA, CON_FECHA + "?desde=2027-03-01&hasta=2027-03-31"), "concepto"))
                .containsExactly("Diez", "Ocho", "Otro ocho", "Tres");
        assertThat(leer(ANA, CON_FECHA).size()).isEqualTo(5);
    }

    @Test
    void unPendienteConFechaSeTachaSeDestachaYSeElimina() throws Exception {
        String ruta = CON_FECHA + "/" + agendar("2027-03-05", "Pagar", 5).get("id").asLong();

        assertThat(bien(ANA, PUT, ruta + "/borrado", "").get("borrado").asBoolean()).isTrue();
        assertThat(bien(ANA, DELETE, ruta + "/borrado", "").get("borrado").asBoolean()).isFalse();
        bien(ANA, DELETE, ruta, "");
        assertThat(leer(ANA, CON_FECHA).isEmpty()).isTrue();
    }

    @Test
    void conFechaPideFechaConceptoYUrgenciaDel1Al10() throws Exception {
        rechaza(ANA, POST, CON_FECHA, "{\"concepto\":\"X\",\"urgencia\":5}", 400, "Escribe una fecha válida.");
        rechaza(ANA, POST, CON_FECHA, "{\"fecha\":\"2027-03-05\",\"urgencia\":5}", 400,
                "El concepto no puede quedar en blanco.");
        for (String urgencia : new String[]{"0", "11", "null"}) {
            rechaza(ANA, POST, CON_FECHA,
                    "{\"fecha\":\"2027-03-05\",\"concepto\":\"X\",\"urgencia\":" + urgencia + "}", 400,
                    "La urgencia va del 1 al 10.");
        }
    }

    /** Regla 27. */
    @Test
    void modificarCambiaLosDatosSinTocarElTachadoNiElNumero() throws Exception {
        String compra = SIN_FECHA + "/" + agregar("COMPRAS", "{\"texto\":\"Morral\",\"precio\":100}").get("id").asLong();
        bien(ANA, PUT, compra + "/borrado", "");
        JsonNode editada = bien(ANA, PUT, compra, "{\"texto\":\" Morral azul \",\"precio\":150.5}");
        assertThat(editada.get("texto").asString()).isEqualTo("Morral azul");
        assertThat(editada.get("precio").asDouble()).isEqualTo(150.5);
        assertThat(editada.get("borrado").asBoolean()).isTrue();

        String cine = SIN_FECHA + "/" + agregar("INTERES", "{\"texto\":\"Cine\",\"numero\":3}").get("id").asLong();
        JsonNode teatro = bien(ANA, PUT, cine, "{\"texto\":\"Teatro\",\"precio\":9}");
        assertThat(teatro.get("numero").asInt()).isEqualTo(3);
        assertThat(teatro.get("precio").isNull()).isTrue();

        String pago = CON_FECHA + "/" + agendar("2027-03-05", "Pagar", 5).get("id").asLong();
        JsonNode pagada = bien(ANA, PUT, pago, "{\"concepto\":\"Pagar luz\",\"urgencia\":9}");
        assertThat(pagada.get("concepto").asString()).isEqualTo("Pagar luz");
        assertThat(pagada.get("urgencia").asInt()).isEqualTo(9);
        assertThat(pagada.get("fecha").asString()).isEqualTo("2027-03-05");

        rechaza(ANA, PUT, compra, "{\"texto\":\"Morral\"}", 400, "El precio no puede quedar en blanco.");
        rechaza(ANA, PUT, cine, "{\"texto\":\" \"}", 400, "El texto no puede quedar en blanco.");
        rechaza(ANA, PUT, pago, "{\"concepto\":\"Pagar\",\"urgencia\":11}", 400, "La urgencia va del 1 al 10.");
    }

    @Test
    void loDeOtraCuentaNoSeVeNiSeToca() throws Exception {
        String suelto = SIN_FECHA + "/" + agregar("INTERES", "{\"texto\":\"De Ana\",\"numero\":3}").get("id").asLong();
        String agendado = CON_FECHA + "/" + agendar("2027-03-05", "De Ana", 5).get("id").asLong();

        assertThat(textos(leer(BETO, SIN_FECHA).get("pendientes"), "texto")).doesNotContain("De Ana");
        assertThat(leer(BETO, CON_FECHA).isEmpty()).isTrue();
        String mensaje = "Pendiente no encontrado.";
        for (String ruta : List.of(suelto, agendado)) {
            rechaza(BETO, PUT, ruta + "/borrado", "", 404, mensaje);
            rechaza(BETO, DELETE, ruta + "/borrado", "", 404, mensaje);
            rechaza(BETO, DELETE, ruta, "", 404, mensaje);
        }
        rechaza(BETO, PUT, suelto, "{\"texto\":\"X\"}", 404, mensaje);
        rechaza(BETO, PUT, agendado, "{\"concepto\":\"X\",\"urgencia\":1}", 404, mensaje);
        rechaza(BETO, POST, suelto + "/sumar", "", 404, mensaje);
        rechaza(BETO, POST, suelto + "/restar", "", 404, mensaje);

        assertThat(leer(ANA, CON_FECHA).get(0).get("borrado").asBoolean()).isFalse();
    }

    @Test
    void laDemoTieneDatosPropiosYSoloLee() throws Exception {
        agendar("2027-03-05", "De Ana", 5);

        renovadorDeDemo.renovar();
        renovadorDeDemo.renovar(); // no los duplica

        assertThat(laDemoSoloLee(CON_FECHA).size()).isEqualTo(5);
        assertThat(laDemoSoloLee(SIN_FECHA).get("pendientes").size()).isEqualTo(14);
        assertThat(leer(ANA, CON_FECHA).size()).isEqualTo(1);
    }

    private JsonNode agregar(String lista, String cuerpo) throws Exception {
        return bien(ANA, HttpMethod.POST, SIN_FECHA + "/listas/" + lista, cuerpo);
    }

    private JsonNode agendar(String fecha, String concepto, int urgencia) throws Exception {
        return bien(ANA, POST, CON_FECHA, "{\"fecha\":\"" + fecha + "\",\"concepto\":\"" + concepto
                + "\",\"urgencia\":" + urgencia + "}");
    }

    private PendienteService servicioEn(String instante) {
        return new PendienteService(pendienteRepository, ajustesRepository, usuarioActualProvider,
                Clock.fixed(Instant.parse(instante), COLOMBIA));
    }

    private static List<String> textos(JsonNode lista, String campo) {
        List<String> textos = new ArrayList<>();
        lista.forEach(nodo -> textos.add(nodo.get(campo).asString()));
        return textos;
    }
}

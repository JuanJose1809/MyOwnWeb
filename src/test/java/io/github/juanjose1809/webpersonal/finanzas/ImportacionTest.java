package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.comun.PruebaConCuentas;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;

/** "Importar extractos" de docs/specs/finanzas.md, por HTTP. Los extractos son inventados. */
class ImportacionTest extends PruebaConCuentas {

    private static final String RUTA = "/api/finanzas";
    private static final String EXTRACTO = """
            Extracto de ejemplo
            Fecha;Oficina;Descripción;Valor
            01/12/2026;Centro;Pasaje;-3.000
            01/12/2026;Centro;Pasaje;-3.000
            05/12/2026;Centro;Pago inventado;500.000,00
            31/02/2026;Centro;Fecha mala;-1.000
            06/12/2026;Centro;Valor malo;mil
            07/12/2026;Centro;En cero;0
            """;
    private static final Map<String, Object> COLUMNAS =
            Map.of("fecha", 0, "concepto", 2, "valor", 3, "positivoEntra", true);

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private ObjectMapper json;

    @Test
    void muestraLasColumnasConUnEjemplo() throws Exception {
        JsonNode columnas = bien(ANA, POST, RUTA + "/importacion/columnas",
                json.writeValueAsString(Map.of("contenido", EXTRACTO)));

        assertThat(columnas.size()).isEqualTo(4);
        assertThat(columnas.get(2).get("nombre").asString()).isEqualTo("Descripción");
        assertThat(columnas.get(2).get("ejemplo").asString()).isEqualTo("Pasaje");
    }

    @Test
    void revisarNoGuardaNadaYDiceQueFilasNoSeLeyeron() throws Exception {
        long fondo = crearFondo("CUENTA", 100000);

        JsonNode revision = revisar(fondo, EXTRACTO, COLUMNAS);

        assertThat(textos(revision.get("movimientos"), "concepto"))
                .containsExactly("Pasaje", "Pasaje", "Pago inventado");
        assertThat(textos(revision.get("movimientos"), "direccion")).containsExactly("SALE", "SALE", "ENTRA");
        assertThat(revision.get("movimientos").get(2).get("monto").asDouble()).isEqualTo(500000);
        assertThat(textos(revision.get("ilegibles"), "linea")).containsExactly("1", "6", "7", "8");
        assertThat(textos(revision.get("ilegibles"), "motivo")).containsExactly("No se reconoce la fecha.",
                "No se reconoce la fecha.", "No se reconoce el valor.", "El valor es cero.");
        assertThat(fondo(fondo).get("movimientos").isEmpty()).isTrue();
        assertThat(fondo(fondo).get("saldo").asDouble()).isEqualTo(100000);
    }

    @Test
    void sinTitulosLaPrimeraFilaTambienCuenta() throws Exception {
        JsonNode revision = revisar(crearFondo("CUENTA", 0), "01/12/2026;Centro;Uno;-1\n02/12/2026;Centro;Dos;-2",
                COLUMNAS);

        assertThat(textos(revision.get("movimientos"), "concepto")).containsExactly("Uno", "Dos");
    }

    @Test
    void siLaFechaNoTraeAnioLoDiceEnVezDeInventarlo() throws Exception {
        JsonNode revision = revisar(crearFondo("CUENTA", 0), "Fecha;x;Descripción;Valor\n5/12;x;Bus;-1", COLUMNAS);

        assertThat(revision.get("movimientos").isEmpty()).isTrue();
        assertThat(textos(revision.get("ilegibles"), "motivo")).containsExactly("La fecha no trae el año.");
    }

    @Test
    void siElFondoTieneUnoDeDosIgualesSoloUnoEsRepetido() throws Exception {
        long fondo = crearFondo("CUENTA", 0);
        mover(fondo, "2026-12-01", "Bus anotado a mano", 3000, "SALE");
        mover(fondo, "2026-12-05", "Salida, no entrada", 500000, "SALE");

        assertThat(textos(revisar(fondo, EXTRACTO, COLUMNAS).get("movimientos"), "estado"))
                .containsExactly("REPETIDO", "NUEVO", "NUEVO");
    }

    @Test
    void unoODosDiasDeDiferenciaEsParecidoYTresEsNuevo() throws Exception {
        long fondo = crearFondo("CUENTA", 0);
        mover(fondo, "2026-12-07", "Pago", 500000, "ENTRA");
        assertThat(textos(revisar(fondo, EXTRACTO, COLUMNAS).get("movimientos"), "estado"))
                .containsExactly("NUEVO", "NUEVO", "PARECIDO");

        long otro = crearFondo("CUENTA", 0);
        mover(otro, "2026-12-08", "Pago", 500000, "ENTRA");
        assertThat(textos(revisar(otro, EXTRACTO, COLUMNAS).get("movimientos"), "estado"))
                .containsExactly("NUEVO", "NUEVO", "NUEVO");
    }

    @Test
    void unParecidoNoLeQuitaLaParejaAUnRepetido() throws Exception {
        long fondo = crearFondo("CUENTA", 0);
        mover(fondo, "2026-12-02", "Café", 5000, "SALE");

        JsonNode revision = revisar(fondo, "01/12/2026;x;Café;-5000\n02/12/2026;x;Café;-5000", COLUMNAS);

        assertThat(textos(revision.get("movimientos"), "estado")).containsExactly("NUEVO", "REPETIDO");
    }

    @Test
    void enUnaTarjetaLosPositivosPuedenSerCompras() throws Exception {
        long tarjeta = crearFondo("GASTOS", 0);
        String extracto = "01/12/2026;x;Compra;90000\n02/12/2026;x;Abono;-50000";

        assertThat(textos(revisar(tarjeta, extracto, COLUMNAS).get("movimientos"), "direccion"))
                .containsExactly("ENTRA", "SALE");
        assertThat(textos(revisar(tarjeta, extracto, Map.of("fecha", 0, "concepto", 2, "valor", 3,
                "positivoEntra", false)).get("movimientos"), "direccion")).containsExactly("SALE", "ENTRA");
    }

    @Test
    void alGuardarElSaldoQuedaComoElDelBanco() throws Exception {
        long fondo = crearFondo("CUENTA", 700000);
        mover(fondo, "2026-12-10", "Mercado", 100000, "SALE");

        guardar(fondo, List.of(nuevo("2026-11-01", "Anterior al fondo", 500000, "ENTRA"),
                nuevo("2026-12-12", "Bus", 3000, "SALE")), 597000);

        assertThat(fondo(fondo).get("saldo").asDouble()).isEqualTo(597000);
        assertThat(textos(fondo(fondo).get("movimientos"), "concepto"))
                .containsExactly("Bus", "Mercado", "Anterior al fondo");

        // Con el mismo archivo otra vez, todo sale repetido.
        assertThat(textos(revisar(fondo, "01/11/2026;x;PAGO;500000\n12/12/2026;x;BUS;-3000", COLUMNAS)
                .get("movimientos"), "estado")).containsExactly("REPETIDO", "REPETIDO");
    }

    @Test
    void siUnMovimientoEstaMalNoSeGuardaNinguno() throws Exception {
        long fondo = crearFondo("CUENTA", 1000);
        entityManager.flush();

        rechaza(ANA, POST, ruta(fondo), cuerpo(List.of(nuevo("2026-12-01", "Bien", 1, "SALE"),
                nuevo("2026-12-01", "Mal", 0, "SALE")), 5), 400, "El monto debe ser mayor que cero.");
        entityManager.clear(); // lo que la petición rechazada dejó en memoria no se guardó

        assertThat(fondo(fondo).get("movimientos").isEmpty()).isTrue();
        assertThat(fondo(fondo).get("saldo").asDouble()).isEqualTo(1000);
    }

    @Test
    void losDatosInvalidosSeRechazan() throws Exception {
        long fondo = crearFondo("CUENTA", 0);
        String columnas = RUTA + "/importacion/columnas";
        String revision = ruta(fondo) + "/revision";

        rechaza(ANA, POST, columnas, "{}", 400, "El archivo está vacío.");
        rechaza(ANA, POST, columnas, json.writeValueAsString(Map.of("contenido", "hola\nmundo")), 400,
                "El archivo no parece un CSV con fecha, descripción y valor.");
        rechaza(ANA, POST, columnas, json.writeValueAsString(Map.of("contenido", "a;b;c\n".repeat(200000))), 400,
                "El archivo no puede pasar de 1 MB.");
        rechaza(ANA, POST, revision, json.writeValueAsString(Map.of("contenido", EXTRACTO)), 400,
                "Elige las columnas de fecha, descripción y valor.");
        rechaza(ANA, POST, revision, json.writeValueAsString(Map.of("contenido", EXTRACTO, "columnas",
                        Map.of("fecha", 0, "concepto", 2, "valor", 9, "positivoEntra", true))), 400,
                "Elige las columnas de fecha, descripción y valor.");
        rechaza(ANA, POST, revision, json.writeValueAsString(Map.of("contenido", EXTRACTO, "columnas",
                        Map.of("fecha", 0, "concepto", 0, "valor", 3, "positivoEntra", true))), 400,
                "La fecha, la descripción y el valor son columnas distintas.");
        rechaza(ANA, POST, revision, json.writeValueAsString(Map.of("contenido",
                        "01/12/2026;x;Bus;-1\n".repeat(1001), "columnas", COLUMNAS)), 400,
                "Importa máximo 1.000 movimientos a la vez.");
        rechaza(ANA, POST, ruta(fondo), cuerpo(List.of(), 5), 400, "Marca al menos un movimiento.");
        rechaza(ANA, POST, ruta(fondo), "{\"movimientos\":[]}", 400,
                "El saldo del banco no puede quedar en blanco.");
    }

    @Test
    void nadieImportaEnElFondoDeOtraCuenta() throws Exception {
        long fondo = crearFondo("CUENTA", 1000);

        rechaza(BETO, POST, ruta(fondo) + "/revision", json.writeValueAsString(
                Map.of("contenido", EXTRACTO, "columnas", COLUMNAS)), 404, "Fondo no encontrado.");
        rechaza(BETO, POST, ruta(fondo), cuerpo(List.of(nuevo("2026-12-01", "X", 1, "SALE")), 5), 404,
                "Fondo no encontrado.");
        assertThat(fondo(fondo).get("saldo").asDouble()).isEqualTo(1000);
    }

    private static String ruta(long fondo) {
        return RUTA + "/fondos/" + fondo + "/importacion";
    }

    private JsonNode revisar(long fondo, String contenido, Map<String, Object> columnas) throws Exception {
        limpiarMemoria();
        return bien(ANA, POST, ruta(fondo) + "/revision",
                json.writeValueAsString(Map.of("contenido", contenido, "columnas", columnas)));
    }

    private void guardar(long fondo, List<Map<String, Object>> movimientos, long saldo) throws Exception {
        bien(ANA, POST, ruta(fondo), cuerpo(movimientos, saldo));
    }

    private String cuerpo(List<Map<String, Object>> movimientos, long saldo) {
        return json.writeValueAsString(Map.of("movimientos", movimientos, "saldoBanco", saldo));
    }

    private static Map<String, Object> nuevo(String fecha, String concepto, long monto, String direccion) {
        return Map.of("fecha", fecha, "concepto", concepto, "monto", monto, "direccion", direccion);
    }

    private long crearFondo(String tipo, long cantidad) throws Exception {
        return bien(ANA, POST, RUTA + "/fondos", "{\"tipo\":\"" + tipo + "\",\"nombre\":\"Fondo\",\"cantidad\":"
                + cantidad + "}").get("id").asLong();
    }

    private void mover(long fondo, String fecha, String concepto, long monto, String direccion) throws Exception {
        bien(ANA, POST, RUTA + "/fondos/" + fondo + "/movimientos",
                json.writeValueAsString(nuevo(fecha, concepto, monto, direccion)));
    }

    /** El fondo como quedó en la base. */
    private JsonNode fondo(long id) throws Exception {
        limpiarMemoria();
        return StreamSupport.stream(leer(ANA, RUTA).get("fondos").spliterator(), false)
                .filter(fondo -> fondo.get("id").asLong() == id).findFirst().orElseThrow();
    }

    private void limpiarMemoria() {
        entityManager.flush();
        entityManager.clear();
    }

    private static List<String> textos(JsonNode lista, String campo) {
        return StreamSupport.stream(lista.spliterator(), false).map(nodo -> nodo.get(campo).asString()).toList();
    }
}

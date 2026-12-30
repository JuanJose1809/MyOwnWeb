package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.comun.PruebaConCuentas;
import io.github.juanjose1809.webpersonal.comun.RenovadorDeDemo;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;


import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

/** Reglas de docs/specs/finanzas.md, por HTTP y con dos cuentas. */
class FinanzasTest extends PruebaConCuentas {

    private static final String RUTA = "/api/finanzas";

    @Autowired
    private RenovadorDeDemo renovadorDeDemo;
    @Autowired
    private EntityManager entityManager;

    @Test
    void elCalculoActualSonLosFondosMenosLosGastos() throws Exception {
        crearFondo("CUENTA", 1200000);
        crearFondo("AHORRO", 800000);
        crearFondo("INVERSIONES", 2000000);
        crearFondo("GASTOS", 450000);

        JsonNode situacion = situacion();
        assertThat(situacion.get("calculoActual").asDouble()).isEqualTo(3550000);
        assertThat(situacion.get("calculoTotal").asDouble()).isEqualTo(3550000);
    }

    @Test
    void losMovimientosActualizanElSaldoYAlEliminarlosVuelveAtras() throws Exception {
        long fondo = crearFondo("CUENTA", 1200000);
        mover(fondo, "2026-11-20", 500000, "ENTRA");
        long salida = mover(fondo, "2026-12-05", 200000, "SALE");

        JsonNode visto = situacion().get("fondos").get(0);
        assertThat(visto.get("saldo").asDouble()).isEqualTo(1500000);
        assertThat(visto.get("movimientos").get(0).get("fecha").asString()).isEqualTo("2026-12-05");

        bien(ANA, DELETE, RUTA + "/movimientos/" + salida, "");
        assertThat(situacion().get("fondos").get(0).get("saldo").asDouble()).isEqualTo(1700000);
        assertThat(situacion().get("fondos").get(0).get("movimientos").size()).isEqualTo(1);
    }

    @Test
    void enUnFondoDeGastosLoQueEntraAumentaLoQueSeDebe() throws Exception {
        long tarjeta = crearFondo("GASTOS", 300000);
        mover(tarjeta, "2026-12-01", 90000, "ENTRA");
        assertThat(situacion().get("calculoActual").asDouble()).isEqualTo(-390000);

        mover(tarjeta, "2026-12-02", 390000, "SALE");
        assertThat(situacion().get("calculoActual").asDouble()).isZero();
    }

    @Test
    void siMeIncluyoSeDivideEntreTodosPeroSoloSeCobraLaParteDeLosDemas() throws Exception {
        crearFondo("CUENTA", 100000);
        JsonNode deuda = crearDeuda(120000, true, "\"Camila\",\"Andrés\",\"Lucía\"");
        assertThat(deuda.get("participantes").asInt()).isEqualTo(4);
        assertThat(deuda.get("porPersona").asDouble()).isEqualTo(30000);
        assertThat(deuda.get("porCobrar").asDouble()).isEqualTo(90000);
        assertThat(deuda.get("miParte").asDouble()).isEqualTo(30000);
        assertThat(situacion().get("calculoTotal").asDouble()).isEqualTo(190000);

        String camila = RUTA + "/personas/" + deuda.get("personas").get(0).get("id").asLong() + "/pagado";
        assertThat(bien(ANA, PUT, camila, "").get("porCobrar").asDouble()).isEqualTo(60000);
        JsonNode conPago = situacion();
        assertThat(conPago.get("calculoTotal").asDouble()).isEqualTo(160000);
        // Pagar no mueve plata a ningún fondo.
        assertThat(conPago.get("calculoActual").asDouble()).isEqualTo(100000);
        assertThat(bien(ANA, DELETE, camila, "").get("porCobrar").asDouble()).isEqualTo(90000);
    }

    @Test
    void sumarYRestarCambiaLoQueDebeCadaPersonaSinMoverFondos() throws Exception {
        crearFondo("CUENTA", 100000);
        JsonNode deuda = crearDeuda(120000, true, "\"Camila\",\"Andrés\",\"Lucía\"");

        ajustar(deuda, 0, "RESTAR", "10000");
        JsonNode ajustada = ajustar(deuda, 1, "SUMAR", "5000");
        assertThat(debe(ajustada, 0)).isEqualTo(20000);
        assertThat(debe(ajustada, 1)).isEqualTo(35000);
        assertThat(debe(ajustada, 2)).isEqualTo(30000);
        assertThat(ajustada.get("porCobrar").asDouble()).isEqualTo(85000);
        assertThat(ajustada.get("miParte").asDouble()).isEqualTo(30000);
        assertThat(ajustada.get("montoTotal").asDouble()).isEqualTo(120000);

        JsonNode situacion = situacion();
        assertThat(debe(situacion.get("deudas").get(0), 0)).isEqualTo(20000);
        assertThat(situacion.get("calculoActual").asDouble()).isEqualTo(100000);
        assertThat(situacion.get("calculoTotal").asDouble()).isEqualTo(185000);

        // Quien paga sale completo de lo que falta, con su ajuste.
        bien(ANA, PUT, persona(deuda, 1) + "/pagado", "");
        assertThat(situacion().get("deudas").get(0).get("porCobrar").asDouble()).isEqualTo(50000);
    }

    @Test
    void restarTodoLaDejaPagadaYNoSePuedeRestarDeMas() throws Exception {
        JsonNode deuda = crearDeuda(30000, false, "\"Camila\"");
        String ajustes = persona(deuda, 0) + "/ajustes";

        rechazaSinCambiar(POST, ajustes, ajuste("RESTAR", "30001"), 400, "No puedes restar más de lo que debe.");
        assertThat(situacion().get("deudas").get(0).get("porCobrar").asDouble()).isEqualTo(30000);

        JsonNode saldada = ajustar(deuda, 0, "RESTAR", "30000");
        assertThat(saldada.get("personas").get(0).get("pagado").asBoolean()).isTrue();
        assertThat(saldada.get("porCobrar").asDouble()).isZero();
        rechaza(ANA, POST, ajustes, ajuste("SUMAR", "1000"), 400,
                "Ya está marcada como pagada. Quita la marca para cambiarla.");

        bien(ANA, DELETE, persona(deuda, 0) + "/pagado", "");
        assertThat(ajustar(deuda, 0, "SUMAR", "1000").get("porCobrar").asDouble()).isEqualTo(1000);
    }

    /** La página muestra pesos enteros: escribir lo que se ve tiene que saldar la deuda. */
    @Test
    void losCentavosDelRepartoNoImpidenSaldar() throws Exception {
        JsonNode haciaAbajo = crearDeuda(100000, false, "\"A\",\"B\",\"C\""); // 33.333,33 cada una
        JsonNode haciaArriba = crearDeuda(200000, false, "\"A\",\"B\",\"C\""); // 66.666,67 cada una

        JsonNode abajo = ajustar(haciaAbajo, 0, "RESTAR", "33333");
        JsonNode arriba = ajustar(haciaArriba, 0, "RESTAR", "66667");
        for (JsonNode saldada : new JsonNode[]{abajo, arriba}) {
            assertThat(saldada.get("personas").get(0).get("pagado").asBoolean()).isTrue();
            assertThat(debe(saldada, 0)).isZero();
        }
        assertThat(arriba.get("porCobrar").asDouble()).isEqualTo(133333.33);
    }

    @Test
    void losAumentosYAbonosSeGuardanSeEditanYSeEliminan() throws Exception {
        JsonNode deuda = crearDeuda(30000, false, "\"Camila\"");
        bien(ANA, POST, persona(deuda, 0) + "/ajustes", "{\"operacion\":\"SUMAR\",\"monto\":20000,"
                + "\"fecha\":\"2026-12-28\",\"concepto\":\" Mercado \",\"fechaPago\":\"2027-01-15\"}");
        bien(ANA, POST, persona(deuda, 0) + "/ajustes", "{\"operacion\":\"RESTAR\",\"monto\":10000,"
                + "\"fecha\":\"2026-12-29\",\"concepto\":\"\",\"fechaPago\":\"2027-01-15\"}");

        JsonNode vista = situacion().get("deudas").get(0);
        assertThat(vista.get("fechaPago").asString()).isEqualTo("2027-01-15");
        JsonNode ajustes = vista.get("personas").get(0).get("ajustes");
        assertThat(ajustes.size()).isEqualTo(2);
        assertThat(ajustes.get(0).get("concepto").asString()).isEqualTo("Abono");
        assertThat(ajustes.get(1).get("concepto").asString()).isEqualTo("Mercado");
        assertThat(ajustes.get(1).get("fecha").asString()).isEqualTo("2026-12-28");
        assertThat(debe(vista, 0)).isEqualTo(40000);

        String abono = RUTA + "/ajustes/" + ajustes.get(0).get("id").asLong();
        String aumento = RUTA + "/ajustes/" + ajustes.get(1).get("id").asLong();
        bien(ANA, PUT, abono, "{\"monto\":15000,\"fecha\":\"2026-12-20\",\"concepto\":\"Nequi\"}");
        vista = situacion().get("deudas").get(0);
        assertThat(debe(vista, 0)).isEqualTo(35000);
        assertThat(vista.get("fechaPago").asString()).isEqualTo("2027-01-15"); // editar un movimiento no la toca
        assertThat(vista.get("personas").get(0).get("ajustes").get(1).get("concepto").asString()).isEqualTo("Nequi");

        rechazaSinCambiar(PUT, abono, ajuste("RESTAR", "50001"), 400, "No puedes restar más de lo que debe.");
        bien(ANA, PUT, abono, ajuste("RESTAR", "45000"));
        rechazaSinCambiar(DELETE, aumento, "", 400, "Con ese cambio, Camila quedaría debiendo menos de cero.");
        bien(ANA, DELETE, abono, "");
        assertThat(debe(situacion().get("deudas").get(0), 0)).isEqualTo(50000);
    }

    @Test
    void corregirElAbonoQueSaldoLaDeudaLaVuelveACobrar() throws Exception {
        JsonNode deuda = crearDeuda(30000, false, "\"Camila\"");
        JsonNode saldada = ajustar(deuda, 0, "RESTAR", "30000");
        String abono = RUTA + "/ajustes/" + saldada.get("personas").get(0).get("ajustes").get(0).get("id").asLong();

        assertThat(bien(ANA, PUT, abono, ajuste("RESTAR", "20000")).get("porCobrar").asDouble()).isEqualTo(10000);
        assertThat(bien(ANA, PUT, abono, ajuste("RESTAR", "30000")).get("porCobrar").asDouble()).isZero();
        assertThat(bien(ANA, DELETE, abono, "").get("porCobrar").asDouble()).isEqualTo(30000);

        // La marca puesta a mano no se quita al corregir un movimiento.
        JsonNode aumentada = ajustar(deuda, 0, "SUMAR", "5000");
        bien(ANA, PUT, persona(deuda, 0) + "/pagado", "");
        String aumento = RUTA + "/ajustes/" + aumentada.get("personas").get(0).get("ajustes").get(0).get("id").asLong();
        assertThat(bien(ANA, PUT, aumento, ajuste("SUMAR", "9000")).get("porCobrar").asDouble()).isZero();
    }

    @Test
    void editarUnaDeudaRecalculaYConservaLosMovimientos() throws Exception {
        JsonNode deuda = crearDeuda(60000, false, "\"Camila\",\"Andrés\"");
        ajustar(deuda, 0, "RESTAR", "20000");
        String ruta = RUTA + "/deudas/" + deuda.get("id").asLong();
        String nombres = "{\"id\":" + deuda.get("personas").get(1).get("id").asLong() + ",\"nombre\":\"Andrea\"}";

        bien(ANA, PUT, ruta, editarDeuda(90000, true, "\"2027-02-01\"", nombres));
        JsonNode vista = situacion().get("deudas").get(0);
        assertThat(vista.get("fecha").asString()).isEqualTo("2026-12-15");
        assertThat(vista.get("fechaPago").asString()).isEqualTo("2027-02-01");
        assertThat(vista.get("personas").get(0).get("nombre").asString()).isEqualTo("Camila");
        assertThat(vista.get("personas").get(1).get("nombre").asString()).isEqualTo("Andrea");
        assertThat(debe(vista, 0)).isEqualTo(10000);
        assertThat(debe(vista, 1)).isEqualTo(30000);
        assertThat(vista.get("porCobrar").asDouble()).isEqualTo(40000);

        rechazaSinCambiar(PUT, ruta, editarDeuda(30000, false, "null", ""), 400,
                "Con ese cambio, Camila quedaría debiendo menos de cero.");
        rechazaSinCambiar(PUT, ruta, editarDeuda(0, false, "null", ""), 400, "La cantidad debe ser mayor que cero.");
        bien(ANA, PUT, ruta, editarDeuda(90000, true, "null", ""));
        assertThat(situacion().get("deudas").get(0).get("fechaPago").isNull()).isTrue();
    }

    @Test
    void siNoMeIncluyoSeCobraTodoSinPerderCentavos() throws Exception {
        JsonNode deuda = crearDeuda(100, false, "\"Camila\",\"Andrés\",\"Lucía\"");

        assertThat(deuda.get("porPersona").asDouble()).isEqualTo(33.33);
        assertThat(deuda.get("porCobrar").asDouble()).isEqualTo(100);
        assertThat(deuda.get("miParte").asDouble()).isZero();
    }

    @Test
    void seEliminanFondosYDeudasConLoQueTienenDentro() throws Exception {
        long fondo = crearFondo("CUENTA", 1000);
        mover(fondo, "2026-12-01", 50, "ENTRA");
        long deuda = crearDeuda(100, true, "\"Camila\"").get("id").asLong();

        bien(ANA, DELETE, RUTA + "/fondos/" + fondo, "");
        bien(ANA, DELETE, RUTA + "/deudas/" + deuda, "");

        assertThat(situacion().get("fondos").isEmpty()).isTrue();
        assertThat(situacion().get("deudas").isEmpty()).isTrue();
    }

    @Test
    void losDatosInvalidosSeRechazan() throws Exception {
        String movimientos = RUTA + "/fondos/" + crearFondo("CUENTA", 0) + "/movimientos";
        String deudas = RUTA + "/deudas";

        rechaza(ANA, POST, RUTA + "/fondos", "{\"nombre\":\"X\",\"cantidad\":1}", 400, "Elige el tipo de fondo.");
        rechaza(ANA, POST, RUTA + "/fondos", "{\"tipo\":\"CUENTA\",\"nombre\":\" \",\"cantidad\":1}", 400,
                "El nombre no puede quedar en blanco.");
        rechaza(ANA, POST, RUTA + "/fondos", "{\"tipo\":\"CUENTA\",\"nombre\":\"X\"}", 400,
                "La cantidad no puede quedar en blanco.");
        for (String monto : new String[]{"0", "-5", "0.001"}) {
            rechaza(ANA, POST, movimientos, "{\"fecha\":\"2026-12-01\",\"concepto\":\"X\",\"direccion\":\"SALE\","
                    + "\"monto\":" + monto + "}", 400, "El monto debe ser mayor que cero.");
        }
        rechaza(ANA, POST, movimientos, "{\"fecha\":\"2026-12-01\",\"concepto\":\"X\",\"monto\":1}", 400,
                "Elige si el dinero entra o sale.");
        rechaza(ANA, POST, movimientos, "{\"concepto\":\"X\",\"monto\":1,\"direccion\":\"SALE\"}", 400,
                "Escribe una fecha válida.");
        rechaza(ANA, POST, deudas, "{\"fecha\":\"2026-12-01\",\"montoTotal\":100,\"meIncluyo\":false,"
                        + "\"personas\":[]}", 400,
                "Agrega al menos una persona a cobrar.");
        rechaza(ANA, POST, deudas, "{\"fecha\":\"2026-12-01\",\"montoTotal\":0,\"meIncluyo\":false,"
                        + "\"personas\":[\"A\"]}", 400,
                "La cantidad debe ser mayor que cero.");

        String ajustes = persona(crearDeuda(100, false, "\"A\""), 0) + "/ajustes";
        rechaza(ANA, POST, ajustes, "{\"monto\":1,\"fecha\":\"2026-12-30\"}", 400, "Elige si sumas o restas.");
        rechaza(ANA, POST, ajustes, "{\"operacion\":\"SUMAR\",\"monto\":1}", 400, "Escribe una fecha válida.");
        rechaza(ANA, POST, ajustes, "{\"operacion\":\"SUMAR\",\"fecha\":\"2026-12-30\"}", 400, "El monto no puede quedar en blanco.");
        rechaza(ANA, POST, ajustes, ajuste("SUMAR", "0"), 400, "El monto debe ser mayor que cero.");
        rechaza(ANA, POST, ajustes, ajuste("RESTAR", "-5"), 400, "El monto debe ser mayor que cero.");
    }

    @Test
    void loDeOtraCuentaNoSeVeNiSeToca() throws Exception {
        long fondo = crearFondo("CUENTA", 1000);
        long movimiento = mover(fondo, "2026-12-01", 50, "ENTRA");
        JsonNode deuda = crearDeuda(100, false, "\"Camila\"");
        String persona = RUTA + "/personas/" + deuda.get("personas").get(0).get("id").asLong() + "/pagado";

        JsonNode deBeto = leer(BETO, RUTA);
        assertThat(deBeto.get("fondos").isEmpty()).isTrue();
        assertThat(deBeto.get("deudas").isEmpty()).isTrue();
        assertThat(deBeto.get("calculoTotal").asDouble()).isZero();
        rechaza(BETO, POST, RUTA + "/fondos/" + fondo + "/movimientos", movimiento("2026-12-01", 1, "SALE"), 404,
                "Fondo no encontrado.");
        rechaza(BETO, DELETE, RUTA + "/fondos/" + fondo, "", 404, "Fondo no encontrado.");
        rechaza(BETO, DELETE, RUTA + "/movimientos/" + movimiento, "", 404, "Movimiento no encontrado.");
        rechaza(BETO, DELETE, RUTA + "/deudas/" + deuda.get("id").asLong(), "", 404, "Deuda no encontrada.");
        rechaza(BETO, PUT, persona, "", 404, "Persona no encontrada.");
        rechaza(BETO, DELETE, persona, "", 404, "Persona no encontrada.");

        rechaza(BETO, POST, persona(deuda, 0) + "/ajustes", ajuste("RESTAR", "10"), 404, "Persona no encontrada.");
        String abono = RUTA + "/ajustes/" + ajustar(deuda, 0, "SUMAR", "5").get("personas").get(0).get("ajustes")
                .get(0).get("id").asLong();
        rechaza(BETO, PUT, abono, ajuste("SUMAR", "10"), 404, "Movimiento no encontrado.");
        rechaza(BETO, DELETE, abono, "", 404, "Movimiento no encontrado.");
        rechaza(BETO, PUT, RUTA + "/deudas/" + deuda.get("id").asLong(), editarDeuda(1, false, "null", ""), 404,
                "Deuda no encontrada.");
        bien(ANA, DELETE, abono, "");

        assertThat(situacion().get("calculoTotal").asDouble()).isEqualTo(1150);
    }

    @Test
    void laDemoTieneDatosPropiosYSoloLee() throws Exception {
        renovadorDeDemo.renovar();
        renovadorDeDemo.renovar(); // no los duplica
        limpiarMemoria();

        JsonNode demo = laDemoSoloLee(RUTA);
        assertThat(demo.get("fondos").size()).isEqualTo(4);
        assertThat(demo.get("deudas").size()).isEqualTo(1);
        assertThat(demo.get("deudas").get(0).get("fechaPago").isNull()).isFalse();
        assertThat(demo.get("calculoActual").asDouble()).isEqualTo(4380000);
        assertThat(demo.get("calculoTotal").asDouble()).isEqualTo(4440000);
    }

    /** Lee de la base y no de lo que Hibernate tenga en memoria dentro de este test. */
    private JsonNode situacion() throws Exception {
        limpiarMemoria();
        return leer(ANA, RUTA);
    }

    /**
     * Cada test es una sola transacción, así que un rechazo no la deshace como en
     * la aplicación: se descarta lo que quedó en memoria sin guardar.
     */
    private void rechazaSinCambiar(HttpMethod metodo, String ruta, String cuerpo, int estado, String mensaje)
            throws Exception {
        limpiarMemoria();
        rechaza(ANA, metodo, ruta, cuerpo, estado, mensaje);
        entityManager.clear();
    }

    private void limpiarMemoria() {
        entityManager.flush();
        entityManager.clear();
    }

    private long crearFondo(String tipo, long cantidad) throws Exception {
        return bien(ANA, HttpMethod.POST, RUTA + "/fondos", "{\"tipo\":\"" + tipo
                + "\",\"nombre\":\"Fondo\",\"cantidad\":" + cantidad + "}").get("id").asLong();
    }

    private long mover(long fondo, String fecha, long monto, String direccion) throws Exception {
        return bien(ANA, POST, RUTA + "/fondos/" + fondo + "/movimientos", movimiento(fecha, monto, direccion))
                .get("id").asLong();
    }

    private static String movimiento(String fecha, long monto, String direccion) {
        return "{\"fecha\":\"" + fecha + "\",\"concepto\":\"Algo\",\"monto\":" + monto + ",\"direccion\":\""
                + direccion + "\"}";
    }

    private JsonNode ajustar(JsonNode deuda, int posicion, String operacion, String monto) throws Exception {
        return bien(ANA, POST, persona(deuda, posicion) + "/ajustes", ajuste(operacion, monto));
    }

    private static String ajuste(String operacion, String monto) {
        return "{\"operacion\":\"" + operacion + "\",\"fecha\":\"2026-12-30\",\"monto\":" + monto + "}";
    }

    private static String editarDeuda(long monto, boolean meIncluyo, String fechaPago, String personas) {
        return "{\"fecha\":\"2026-12-15\",\"montoTotal\":" + monto + ",\"meIncluyo\":" + meIncluyo
                + ",\"fechaPago\":" + fechaPago + ",\"personas\":[" + personas + "]}";
    }

    private static String persona(JsonNode deuda, int posicion) {
        return RUTA + "/personas/" + deuda.get("personas").get(posicion).get("id").asLong();
    }

    private static double debe(JsonNode deuda, int posicion) {
        return deuda.get("personas").get(posicion).get("debe").asDouble();
    }

    private JsonNode crearDeuda(long monto, boolean meIncluyo, String personas) throws Exception {
        return bien(ANA, POST, RUTA + "/deudas", "{\"fecha\":\"2026-12-01\",\"montoTotal\":" + monto
                + ",\"meIncluyo\":" + meIncluyo + ",\"personas\":[" + personas + "]}");
    }
}

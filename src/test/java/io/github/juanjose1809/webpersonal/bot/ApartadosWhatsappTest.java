package io.github.juanjose1809.webpersonal.bot;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Pendientes, hábitos y finanzas por WhatsApp: reglas 11 a 18 de docs/specs/whatsapp.md. */
class ApartadosWhatsappTest extends ConversacionDePrueba {

    // Pendientes

    @Test
    void agregarUnPendienteConFecha() throws Exception {
        abrir("2");
        assertThat(decir("2")).startsWith("¿Qué hay que hacer?");
        assertThat(decir("Entregar  taller de redes")).startsWith("¿Para qué día?");
        assertThat(decir("31/02")).startsWith("No entendí la fecha. Ejemplo: 15/01\n\n¿Para qué día?");
        assertThat(decir("mañana")).startsWith("¿Urgencia, del 1 al 10?");
        assertThat(decir("11")).startsWith("Escribe un número del 1 al 10.");
        String manana = Textos.fecha(hoy().plusDays(1), hoy());
        assertThat(decir("8")).startsWith("Guardado: " + manana + ", Entregar taller de redes, urgencia 8.");
        assertThat(filas("select concat_ws('|', t.fecha, t.concepto, t.urgencia, t.borrado) from pendientes_con_fecha t"))
                .containsExactly(hoy().plusDays(1) + "|Entregar taller de redes|8|f");

        assertThat(decir("1")).startsWith(manana + ": Entregar taller de redes (urgencia 8)");
        assertThat(decir("deshacer")).startsWith("Listo, quité el pendiente que agregaste.");
        assertThat(decir("1")).startsWith("No tienes pendientes para hoy ni los próximos 7 días.");
    }

    @Test
    void cadaListaPideLoSuyo() throws Exception {
        abrir("2");
        for (String texto : List.of("3", "4", "Llamar al banco")) {
            decir(texto);
        }
        for (String texto : List.of("3", "2", "Cursos")) {
            decir(texto);
        }
        assertThat(decir("cero")).startsWith("Escribe un número de 1 en adelante.");
        assertThat(decir("3")).startsWith("Guardado en Interés: Cursos, 3.");
        decir("3");
        decir("3");
        assertThat(decir("Huerta")).startsWith("Guardado en Proyectos: Huerta.");
        for (String texto : List.of("3", "6", "Teclado")) {
            decir(texto);
        }
        assertThat(decir("barato")).startsWith("Escribe solo el precio");
        assertThat(decir("80.000")).startsWith("Guardado en Compras y Deudas: Teclado, $80.000.");

        assertThat(filas("select concat_ws('|', t.lista, t.texto, t.numero, t.precio) from pendientes t "
                + "where t.lista <> 'ESTUDIO'"))
                .containsExactly("CP|Llamar al banco", "INTERES|Cursos|3", "PROYECTOS|Huerta",
                        "COMPRAS|Teclado|80000.00");
    }

    @Test
    void tacharNoEliminaYSePuedeDeshacer() throws Exception {
        abrir("2");
        assertThat(decir("4")).contains("1. Con fecha\n2. Estudio\n3. Interés");
        assertThat(decir("2")).startsWith("¿Cuál tachas?\n1. Semestre 5\n2. Hábitos Atómicos\n3. Claude Code");
        assertThat(decir("2")).startsWith("Tachado: Hábitos Atómicos.").contains("1. Semestre 5\n2. Claude Code");
        String tachados = "select t.texto from pendientes t where t.mes_completado is not null";
        assertThat(filas(tachados)).containsExactly("Hábitos Atómicos");

        assertThat(decir("deshacer")).startsWith("Listo, le quité el tachado.").contains("2. Hábitos Atómicos");
        assertThat(filas(tachados)).isEmpty();
    }

    /** La lista cambió en la web después de verla: el 1 sigue siendo el que se mostró. */
    @Test
    void elNumeroEsElDeLaListaQueSeVio() throws Exception {
        abrir("2");
        decir("4");
        decir("2");
        base.update("delete from pendientes where texto = 'Semestre 5' and usuario_id = "
                + "(select id from usuarios where nombre_usuario = ?)", ANA);

        assertThat(decir("1")).startsWith("Ese ya estaba tachado o eliminado.");
        assertThat(filas("select t.texto from pendientes t where t.mes_completado is not null")).isEmpty();
    }

    @Test
    void losVencidosSePuedenTachar() throws Exception {
        base.update("insert into pendientes_con_fecha (usuario_id, fecha, concepto, urgencia, borrado) "
                + "select id, ?, 'Vencido', 5, false from usuarios where nombre_usuario = ?", hoy().minusDays(3), ANA);
        abrir("2");
        decir("4");
        assertThat(decir("1")).contains(", Vencido");
        assertThat(decir("1")).startsWith("Tachado: ").contains("No hay nada por tachar aquí.");
        assertThat(filas("select t.borrado::text from pendientes_con_fecha t")).containsExactly("true");
    }

    @Test
    void unaListaEnormeCabeEnUnMensaje() throws Exception {
        base.update("insert into pendientes (usuario_id, lista, texto) select u.id, 'LP', repeat('x', 400) || n "
                + "from usuarios u, generate_series(1, 60) n where u.nombre_usuario = ?", ANA);
        abrir("2");
        decir("4");
        assertThat(decir("6")).contains("\n40. ").doesNotContain("\n41. ").contains("Hay 20 más en la web.")
                .hasSizeLessThan(4096);
    }

    // Hábitos

    @Test
    void marcarVariosHabitosDeUnaVez() throws Exception {
        crearHabitos();
        assertThat(abrir("3")).startsWith("Hábitos de hoy, " + Textos.fecha(hoy())
                + ":\n1. Leer  (vacío)\n2. Agua  (vacío)\n3. Chino  (vacío)\n4. Semanales\n5. Mensuales\n0. Volver");

        assertThat(decir("1 3x")).startsWith("Guardado: Leer ✓, Chino ✗.").contains("1. Leer  ✓\n2. Agua  (vacío)\n3. Chino  ✗");
        int dia = hoy().getDayOfMonth();
        assertThat(marcas()).containsExactly("Leer|" + dia + "|CUMPLIDO", "Chino|" + dia + "|NO_CUMPLIDO");

        decir("1x, 2");
        assertThat(marcas()).contains("Leer|" + dia + "|NO_CUMPLIDO", "Agua|" + dia + "|CUMPLIDO");
        assertThat(decir("deshacer")).startsWith("Listo, quité lo último que marcaste.");
        assertThat(marcas()).containsExactly("Leer|" + dia + "|CUMPLIDO", "Chino|" + dia + "|NO_CUMPLIDO");
    }

    @Test
    void siUnHabitoNoExisteNoSeMarcaNinguno() throws Exception {
        crearHabitos();
        abrir("3");
        for (String malo : List.of("1 9", "1 1x", "1 4", "leer", "x")) {
            assertThat(decir(malo)).as(malo).startsWith("Escribe números de la lista, sin repetir.");
        }
        assertThat(marcas()).isEmpty();
    }

    @Test
    void marcarSemanalesYMensuales() throws Exception {
        crearHabitos();
        abrir("3");
        int semana = (hoy().getDayOfMonth() - 1) / 7 + 1;
        assertThat(decir("4")).startsWith("Hábitos de la semana " + semana + " del mes:\n1. Aseo  (vacío)\n0. Volver");
        decir("1");
        decir("0");
        assertThat(decir("5")).startsWith("Hábitos del mes:\n1. Ahorrar  (vacío)");
        decir("1 x");
        assertThat(marcas()).containsExactly("Aseo|" + semana + "|CUMPLIDO", "Ahorrar|1|NO_CUMPLIDO");
    }

    /** Vio la lista a las 11:55 p. m. y contestó a las 12:05: marca el día que vio. */
    @Test
    void siContestaDespuesDeMedianocheMarcaElDiaQueVio() throws Exception {
        crearHabitos();
        conectar(ANA, WA_ANA);
        LocalDate ayer = hoy().minusDays(1);
        Instant noche = ayer.atTime(23, 55).atZone(ZoneId.of("America/Bogota")).toInstant();
        base.update("update whatsapp_conexiones set ultimo_mensaje = ? where whatsapp_id = ?",
                java.sql.Timestamp.from(noche), WA_ANA);
        enviar(WA_ANA, "3", noche);

        String respuesta = enviar(WA_ANA, "1", noche.plusSeconds(600));

        if (ayer.getMonth() == hoy().getMonth()) {
            assertThat(respuesta).startsWith("Guardado (" + Textos.fecha(ayer) + "): Leer ✓.");
            assertThat(marcas()).containsExactly("Leer|" + ayer.getDayOfMonth() + "|CUMPLIDO");
        }
    }

    @Test
    void sinHabitosLoDice() throws Exception {
        assertThat(abrir("3")).contains("No tienes. Se crean en la web.\n1. Semanales\n2. Mensuales");
    }

    // Finanzas

    @Test
    void unMovimientoSeGuardaSoloAlConfirmar() throws Exception {
        crearFondos();
        abrir("4");
        assertThat(decir("2")).startsWith("¿En qué fondo?\n1. Cuenta principal (Cuenta)\n2. Tarjeta (Gastos)");
        assertThat(decir("1")).startsWith("1. Entra dinero\n2. Sale dinero");
        decir("2");
        for (String malo : List.of("almuerzo", "25000", "0 almuerzo", "-5 almuerzo", "25,000 almuerzo", "2.50 almuerzo")) {
            assertThat(decir(malo)).as(malo).startsWith("Escribe primero el monto y después el concepto");
        }
        assertThat(decir("25.000 almuerzo")).startsWith("Sale $25.000 de Cuenta principal: almuerzo.\n1. Guardar\n2. Cancelar");
        assertThat(movimientos()).isEmpty();
        assertThat(decir("2")).startsWith("Cancelado, no guardé nada.");
        assertThat(movimientos()).isEmpty();

        decir("1");
        decir("2");
        decir("25.000 almuerzo");
        assertThat(decir("1")).startsWith("Guardado. Saldo: $1.175.000.").contains("¿En qué fondo?");
        assertThat(movimientos()).containsExactly(hoy() + "|almuerzo|25000.00|SALE");

        assertThat(decir("deshacer")).startsWith("Listo, quité el movimiento. Cuenta principal queda en $1.200.000.");
        assertThat(movimientos()).isEmpty();
    }

    @Test
    void enUnFondoDeGastosPreguntaSiAumentaOAbona() throws Exception {
        crearFondos();
        abrir("4");
        decir("2");
        assertThat(decir("2")).startsWith("1. Aumenta la deuda\n2. Abono");
        decir("2");
        assertThat(decir("$ 50000,50 pago mínimo")).startsWith("Abono de $50.000,50 a Tarjeta: pago mínimo.");
        assertThat(decir("1")).startsWith("Guardado. Deuda acumulada: $399.999,50.");
    }

    @Test
    void elResumenMuestraLosDosCalculos() throws Exception {
        crearFondos();
        abrir("4");
        assertThat(decir("1")).startsWith("Cálculo actual: $750.000\nCálculo total: $750.000\n\n"
                + "Cuenta principal (Cuenta): $1.200.000\nTarjeta (Gastos): $450.000");
    }

    @Test
    void siElFondoSeEliminoEnLaWebNoFalla() throws Exception {
        crearFondos();
        abrir("4");
        for (String texto : List.of("2", "1", "2", "25000 almuerzo")) {
            decir(texto);
        }
        base.update("delete from fondos where nombre = 'Cuenta principal' and usuario_id = "
                + "(select id from usuarios where nombre_usuario = ?)", ANA);
        assertThat(decir("1")).startsWith("Ese fondo ya no existe.").contains("1. Tarjeta (Gastos)");
    }

    @Test
    void ceroVuelveUnPasoSinPerderLoElegido() throws Exception {
        crearFondos();
        abrir("4");
        for (String texto : List.of("2", "1", "2", "25000 almuerzo", "0")) {
            decir(texto);
        }
        assertThat(paso(ANA)).isEqualTo("finanzas.monto");
        assertThat(decir("30000 cena")).startsWith("Sale $30.000 de Cuenta principal: cena.");
        for (String paso : List.of("finanzas.monto", "finanzas.direccion", "finanzas.fondo", "finanzas.menu", "menu")) {
            decir("0");
            assertThat(paso(ANA)).isEqualTo(paso);
        }
    }

    @Test
    void nadieVeNiCambiaLoDeOtraCuenta() throws Exception {
        crearFondos();
        crearHabitos();
        conectar(LUIS, WA_LUIS);
        escribir(WA_LUIS, "3");
        assertThat(escribir(WA_LUIS, "menú")).startsWith("¿Qué quieres registrar?");
        assertThat(escribir(WA_LUIS, "3")).doesNotContain("Leer");
        escribir(WA_LUIS, "menú");
        escribir(WA_LUIS, "4");
        assertThat(escribir(WA_LUIS, "1")).startsWith("Cálculo actual: $0").doesNotContain("Cuenta principal");
        assertThat(escribir(WA_LUIS, "2")).startsWith("No tienes fondos.");
    }

    // Ayudas

    private String abrir(String apartado) throws Exception {
        conectar(ANA, WA_ANA);
        return decir(apartado);
    }

    private String decir(String texto) throws Exception {
        return escribir(WA_ANA, texto);
    }

    private void crearHabitos() {
        LocalDate mes = hoy().withDayOfMonth(1);
        base.update("insert into habitos_hojas (usuario_id, mes, notas) select id, ?, '' from usuarios "
                + "where nombre_usuario = ?", mes, ANA);
        for (String habito : List.of("DIARIO,Leer", "DIARIO,Agua", "DIARIO,Chino", "SEMANAL,Aseo", "MENSUAL,Ahorrar")) {
            base.update("insert into habitos (hoja_id, tipo, nombre) select j.id, ?, ? from habitos_hojas j "
                            + "join usuarios u on u.id = j.usuario_id where u.nombre_usuario = ? and j.mes = ?",
                    habito.split(",")[0], habito.split(",")[1], ANA, mes);
        }
    }

    private void crearFondos() {
        for (String fondo : List.of("CUENTA,Cuenta principal,1200000", "GASTOS,Tarjeta,450000")) {
            String[] partes = fondo.split(",");
            base.update("insert into fondos (usuario_id, tipo, nombre, monto_inicial) select id, ?, ?, ?::numeric "
                    + "from usuarios where nombre_usuario = ?", partes[0], partes[1], partes[2], ANA);
        }
    }

    /** Filas de una tabla con usuario_id, llamada t, solo de Ana. */
    private List<String> filas(String consulta) {
        String union = consulta.contains(" where ") ? " and " : " where ";
        return base.queryForList(consulta + union + "t.usuario_id = (select id from usuarios where nombre_usuario = ?) "
                + "order by t.id", String.class, ANA);
    }

    private List<String> marcas() {
        return base.queryForList("select concat_ws('|', h.nombre, m.casilla, m.estado) from habitos_marcas m "
                + "join habitos h on h.id = m.habito_id join habitos_hojas j on j.id = h.hoja_id "
                + "join usuarios u on u.id = j.usuario_id where u.nombre_usuario = ? order by h.id", String.class, ANA);
    }

    private List<String> movimientos() {
        return base.queryForList("select concat_ws('|', m.fecha, m.concepto, m.monto, m.direccion) from movimientos m "
                + "join fondos f on f.id = m.fondo_id join usuarios u on u.id = f.usuario_id "
                + "where u.nombre_usuario = ? order by m.id", String.class, ANA);
    }
}

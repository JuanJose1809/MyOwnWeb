package io.github.juanjose1809.webpersonal.habitos;

import io.github.juanjose1809.webpersonal.comun.PruebaConCuentas;
import io.github.juanjose1809.webpersonal.comun.RenovadorDeDemo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.YearMonth;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

/** Reglas de docs/specs/habitos.md, por HTTP y con dos cuentas. */
class HabitosTest extends PruebaConCuentas {

    private static final String DICIEMBRE = "/api/habitos/meses/2026-12";
    private static final String ENERO = "/api/habitos/meses/2027-01";
    private static final String FEBRERO = "/api/habitos/meses/2027-02";

    @Autowired
    private RenovadorDeDemo renovadorDeDemo;

    @Test
    void soloLosCumplidosSumanYLaCasillaVuelveAVacio() throws Exception {
        String ruta = agregar(DICIEMBRE, "DIARIO", "Leer", "20");
        for (int dia = 1; dia <= 4; dia++) {
            marcar(ruta, dia, "CUMPLIDO");
        }
        marcar(ruta, 5, "NO_CUMPLIDO");
        marcar(ruta, 6, "CUMPLIDO");
        marcar(ruta, 6, "NO_CUMPLIDO");

        JsonNode habito = leer(ANA, DICIEMBRE).get("habitos").get(0);
        assertThat(habito.get("total").asInt()).isEqualTo(4);
        assertThat(habito.get("meta").asInt()).isEqualTo(20);
        assertThat(habito.get("marcas").get("6").asString()).isEqualTo("NO_CUMPLIDO");

        marcar(ruta, 6, "VACIO");
        assertThat(leer(ANA, DICIEMBRE).get("habitos").get(0).get("marcas").has("6")).isFalse();
    }

    @Test
    void unMesNuevoCopiaNombresYMetasEnBlancoYElAnteriorConservaSusMarcas() throws Exception {
        String ruta = agregar(DICIEMBRE, "DIARIO", "Leer", "20");
        agregar(DICIEMBRE, "SEMANAL", "Limpiar", "null");
        marcar(ruta, 1, "CUMPLIDO");
        bien(ANA, PUT, DICIEMBRE + "/notas", "{\"notas\":\"De diciembre\"}");

        // Mirarlo no lo crea; solo muestra cómo empezaría.
        JsonNode vistaPrevia = leer(ANA, FEBRERO);
        assertThat(vistaPrevia.get("guardada").asBoolean()).isFalse();
        assertThat(vistaPrevia.get("habitos").size()).isEqualTo(2);
        assertThat(leer(ANA, FEBRERO).get("guardada").asBoolean()).isFalse();

        JsonNode febrero = bien(ANA, POST, FEBRERO, "");
        assertThat(febrero.get("guardada").asBoolean()).isTrue();
        assertThat(febrero.get("notas").asString()).isEmpty();
        JsonNode copia = febrero.get("habitos").get(0);
        assertThat(copia.get("nombre").asString()).isEqualTo("Leer");
        assertThat(copia.get("meta").asInt()).isEqualTo(20);
        assertThat(copia.get("marcas").isEmpty()).isTrue();
        assertThat(bien(ANA, POST, FEBRERO, "").get("habitos").size()).isEqualTo(2);

        JsonNode diciembre = leer(ANA, DICIEMBRE);
        assertThat(diciembre.get("habitos").get(0).get("total").asInt()).isEqualTo(1);
        assertThat(diciembre.get("notas").asString()).isEqualTo("De diciembre");
    }

    /** Lo usará el bot: agregar en un mes que nadie ha abierto no puede perder los hábitos de siempre. */
    @Test
    void agregarEnUnMesSinAbrirTambienCopiaElAnterior() throws Exception {
        agregar(DICIEMBRE, "DIARIO", "Leer", "20");

        agregar(ENERO, "MENSUAL", "Presupuesto", "null");

        assertThat(leer(ANA, ENERO).get("habitos").size()).isEqualTo(2);
        assertThat(leer(ANA, DICIEMBRE).get("habitos").size()).isEqualTo(1);
    }

    @Test
    void seCambianElNombreYLaMetaYSeElimina() throws Exception {
        String ruta = agregar(DICIEMBRE, "DIARIO", "Leer", "null");
        marcar(ruta, 1, "CUMPLIDO");

        assertThat(bien(ANA, PUT, ruta + "/nombre", "{\"nombre\":\" Leer más \"}").get("nombre").asString())
                .isEqualTo("Leer más");
        assertThat(bien(ANA, PUT, ruta + "/meta", "{\"meta\":15}").get("meta").asInt()).isEqualTo(15);
        assertThat(bien(ANA, PUT, ruta + "/meta", "{\"meta\":null}").get("meta").isNull()).isTrue();
        bien(ANA, DELETE, ruta, "");
        assertThat(leer(ANA, DICIEMBRE).get("habitos").isEmpty()).isTrue();
    }

    @Test
    void cadaTipoTieneSusCasillasYLosDatosInvalidosSeRechazan() throws Exception {
        String diario = agregar(FEBRERO, "DIARIO", "Leer", "null");
        String semanal = agregar(FEBRERO, "SEMANAL", "Limpiar", "null");
        String mensual = agregar(FEBRERO, "MENSUAL", "Presupuesto", "null");
        marcar(diario, 28, "CUMPLIDO");
        marcar(semanal, 5, "CUMPLIDO");
        marcar(mensual, 1, "CUMPLIDO");

        String cumplido = "{\"estado\":\"CUMPLIDO\"}";
        for (String ruta : new String[]{diario + "/marcas/29", diario + "/marcas/0", semanal + "/marcas/6",
                mensual + "/marcas/2"}) {
            rechaza(ANA, PUT, ruta, cumplido, 400, "Esa casilla no existe en este mes.");
        }
        rechaza(ANA, PUT, semanal + "/meta", "{\"meta\":3}", 400, "Solo los hábitos diarios llevan meta.");
        rechaza(ANA, PUT, diario + "/meta", "{\"meta\":-1}", 400, "La meta debe ser 0 o mayor.");
        rechaza(ANA, PUT, diario + "/nombre", "{\"nombre\":\" \"}", 400, "El nombre no puede quedar en blanco.");
        rechaza(ANA, POST, FEBRERO + "/habitos", "{\"nombre\":\"X\"}", 400,
                "Elige si el hábito es diario, semanal o mensual.");
        rechaza(ANA, PUT, FEBRERO + "/notas", "{\"notas\":\"" + "a".repeat(10001) + "\"}", 400,
                "Las notas no pueden pasar de 10000 caracteres.");
    }

    @Test
    void loDeOtraCuentaNoSeVeNiSeToca() throws Exception {
        String ruta = agregar(DICIEMBRE, "DIARIO", "De Ana", "20");
        bien(ANA, PUT, DICIEMBRE + "/notas", "{\"notas\":\"De Ana\"}");

        assertThat(leer(BETO, DICIEMBRE).get("habitos").isEmpty()).isTrue();
        assertThat(leer(BETO, ENERO).get("habitos").isEmpty()).isTrue();
        String mensaje = "Hábito no encontrado.";
        rechaza(BETO, PUT, ruta + "/marcas/1", "{\"estado\":\"CUMPLIDO\"}", 404, mensaje);
        rechaza(BETO, PUT, ruta + "/nombre", "{\"nombre\":\"X\"}", 404, mensaje);
        rechaza(BETO, PUT, ruta + "/meta", "{\"meta\":1}", 404, mensaje);
        rechaza(BETO, DELETE, ruta, "", 404, mensaje);
        bien(BETO, PUT, DICIEMBRE + "/notas", "{\"notas\":\"De Beto\"}");

        JsonNode deAna = leer(ANA, DICIEMBRE);
        assertThat(deAna.get("notas").asString()).isEqualTo("De Ana");
        assertThat(deAna.get("habitos").get(0).get("nombre").asString()).isEqualTo("De Ana");
        assertThat(deAna.get("habitos").get(0).get("total").asInt()).isZero();
    }

    @Test
    void laDemoTieneSuHojaDelMesYSoloLee() throws Exception {
        renovadorDeDemo.renovar();
        renovadorDeDemo.renovar(); // no la duplica

        String mes = "/api/habitos/meses/" + YearMonth.now(ZoneId.of("America/Bogota"));
        assertThat(laDemoSoloLee(mes).get("habitos").size()).isEqualTo(5);
    }

    /** Devuelve la ruta del hábito creado. */
    private String agregar(String mes, String tipo, String nombre, String meta) throws Exception {
        return "/api/habitos/" + bien(ANA, POST, mes + "/habitos", "{\"tipo\":\"" + tipo + "\",\"nombre\":\""
                + nombre + "\",\"meta\":" + meta + "}").get("id").asLong();
    }

    private void marcar(String ruta, int casilla, String estado) throws Exception {
        bien(ANA, PUT, ruta + "/marcas/" + casilla, "{\"estado\":\"" + estado + "\"}");
    }
}

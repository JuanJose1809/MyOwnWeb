package io.github.juanjose1809.webpersonal.finanzas;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Formatos con datos inventados. */
class LectorCsvTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "50000|50000", "50.000|50000", "50,000|50000", "1.234.567,89|1234567.89", "1,234,567.89|1234567.89",
            "50000.5|50000.5", "50,00|50.00", "-50.000|-50000", "50.000-|-50000", "(50.000)|-50000",
            "$ -1.500,00|-1500.00", "- $ 1.500|-1500", "−20.000|-20000", "+300|300", "COP 1.000|1000", ".78|0.78", "-.78|-0.78"})
    void leeLosValores(String texto, BigDecimal esperado) {
        assertThat(LectorCsv.valor(texto)).isEqualByComparingTo(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "1234.567", "1.23.456", "1.234,567", "12.5.0", "--5", "1e5", "-", "()"})
    void siNoEsClaroCuantoEsNoLoAdivina(String texto) {
        assertThat(LectorCsv.valor(texto)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"05/12/2026", "5/12/2026", "05-12-2026", "05/12/26", "2026-12-05", "2026/12/05",
            "20261205", "05/12/2026 14:30", "2026-12-05T14:30:00"})
    void leeLasFechasConElDiaPrimero(String texto) {
        assertThat(LectorCsv.fecha(texto)).isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "31/02/2026", "12/25/2026", "ayer", "50000"})
    void loQueNoEsFechaNoSeAdivina(String texto) {
        assertThat(LectorCsv.fecha(texto)).isNull();
    }

    @Test
    void reconoceElSeparadorLasComillasYLosSaltosDeLinea() {
        List<LectorCsv.Fila> filas = LectorCsv.filas(
                "\uFEFFFecha,Descripción,Valor\r\n\r\n05/12/2026,\"Tienda \"\"La 5\"\", centro\nlocal 2\",\"-1,500.00\"\r\n"
                        + "06/12/2026,Bus,-3000");

        assertThat(filas).extracting(LectorCsv.Fila::linea).containsExactly(1, 3, 5);
        assertThat(filas.get(0).celdas()).containsExactly("Fecha", "Descripción", "Valor");
        assertThat(filas.get(1).celdas()).containsExactly("05/12/2026", "Tienda \"La 5\", centro local 2", "-1,500.00");
        assertThat(LectorCsv.filas("a;b,c;1,50\nd;e,f;2,50").getFirst().celdas()).containsExactly("a", "b,c", "1,50");
        assertThat(LectorCsv.filas("a\tb\tc").getFirst().celdas()).containsExactly("a", "b", "c");
    }
}

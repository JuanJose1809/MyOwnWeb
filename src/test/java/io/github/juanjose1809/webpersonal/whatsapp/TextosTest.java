package io.github.juanjose1809.webpersonal.whatsapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TextosTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 29);

    /** Sin año es la próxima vez que llegue ese día, también si cae el año siguiente. */
    @ParameterizedTest
    @CsvSource({"hoy,2026-12-29", "Mañana,2026-12-30", "29/12,2026-12-29", "15/01,2027-01-15", "28-12,2027-12-28",
            "1/2/2028,2028-02-01"})
    void entiendeLasFechas(String texto, LocalDate esperada) {
        assertThat(Textos.leerFecha(texto, HOY)).contains(esperada);
    }

    @ParameterizedTest
    @ValueSource(strings = {"31/02", "29/02", "15/13", "0/1", "ayer", "15", "15/01/27", "15/01/0001"})
    void rechazaLoQueNoEsUnaFecha(String texto) {
        assertThat(Textos.leerFecha(texto, HOY)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"25000|25000", "25.000|25000", "$1.200.000|1200000", "25.000,5|25000.5", "0|0"})
    void entiendeElDineroComoSeEscribeEnColombia(String texto, BigDecimal esperado) {
        assertThat(Textos.leerDinero(texto)).contains(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"25,000", "2.50", "1.20.000", "-5", "mil", "", "9999999999999"})
    void rechazaElDineroDudoso(String texto) {
        assertThat(Textos.leerDinero(texto)).isEmpty();
    }

    @Test
    void escribeElDineroConPuntosYSoloConCentavosSiHay() {
        assertThat(Textos.dinero(new BigDecimal("1175000.00"))).isEqualTo("$1.175.000");
        assertThat(Textos.dinero(new BigDecimal("-399999.50"))).isEqualTo("-$399.999,50");
        assertThat(Textos.dinero(BigDecimal.ZERO)).isEqualTo("$0");
    }
}

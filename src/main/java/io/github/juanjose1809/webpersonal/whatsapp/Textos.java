package io.github.juanjose1809.webpersonal.whatsapp;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

final class Textos {

    static final String ELIGE_DE_LA_LISTA = "Elige un número de la lista.";

    private static final String[] MESES = {
            "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};

    private Textos() {
    }

    /** Para reconocer órdenes: "Menú " y "menu" son lo mismo. */
    static String normalizar(String texto) {
        return Normalizer.normalize(texto.strip().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }

    /** Posición elegida contando desde 0, o vacío si no es una opción de la lista. */
    static OptionalInt opcion(String texto, int cantidad) {
        if (!texto.matches("[0-9]{1,4}\\.?")) {
            return OptionalInt.empty();
        }
        int numero = Integer.parseInt(texto.replace(".", ""));
        return numero >= 1 && numero <= cantidad ? OptionalInt.of(numero - 1) : OptionalInt.empty();
    }

    static String lista(List<String> opciones) {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < opciones.size(); i++) {
            texto.append(i + 1).append(". ").append(opciones.get(i)).append('\n');
        }
        return texto.toString();
    }

    static String fecha(LocalDate fecha) {
        return fecha.getDayOfMonth() + " " + MESES[fecha.getMonthValue() - 1];
    }

    static String peso(BigDecimal peso) {
        return peso.stripTrailingZeros().toPlainString();
    }

    /** "135, 135 y 140" */
    static String enumerar(List<String> partes) {
        int ultima = partes.size() - 1;
        return ultima == 0 ? partes.get(0)
                : String.join(", ", partes.subList(0, ultima)) + " y " + partes.get(ultima);
    }
}

package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.comun.Validar;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Textos {

    static final String ELIGE_DE_LA_LISTA = "Elige un número de la lista.";

    /** Lo que admiten las columnas de texto de los módulos. */
    static final int LARGO_MAXIMO = Validar.LARGO_TEXTO;

    /** Un mensaje admite 4096 caracteres: con esto una lista larga siempre cabe. */
    static final int MAXIMO_OPCIONES = 40;
    private static final int LARGO_EN_LISTA = 60;

    /** Como se escribe en Colombia: 25000, 25.000, $1.200.000 o 25.000,50. */
    private static final Pattern DINERO = Pattern.compile("\\$?\\s*([0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]+)(,[0-9]{1,2})?");
    private static final BigDecimal DINERO_MAXIMO = new BigDecimal("999999999999.99");
    private static final Pattern DIA_Y_MES = Pattern.compile("([0-9]{1,2})[/-]([0-9]{1,2})(?:[/-]([0-9]{4}))?");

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

    /** Agrega el año solo si no es el actual. */
    static String fecha(LocalDate fecha, LocalDate hoy) {
        return fecha(fecha) + (fecha.getYear() == hoy.getYear() ? "" : " " + fecha.getYear());
    }

    /** Entiende hoy, mañana, 15/01 y 15/01/2027. Sin año es la próxima vez que llegue ese día. */
    static Optional<LocalDate> leerFecha(String texto, LocalDate hoy) {
        String limpio = normalizar(texto);
        if (limpio.equals("hoy")) {
            return Optional.of(hoy);
        }
        if (limpio.equals("manana")) {
            return Optional.of(hoy.plusDays(1));
        }
        Matcher partes = DIA_Y_MES.matcher(limpio);
        if (!partes.matches()) {
            return Optional.empty();
        }
        int dia = Integer.parseInt(partes.group(1));
        int mes = Integer.parseInt(partes.group(2));
        if (partes.group(3) != null) {
            int anio = Integer.parseInt(partes.group(3));
            return anio < 1900 ? Optional.empty() : crearFecha(anio, mes, dia);
        }
        return crearFecha(hoy.getYear(), mes, dia).filter(fecha -> !fecha.isBefore(hoy))
                .or(() -> crearFecha(hoy.getYear() + 1, mes, dia));
    }

    private static Optional<LocalDate> crearFecha(int anio, int mes, int dia) {
        try {
            return Optional.of(LocalDate.of(anio, mes, dia));
        } catch (DateTimeException ex) {
            return Optional.empty();
        }
    }

    /** Vacío si no es un valor en pesos o no cabe en la base. */
    static Optional<BigDecimal> leerDinero(String texto) {
        Matcher partes = DINERO.matcher(texto.strip());
        if (!partes.matches()) {
            return Optional.empty();
        }
        String decimales = partes.group(2) == null ? "" : partes.group(2).replace(',', '.');
        return Optional.of(new BigDecimal(partes.group(1).replace(".", "") + decimales))
                .filter(valor -> valor.compareTo(DINERO_MAXIMO) <= 0);
    }

    /** $1.175.000, con centavos solo si los hay. */
    static String dinero(BigDecimal valor) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.ROOT);
        simbolos.setGroupingSeparator('.');
        simbolos.setDecimalSeparator(',');
        boolean conCentavos = valor.stripTrailingZeros().scale() > 0;
        String numero = new DecimalFormat(conCentavos ? "#,##0.00" : "#,##0", simbolos).format(valor.abs());
        return (valor.signum() < 0 ? "-$" : "$") + numero;
    }

    /** Para que un texto largo no llene una lista. */
    static String corto(String texto) {
        return texto.length() <= LARGO_EN_LISTA ? texto : texto.substring(0, LARGO_EN_LISTA - 1) + "…";
    }

    static String enUnaLinea(String texto) {
        return texto.strip().replaceAll("\\s+", " ");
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

package io.github.juanjose1809.webpersonal.finanzas;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee el texto de un CSV, y las fechas y los valores como los escriben los bancos. No guarda nada. */
final class LectorCsv {

    /** Fecha, descripción y valor: con menos columnas no es una fila de movimientos. */
    static final int COLUMNAS_MINIMAS = 3;

    private static final char[] SEPARADORES = {';', '\t', '|', ','};
    private static final Pattern ANIO_PRIMERO = Pattern.compile("(\\d{4})[-/.]?(\\d{1,2})[-/.]?(\\d{1,2})");
    private static final Pattern DIA_PRIMERO = Pattern.compile("(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4}|\\d{2})");

    /** linea es donde empieza la fila en el archivo, contando desde 1. */
    record Fila(int linea, List<String> celdas) {

        String celda(int columna) {
            return columna < celdas.size() ? celdas.get(columna) : "";
        }

        /** Cuántas columnas tiene, sin contar las vacías del final. */
        int ancho() {
            int ancho = celdas.size();
            while (ancho > 0 && celdas.get(ancho - 1).isEmpty()) {
                ancho--;
            }
            return ancho;
        }
    }

    private LectorCsv() {
    }

    /** Las filas que no están en blanco, con el separador que arma más filas de tres columnas o más. */
    static List<Fila> filas(String texto) {
        String limpio = texto.startsWith("\uFEFF") ? texto.substring(1) : texto;
        List<Fila> mejor = List.of();
        long mejorPuntaje = -1;
        for (char separador : SEPARADORES) {
            List<Fila> filas = separar(limpio, separador);
            long puntaje = filas.stream().filter(fila -> fila.ancho() >= COLUMNAS_MINIMAS).count();
            if (puntaje > mejorPuntaje) {
                mejor = filas;
                mejorPuntaje = puntaje;
            }
        }
        return mejor;
    }

    private static List<Fila> separar(String texto, char separador) {
        List<Fila> filas = new ArrayList<>();
        List<String> celdas = new ArrayList<>();
        StringBuilder celda = new StringBuilder();
        boolean entreComillas = false;
        int linea = 1;
        int inicio = 1;
        for (int i = 0; i < texto.length(); i++) {
            char letra = texto.charAt(i);
            boolean finDeLinea = letra == '\n' || (letra == '\r' && !siguienteEs(texto, i, '\n'));
            if (finDeLinea) {
                linea++;
            }
            if (entreComillas) {
                if (letra == '"' && siguienteEs(texto, i, '"')) {
                    celda.append('"');
                    i++;
                } else if (letra == '"') {
                    entreComillas = false;
                } else {
                    celda.append(letra);
                }
            } else if (letra == '"' && celda.toString().isBlank()) {
                entreComillas = true;
            } else if (letra == separador) {
                celdas.add(limpiar(celda));
            } else if (finDeLinea) {
                celdas.add(limpiar(celda));
                agregar(filas, inicio, celdas);
                celdas = new ArrayList<>();
                inicio = linea;
            } else {
                celda.append(letra);
            }
        }
        celdas.add(limpiar(celda));
        agregar(filas, inicio, celdas);
        return filas;
    }

    private static boolean siguienteEs(String texto, int posicion, char letra) {
        return posicion + 1 < texto.length() && texto.charAt(posicion + 1) == letra;
    }

    private static String limpiar(StringBuilder celda) {
        String limpia = celda.toString().replaceAll("[\\p{Cntrl}\\u00a0]+", " ").strip();
        celda.setLength(0);
        return limpia;
    }

    private static void agregar(List<Fila> filas, int linea, List<String> celdas) {
        Fila fila = new Fila(linea, celdas);
        if (fila.ancho() > 0) {
            filas.add(fila);
        }
    }

    /** Año primero o día primero, como en Colombia; nunca mes primero. Ignora la hora. null si no es una fecha. */
    static LocalDate fecha(String texto) {
        String dia = texto.split("[ T]", 2)[0];
        try {
            Matcher partes = ANIO_PRIMERO.matcher(dia);
            if (partes.matches()) {
                return LocalDate.of(numero(partes, 1), numero(partes, 2), numero(partes, 3));
            }
            partes = DIA_PRIMERO.matcher(dia);
            if (partes.matches()) {
                int anio = numero(partes, 3);
                return LocalDate.of(anio < 100 ? 2000 + anio : anio, numero(partes, 2), numero(partes, 1));
            }
        } catch (DateTimeException ex) {
            // por ejemplo 31/02: no es una fecha
        }
        return null;
    }

    /** Por ejemplo 5/12: falta el año y no se inventa. */
    static boolean esFechaSinAnio(String texto) {
        return texto.matches("\\d{1,2}[-/.]\\d{1,2}");
    }

    private static int numero(Matcher partes, int grupo) {
        return Integer.parseInt(partes.group(grupo));
    }

    /**
     * Valor con signo, con punto o coma para los miles y los decimales. null si
     * no es un número o si no se puede saber cuánto es: adivinar cambiaría la plata.
     */
    static BigDecimal valor(String texto) {
        String numero = texto.replaceAll("(?i)cop|[$\\s]", "").replace('−', '-');
        boolean negativo = false;
        if (numero.startsWith("(") && numero.endsWith(")") && numero.length() > 2) {
            negativo = true;
            numero = numero.substring(1, numero.length() - 1);
        } else if (numero.startsWith("-") || numero.startsWith("+")) {
            negativo = numero.startsWith("-");
            numero = numero.substring(1);
        } else if (numero.endsWith("-")) {
            negativo = true;
            numero = numero.substring(0, numero.length() - 1);
        }

        String normal = null;
        if (numero.matches("\\d+")) {
            normal = numero;
        } else if (numero.matches("\\d{1,3}(\\.\\d{3})+(,\\d{1,2})?")) {
            normal = numero.replace(".", "").replace(',', '.');
        } else if (numero.matches("\\d{1,3}(,\\d{3})+(\\.\\d{1,2})?")) {
            normal = numero.replace(",", "");
        } else if (numero.matches("\\d+[.,]\\d{1,2}")) {
            normal = numero.replace(',', '.');
        } else if (numero.matches("[.,]\\d{1,2}")) {
            normal = "0" + numero.replace(',', '.'); // .78, sin el cero
        }
        if (normal == null) {
            return null;
        }
        BigDecimal valor = new BigDecimal(normal);
        return negativo ? valor.negate() : valor;
    }
}

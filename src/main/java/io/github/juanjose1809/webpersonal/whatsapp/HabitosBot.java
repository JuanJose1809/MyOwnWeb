package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.habitos.EstadoMarca;
import io.github.juanjose1809.webpersonal.habitos.Habito;
import io.github.juanjose1809.webpersonal.habitos.HabitoService;
import io.github.juanjose1809.webpersonal.habitos.TipoHabito;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Hábitos por WhatsApp: marcar varios de una vez. "1 3x" es el 1 cumplido y el 3 no cumplido. */
@Component
@Order(3)
class HabitosBot implements ApartadoBot {

    private static final String DIARIOS = "habitos.diarios";
    private static final String SEMANALES = "habitos.semanales";
    private static final String MENSUALES = "habitos.mensuales";

    private final HabitoService habitoService;

    HabitosBot(HabitoService habitoService) {
        this.habitoService = habitoService;
    }

    @Override
    public String clave() {
        return "habitos";
    }

    @Override
    public String nombre() {
        return "Hábitos";
    }

    @Override
    public Estado inicio() {
        return new Estado(DIARIOS);
    }

    @Override
    public Estado volver(Estado estado) {
        return estado.paso().equals(DIARIOS) ? Estado.MENU : inicio();
    }

    /** Guarda el día mostrado: si la respuesta llega pasada la medianoche, marca el que se vio. */
    @Override
    public Pantalla mostrar(Estado estado, LocalDate hoy) {
        TipoHabito tipo = tipo(estado);
        int casilla = casilla(tipo, hoy);
        List<Habito> habitos = habitoService.abrir(YearMonth.from(hoy)).habitos().stream()
                .filter(habito -> habito.getTipo() == tipo).limit(Textos.MAXIMO_OPCIONES).toList();

        String titulo = switch (tipo) {
            case DIARIO -> "Hábitos de hoy, " + Textos.fecha(hoy);
            case SEMANAL -> "Hábitos de la semana " + casilla + " del mes";
            case MENSUAL -> "Hábitos del mes";
        };
        StringBuilder texto = new StringBuilder(titulo).append(":\n");
        if (habitos.isEmpty()) {
            texto.append("No tienes. Se crean en la web.\n");
        }
        texto.append(Textos.lista(habitos.stream()
                .map(habito -> Textos.corto(habito.getNombre()) + "  " + simbolo(habito.estadoDe(casilla))).toList()));
        if (tipo == TipoHabito.DIARIO) {
            texto.append(habitos.size() + 1).append(". Semanales\n").append(habitos.size() + 2).append(". Mensuales\n");
        }
        texto.append("0. Volver");
        if (!habitos.isEmpty()) {
            texto.append("\nEscribe los que cumpliste, por ejemplo: 1 3\nPara no cumplido, agrega una x: 1 3x");
        }
        return new Pantalla(texto.toString(),
                new Estado(estado.paso()).con("dia", hoy).conOpciones(habitos.stream().map(Habito::getId).toList()));
    }

    @Override
    public Resultado responder(Estado estado, String texto, LocalDate hoy) {
        List<Long> opciones = estado.opciones();
        if (tipo(estado) == TipoHabito.DIARIO) {
            OptionalInt elegida = Textos.opcion(texto, opciones.size() + 2);
            if (elegida.isPresent() && elegida.getAsInt() >= opciones.size()) {
                return Resultado.seguir(new Estado(elegida.getAsInt() == opciones.size() ? SEMANALES : MENSUALES));
            }
        }

        Map<Long, EstadoMarca> marcas = new LinkedHashMap<>();
        for (String parte : Textos.normalizar(texto).replaceAll("\\s+x\\b", "x").split("[\\s,]+")) {
            OptionalInt elegida = Textos.opcion(parte.replaceFirst("x$", ""), opciones.size());
            EstadoMarca marca = parte.endsWith("x") ? EstadoMarca.NO_CUMPLIDO : EstadoMarca.CUMPLIDO;
            if (elegida.isEmpty() || marcas.put(opciones.get(elegida.getAsInt()), marca) != null) {
                return Resultado.avisar("Escribe números de la lista, sin repetir. Por ejemplo: 1 3x", estado);
            }
        }

        LocalDate dia = LocalDate.parse(estado.datos().get("dia"));
        int casilla = casilla(tipo(estado), dia);
        Map<Long, Habito> actuales = habitosDe(YearMonth.from(dia));
        if (!actuales.keySet().containsAll(marcas.keySet())) {
            return Resultado.avisar("Tu lista cambió en la web. Mírala de nuevo.", estado);
        }
        String anteriores = marcas.keySet().stream()
                .map(id -> id + ":" + actuales.get(id).estadoDe(casilla)).collect(Collectors.joining(","));
        String resumen = marcas.entrySet().stream()
                .map(marca -> Textos.corto(habitoService.marcar(marca.getKey(), casilla, marca.getValue()).getNombre())
                        + " " + simbolo(marca.getValue())).collect(Collectors.joining(", "));
        String cuando = dia.equals(hoy) ? "" : " (" + Textos.fecha(dia) + ")";
        return new Resultado("Guardado" + cuando + ": " + resumen + ".", new Estado(estado.paso()),
                YearMonth.from(dia) + " " + casilla + " " + anteriores);
    }

    /** Deja cada casilla como estaba antes de marcarla. */
    @Override
    public String deshacer(String datos) {
        String[] partes = datos.split(" ");
        Map<Long, Habito> actuales = habitosDe(YearMonth.parse(partes[0]));
        for (String anterior : partes[2].split(",")) {
            String[] marca = anterior.split(":");
            Long id = Long.valueOf(marca[0]);
            if (actuales.containsKey(id)) {
                habitoService.marcar(id, Integer.parseInt(partes[1]), EstadoMarca.valueOf(marca[1]));
            }
        }
        return "Listo, quité lo último que marcaste.";
    }

    private Map<Long, Habito> habitosDe(YearMonth mes) {
        return habitoService.abrir(mes).habitos().stream()
                .collect(Collectors.toMap(Habito::getId, Function.identity()));
    }

    private static TipoHabito tipo(Estado estado) {
        return switch (estado.paso()) {
            case SEMANALES -> TipoHabito.SEMANAL;
            case MENSUALES -> TipoHabito.MENSUAL;
            default -> TipoHabito.DIARIO;
        };
    }

    /** Semana 1 son los días 1 a 7 del mes, y así hasta la 5, que son los días 29 en adelante. */
    private static int casilla(TipoHabito tipo, LocalDate dia) {
        return switch (tipo) {
            case DIARIO -> dia.getDayOfMonth();
            case SEMANAL -> (dia.getDayOfMonth() - 1) / 7 + 1;
            case MENSUAL -> 1;
        };
    }

    private static String simbolo(EstadoMarca estado) {
        return switch (estado) {
            case CUMPLIDO -> "✓";
            case NO_CUMPLIDO -> "✗";
            case VACIO -> "(vacío)";
        };
    }
}

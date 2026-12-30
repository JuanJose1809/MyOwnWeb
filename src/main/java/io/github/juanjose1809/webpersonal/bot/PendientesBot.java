package io.github.juanjose1809.webpersonal.bot;

import io.github.juanjose1809.webpersonal.pendientes.CalendarioService;
import io.github.juanjose1809.webpersonal.pendientes.ListaPendientes;
import io.github.juanjose1809.webpersonal.pendientes.Pendiente;
import io.github.juanjose1809.webpersonal.pendientes.PendienteConFecha;
import io.github.juanjose1809.webpersonal.pendientes.PendienteService;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Pendientes por WhatsApp: ver los próximos, agregar con o sin fecha y tachar. */
@Component
@Order(2)
class PendientesBot implements ApartadoBot {

    private static final String MENU = "pendientes.menu";
    private static final String CONCEPTO = "pendientes.concepto";
    private static final String FECHA = "pendientes.fecha";
    private static final String URGENCIA = "pendientes.urgencia";
    private static final String LISTA = "pendientes.lista";
    private static final String TEXTO = "pendientes.texto";
    private static final String NUMERO = "pendientes.numero";
    private static final String PRECIO = "pendientes.precio";
    private static final String TACHAR_DONDE = "pendientes.tachar-donde";
    private static final String TACHAR = "pendientes.tachar";

    private static final int DIAS_A_LA_VISTA = 7;
    private static final String CON_FECHA = "FECHA";
    private static final ListaPendientes[] LISTAS = ListaPendientes.values();

    private final CalendarioService calendarioService;
    private final PendienteService pendienteService;

    PendientesBot(CalendarioService calendarioService, PendienteService pendienteService) {
        this.calendarioService = calendarioService;
        this.pendienteService = pendienteService;
    }

    private record Opcion(Long id, String texto) {
    }

    @Override
    public String clave() {
        return "pendientes";
    }

    @Override
    public String nombre() {
        return "Pendientes";
    }

    @Override
    public Estado inicio() {
        return new Estado(MENU);
    }

    @Override
    public Estado volver(Estado estado) {
        return switch (estado.paso()) {
            case MENU -> Estado.MENU;
            case FECHA -> new Estado(CONCEPTO);
            case URGENCIA -> new Estado(FECHA, estado.datos());
            case TEXTO -> new Estado(LISTA);
            case NUMERO, PRECIO -> new Estado(TEXTO, estado.datos());
            case TACHAR -> new Estado(TACHAR_DONDE);
            default -> inicio();
        };
    }

    @Override
    public Pantalla mostrar(Estado estado, LocalDate hoy) {
        String texto = switch (estado.paso()) {
            case CONCEPTO, TEXTO -> "¿Qué hay que hacer?";
            case FECHA -> "¿Para qué día? Escribe hoy, mañana o la fecha, por ejemplo 15/01";
            case URGENCIA -> "¿Urgencia, del 1 al 10?";
            case LISTA -> "¿En qué lista?\n" + Textos.lista(nombresDeListas()).strip();
            case NUMERO -> "¿Con qué número empieza?";
            case PRECIO -> "¿Precio aproximado? Por ejemplo: 80.000";
            case TACHAR_DONDE -> "¿Dónde está?\n1. Con fecha\n" + numerar(nombresDeListas(), 2);
            case TACHAR -> null;
            default -> "Pendientes:\n1. Ver hoy y próximos 7 días\n2. Agregar con fecha\n3. Agregar a una lista\n"
                    + "4. Tachar uno";
        };
        return texto == null ? mostrarParaTachar(estado, hoy) : new Pantalla(texto + "\n0. Volver", estado);
    }

    private Pantalla mostrarParaTachar(Estado estado, LocalDate hoy) {
        List<Opcion> todas = porTachar(estado.datos().get("lista"), hoy);
        List<Opcion> visibles = todas.stream().limit(Textos.MAXIMO_OPCIONES).toList();
        String texto = visibles.isEmpty() ? "No hay nada por tachar aquí.\n"
                : "¿Cuál tachas?\n" + Textos.lista(visibles.stream().map(Opcion::texto).toList());
        int faltan = todas.size() - visibles.size();
        return new Pantalla(texto + (faltan > 0 ? "Hay " + faltan + " más en la web.\n" : "") + "0. Volver",
                estado.conOpciones(visibles.stream().map(Opcion::id).toList()));
    }

    /** Con fecha incluye los vencidos: si no, no habría cómo tacharlos desde aquí. */
    private List<Opcion> porTachar(String lista, LocalDate hoy) {
        if (lista.equals(CON_FECHA)) {
            return calendarioService.listar(null, hoy.plusDays(DIAS_A_LA_VISTA)).stream()
                    .filter(pendiente -> !pendiente.isBorrado())
                    .map(pendiente -> new Opcion(pendiente.getId(), Textos.fecha(pendiente.getFecha(), hoy) + ", "
                            + Textos.corto(pendiente.getConcepto()))).toList();
        }
        return pendienteService.listar().stream()
                .filter(pendiente -> !pendiente.isBorrado() && pendiente.getLista().name().equals(lista))
                .map(pendiente -> new Opcion(pendiente.getId(), Textos.corto(pendiente.getTexto()))).toList();
    }

    @Override
    public Resultado responder(Estado estado, String texto, LocalDate hoy) {
        return switch (estado.paso()) {
            case CONCEPTO -> conTexto(estado, texto, new Estado(FECHA));
            case FECHA -> Textos.leerFecha(texto, hoy)
                    .map(fecha -> Resultado.seguir(new Estado(URGENCIA, estado.datos()).con("fecha", fecha)))
                    .orElseGet(() -> Resultado.avisar("No entendí la fecha. Ejemplo: 15/01", estado));
            case URGENCIA -> guardarConFecha(estado, texto, hoy);
            case LISTA -> elegirLista(estado, texto);
            case TEXTO -> guardarTexto(estado, texto);
            case NUMERO -> guardarNumero(estado, texto);
            case PRECIO -> Textos.leerDinero(texto)
                    .map(precio -> guardarEnLista(estado, null, precio))
                    .orElseGet(() -> Resultado.avisar("Escribe solo el precio, por ejemplo: 80.000", estado));
            case TACHAR_DONDE -> elegirDondeTachar(estado, texto);
            case TACHAR -> tachar(estado, texto, hoy);
            default -> switch (texto) {
                case "1" -> Resultado.avisar(proximos(hoy), inicio());
                case "2" -> Resultado.seguir(new Estado(CONCEPTO));
                case "3" -> Resultado.seguir(new Estado(LISTA));
                case "4" -> Resultado.seguir(new Estado(TACHAR_DONDE));
                default -> Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
            };
        };
    }

    private String proximos(LocalDate hoy) {
        List<PendienteConFecha> pendientes = calendarioService.listar(hoy, hoy.plusDays(DIAS_A_LA_VISTA)).stream()
                .filter(pendiente -> !pendiente.isBorrado()).toList();
        if (pendientes.isEmpty()) {
            return "No tienes pendientes para hoy ni los próximos 7 días.";
        }
        String lista = pendientes.stream().limit(Textos.MAXIMO_OPCIONES)
                .map(pendiente -> (pendiente.getFecha().equals(hoy) ? "Hoy" : Textos.fecha(pendiente.getFecha(), hoy))
                        + ": " + Textos.corto(pendiente.getConcepto()) + " (urgencia " + pendiente.getUrgencia() + ")")
                .collect(Collectors.joining("\n"));
        int faltan = pendientes.size() - Textos.MAXIMO_OPCIONES;
        return faltan > 0 ? lista + "\nHay " + faltan + " más en la web." : lista;
    }

    private Resultado conTexto(Estado estado, String texto, Estado siguiente) {
        String limpio = Textos.enUnaLinea(texto);
        return limpio.isEmpty() || limpio.length() > Textos.LARGO_MAXIMO
                ? Resultado.avisar("Escribe entre 1 y " + Textos.LARGO_MAXIMO + " caracteres.", estado)
                : Resultado.seguir(siguiente.con("texto", limpio));
    }

    private Resultado guardarConFecha(Estado estado, String texto, LocalDate hoy) {
        OptionalInt urgencia = Textos.opcion(texto, 10);
        if (urgencia.isEmpty()) {
            return Resultado.avisar("Escribe un número del 1 al 10.", estado);
        }
        LocalDate fecha = LocalDate.parse(estado.datos().get("fecha"));
        PendienteConFecha guardado = calendarioService.agregar(
                fecha, estado.datos().get("texto"), urgencia.getAsInt() + 1);
        return new Resultado("Guardado: " + Textos.fecha(fecha, hoy) + ", " + guardado.getConcepto()
                + ", urgencia " + guardado.getUrgencia() + ".", inicio(), "agregado " + CON_FECHA + " " + guardado.getId());
    }

    private Resultado elegirLista(Estado estado, String texto) {
        OptionalInt elegida = Textos.opcion(texto, LISTAS.length);
        return elegida.isEmpty() ? Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado)
                : Resultado.seguir(new Estado(TEXTO).con("lista", LISTAS[elegida.getAsInt()]));
    }

    private Resultado guardarTexto(Estado estado, String texto) {
        ListaPendientes lista = lista(estado);
        String siguiente = lista.llevaNumero() ? NUMERO : lista.llevaPrecio() ? PRECIO : TEXTO;
        Resultado resultado = conTexto(estado, texto, new Estado(siguiente, estado.datos()));
        boolean completo = resultado.aviso() == null && siguiente.equals(TEXTO);
        return completo ? guardarEnLista(resultado.siguiente(), null, null) : resultado;
    }

    private Resultado guardarNumero(Estado estado, String texto) {
        OptionalInt numero = Textos.opcion(texto, 9999);
        return numero.isEmpty() ? Resultado.avisar("Escribe un número de 1 en adelante.", estado)
                : guardarEnLista(estado, numero.getAsInt() + 1, null);
    }

    private Resultado guardarEnLista(Estado estado, Integer numero, BigDecimal precio) {
        ListaPendientes lista = lista(estado);
        Pendiente guardado = pendienteService.agregar(lista, estado.datos().get("texto"), numero, precio);
        String detalle = guardado.getNumero() != null ? ", " + guardado.getNumero()
                : precio != null ? ", " + Textos.dinero(precio) : "";
        return new Resultado("Guardado en " + nombresDeListas().get(lista.ordinal()) + ": " + guardado.getTexto()
                + detalle + ".", inicio(), "agregado " + lista + " " + guardado.getId());
    }

    private Resultado elegirDondeTachar(Estado estado, String texto) {
        OptionalInt elegida = Textos.opcion(texto, LISTAS.length + 1);
        if (elegida.isEmpty()) {
            return Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
        }
        String donde = elegida.getAsInt() == 0 ? CON_FECHA : LISTAS[elegida.getAsInt() - 1].name();
        return Resultado.seguir(new Estado(TACHAR).con("lista", donde));
    }

    private Resultado tachar(Estado estado, String texto, LocalDate hoy) {
        OptionalInt elegida = Textos.opcion(texto, estado.opciones().size());
        if (elegida.isEmpty()) {
            return Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
        }
        String lista = estado.datos().get("lista");
        Long id = estado.opciones().get(elegida.getAsInt());
        Optional<Opcion> opcion = porTachar(lista, hoy).stream().filter(una -> una.id().equals(id)).findFirst();
        if (opcion.isEmpty()) {
            return Resultado.avisar("Ese ya estaba tachado o eliminado.", estado);
        }
        cambiarBorrado(lista, id, true);
        return new Resultado("Tachado: " + opcion.get().texto() + ".", estado, "tachado " + lista + " " + id);
    }

    private void cambiarBorrado(String lista, Long id, boolean borrado) {
        if (lista.equals(CON_FECHA)) {
            calendarioService.cambiarBorrado(id, borrado);
        } else {
            pendienteService.cambiarBorrado(id, borrado);
        }
    }

    @Override
    public String deshacer(String datos) {
        String[] partes = datos.split(" ");
        boolean agregado = partes[0].equals("agregado");
        boolean conFecha = partes[1].equals(CON_FECHA);
        Long id = Long.valueOf(partes[2]);
        Stream<Long> actuales = conFecha
                ? calendarioService.listar(null, null).stream().map(PendienteConFecha::getId)
                : pendienteService.listar().stream().map(Pendiente::getId);
        if (actuales.noneMatch(id::equals)) {
            return "Ese pendiente ya no estaba.";
        }
        if (!agregado) {
            cambiarBorrado(partes[1], id, false);
            return "Listo, le quité el tachado.";
        }
        if (conFecha) {
            calendarioService.eliminar(id);
        } else {
            pendienteService.eliminar(id);
        }
        return "Listo, quité el pendiente que agregaste.";
    }

    private static ListaPendientes lista(Estado estado) {
        return ListaPendientes.valueOf(estado.datos().get("lista"));
    }

    /** En el mismo orden de ListaPendientes. El título de Estudio lo puede cambiar cada cuenta. */
    private List<String> nombresDeListas() {
        return List.of(Textos.corto(pendienteService.tituloEstudio()), "Interés", "Proyectos", "Pendientes CP",
                "Pendientes LP", "Compras y Deudas");
    }

    private static String numerar(List<String> nombres, int desde) {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < nombres.size(); i++) {
            texto.append(desde + i).append(". ").append(nombres.get(i)).append('\n');
        }
        return texto.toString().strip();
    }
}

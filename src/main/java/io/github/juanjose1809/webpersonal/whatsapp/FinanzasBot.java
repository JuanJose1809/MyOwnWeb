package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.finanzas.Direccion;
import io.github.juanjose1809.webpersonal.finanzas.FinanzasService;
import io.github.juanjose1809.webpersonal.finanzas.Fondo;
import io.github.juanjose1809.webpersonal.finanzas.Movimiento;
import io.github.juanjose1809.webpersonal.finanzas.TipoFondo;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/** Finanzas por WhatsApp: ver el resumen y registrar un movimiento, que se confirma antes de guardar. */
@Component
@Order(4)
class FinanzasBot implements ApartadoBot {

    private static final String MENU = "finanzas.menu";
    private static final String FONDO = "finanzas.fondo";
    private static final String DIRECCION = "finanzas.direccion";
    private static final String MONTO = "finanzas.monto";
    private static final String CONFIRMAR = "finanzas.confirmar";

    private final FinanzasService finanzasService;

    FinanzasBot(FinanzasService finanzasService) {
        this.finanzasService = finanzasService;
    }

    @Override
    public String clave() {
        return "finanzas";
    }

    @Override
    public String nombre() {
        return "Finanzas";
    }

    @Override
    public Estado inicio() {
        return new Estado(MENU);
    }

    @Override
    public Estado volver(Estado estado) {
        return switch (estado.paso()) {
            case MENU -> Estado.MENU;
            case DIRECCION -> new Estado(FONDO);
            case MONTO -> new Estado(DIRECCION, estado.datos());
            case CONFIRMAR -> new Estado(MONTO, estado.datos());
            default -> inicio();
        };
    }

    @Override
    public Pantalla mostrar(Estado estado, LocalDate hoy) {
        return switch (estado.paso()) {
            case FONDO -> mostrarFondos();
            case DIRECCION -> new Pantalla((esGasto(estado) ? "1. Aumenta la deuda\n2. Abono"
                    : "1. Entra dinero\n2. Sale dinero") + "\n0. Volver", estado);
            case MONTO -> new Pantalla("¿Cuánto y en qué? Por ejemplo: 25000 almuerzo\n0. Volver", estado);
            case CONFIRMAR -> new Pantalla(describir(estado) + "\n1. Guardar\n2. Cancelar\n0. Volver", estado);
            default -> new Pantalla("Finanzas:\n1. Ver resumen\n2. Registrar movimiento\n0. Volver", estado);
        };
    }

    private Pantalla mostrarFondos() {
        List<Fondo> fondos = finanzasService.situacion().fondos().stream().limit(Textos.MAXIMO_OPCIONES).toList();
        String texto = fondos.isEmpty() ? "No tienes fondos. Se crean en la web.\n"
                : "¿En qué fondo?\n" + Textos.lista(fondos.stream()
                        .map(fondo -> Textos.corto(fondo.getNombre()) + " (" + tipo(fondo.getTipo()) + ")").toList());
        return new Pantalla(texto + "0. Volver",
                new Estado(FONDO).conOpciones(fondos.stream().map(Fondo::getId).toList()));
    }

    private static String describir(Estado estado) {
        String monto = Textos.dinero(new BigDecimal(estado.datos().get("monto")));
        String nombre = estado.datos().get("nombre");
        boolean entra = Direccion.valueOf(estado.datos().get("direccion")) == Direccion.ENTRA;
        String movimiento = esGasto(estado)
                ? (entra ? "Aumenta " + monto + " la deuda de " : "Abono de " + monto + " a ") + nombre
                : (entra ? "Entra " + monto + " a " : "Sale " + monto + " de ") + nombre;
        return movimiento + ": " + estado.datos().get("concepto") + ".";
    }

    @Override
    public Resultado responder(Estado estado, String texto, LocalDate hoy) {
        return switch (estado.paso()) {
            case FONDO -> elegirFondo(estado, texto);
            case DIRECCION -> switch (texto) {
                case "1" -> Resultado.seguir(new Estado(MONTO, estado.datos()).con("direccion", Direccion.ENTRA));
                case "2" -> Resultado.seguir(new Estado(MONTO, estado.datos()).con("direccion", Direccion.SALE));
                default -> Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
            };
            case MONTO -> leerMonto(estado, texto, hoy);
            case CONFIRMAR -> switch (texto) {
                case "1" -> guardar(estado);
                case "2" -> Resultado.avisar("Cancelado, no guardé nada.", new Estado(FONDO));
                default -> Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
            };
            default -> switch (texto) {
                case "1" -> Resultado.avisar(resumen(), inicio());
                case "2" -> Resultado.seguir(new Estado(FONDO));
                default -> Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
            };
        };
    }

    private String resumen() {
        FinanzasService.Situacion situacion = finanzasService.situacion();
        String fondos = situacion.fondos().stream().limit(Textos.MAXIMO_OPCIONES)
                .map(fondo -> "\n" + Textos.corto(fondo.getNombre()) + " (" + tipo(fondo.getTipo()) + "): "
                        + Textos.dinero(fondo.getSaldo()))
                .collect(Collectors.joining());
        return "Cálculo actual: " + Textos.dinero(situacion.calculoActual())
                + "\nCálculo total: " + Textos.dinero(situacion.calculoTotal())
                + (fondos.isEmpty() ? "" : "\n" + fondos);
    }

    private Resultado elegirFondo(Estado estado, String texto) {
        OptionalInt elegida = Textos.opcion(texto, estado.opciones().size());
        if (elegida.isEmpty()) {
            return Resultado.avisar(Textos.ELIGE_DE_LA_LISTA, estado);
        }
        return buscar(estado.opciones().get(elegida.getAsInt()))
                .map(fondo -> Resultado.seguir(new Estado(DIRECCION).con("fondo", fondo.getId())
                        .con("nombre", Textos.corto(fondo.getNombre())).con("tipo", fondo.getTipo())))
                .orElseGet(FinanzasBot::yaNoEsta);
    }

    /** Guarda también el día: si se confirma pasada la medianoche, vale cuando se escribió el monto. */
    private Resultado leerMonto(Estado estado, String texto, LocalDate hoy) {
        String[] partes = Textos.enUnaLinea(texto).replaceFirst("^\\$ ", "").split(" ", 2);
        Optional<BigDecimal> monto = Textos.leerDinero(partes[0]).filter(valor -> valor.signum() > 0);
        if (monto.isEmpty() || partes.length < 2) {
            return Resultado.avisar("Escribe primero el monto y después el concepto, por ejemplo: 25000 almuerzo", estado);
        }
        if (partes[1].length() > Textos.LARGO_MAXIMO) {
            return Resultado.avisar("El concepto es muy largo.", estado);
        }
        return Resultado.seguir(new Estado(CONFIRMAR, estado.datos()).con("monto", monto.get().toPlainString())
                .con("concepto", partes[1]).con("dia", hoy));
    }

    private Resultado guardar(Estado estado) {
        long fondoId = estado.numero("fondo");
        if (buscar(fondoId).isEmpty()) {
            return yaNoEsta();
        }
        Movimiento guardado = finanzasService.crearMovimiento(fondoId, LocalDate.parse(estado.datos().get("dia")),
                estado.datos().get("concepto"), new BigDecimal(estado.datos().get("monto")),
                Direccion.valueOf(estado.datos().get("direccion")));
        return new Resultado("Guardado. " + (esGasto(estado) ? "Deuda acumulada: " : "Saldo: ")
                + Textos.dinero(guardado.getFondo().getSaldo()) + ".", new Estado(FONDO), guardado.getId().toString());
    }

    @Override
    public String deshacer(String datos) {
        Long id = Long.valueOf(datos);
        Optional<Fondo> fondo = finanzasService.situacion().fondos().stream()
                .filter(uno -> uno.getMovimientos().stream().anyMatch(movimiento -> movimiento.getId().equals(id)))
                .findFirst();
        if (fondo.isEmpty()) {
            return "Ese movimiento ya no estaba.";
        }
        finanzasService.eliminarMovimiento(id);
        return "Listo, quité el movimiento. " + Textos.corto(fondo.get().getNombre()) + " queda en "
                + Textos.dinero(fondo.get().getSaldo()) + ".";
    }

    private static Resultado yaNoEsta() {
        return Resultado.avisar("Ese fondo ya no existe.", new Estado(FONDO));
    }

    private Optional<Fondo> buscar(long id) {
        return finanzasService.situacion().fondos().stream().filter(fondo -> fondo.getId() == id).findFirst();
    }

    private static boolean esGasto(Estado estado) {
        return TipoFondo.valueOf(estado.datos().get("tipo")).resta();
    }

    private static String tipo(TipoFondo tipo) {
        return switch (tipo) {
            case CUENTA -> "Cuenta";
            case AHORRO -> "Ahorro";
            case GASTOS -> "Gastos";
            case INVERSIONES -> "Inversiones";
        };
    }
}

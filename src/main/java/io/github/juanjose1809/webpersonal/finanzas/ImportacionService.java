package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.RecursoNoEncontradoException;
import io.github.juanjose1809.webpersonal.comun.SolicitudInvalidaException;
import io.github.juanjose1809.webpersonal.comun.Validar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.stream.IntStream;

/**
 * "Importar extractos" de docs/specs/finanzas.md. Mirar las columnas y revisar
 * no guardan nada: solo guardar() cambia el fondo. El archivo nunca se guarda.
 */
@Service
public class ImportacionService {

    static final int LARGO_MAXIMO = 1_000_000;
    static final int MOVIMIENTOS_MAXIMOS = 1000;
    private static final int DIAS_PARECIDO = 2;

    /** NUEVO no está en el fondo; REPETIDO ya está con igual fecha; PARECIDO está con uno o dos días de diferencia. */
    public enum Estado {
        NUEVO, PARECIDO, REPETIDO
    }

    /** ejemplo es lo que trae la segunda fila en esa columna, para reconocerla aunque no tenga título. */
    public record Columna(String nombre, String ejemplo) {
    }

    /** Qué columna del archivo es cada dato, contando desde 0. */
    public record Columnas(Integer fecha, Integer concepto, Integer valor, boolean positivoEntra) {
    }

    public record Leido(int linea, LocalDate fecha, String concepto, BigDecimal monto, Direccion direccion,
                        Estado estado) {
    }

    public record Ilegible(int linea, String motivo) {
    }

    public record Revision(BigDecimal saldoActual, List<Leido> movimientos, List<Ilegible> ilegibles) {
    }

    public record Nuevo(LocalDate fecha, String concepto, BigDecimal monto, Direccion direccion) {
    }

    private final FondoRepository fondoRepository;
    private final FinanzasService finanzasService;
    private final UsuarioActualProvider usuarioActualProvider;

    public ImportacionService(FondoRepository fondoRepository, FinanzasService finanzasService,
                              UsuarioActualProvider usuarioActualProvider) {
        this.fondoRepository = fondoRepository;
        this.finanzasService = finanzasService;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    public List<Columna> columnas(String contenido) {
        List<LectorCsv.Fila> filas = leer(contenido);
        int primera = primeraConColumnas(filas);
        LectorCsv.Fila titulos = filas.get(primera);
        LectorCsv.Fila ejemplo = primera + 1 < filas.size() ? filas.get(primera + 1) : titulos;
        return IntStream.range(0, titulos.ancho())
                .mapToObj(i -> new Columna(titulos.celda(i), ejemplo.celda(i))).toList();
    }

    @Transactional(readOnly = true)
    public Revision revisar(Long fondoId, String contenido, Columnas columnas) {
        Fondo fondo = buscarFondo(fondoId);
        List<LectorCsv.Fila> filas = leer(contenido);
        int primera = primeraConColumnas(filas);
        int ancho = filas.get(primera).ancho();
        validarColumnas(columnas, ancho);

        List<Leido> leidos = new ArrayList<>();
        List<Ilegible> ilegibles = new ArrayList<>();
        for (int i = 0; i < filas.size(); i++) {
            LectorCsv.Fila fila = filas.get(i);
            LocalDate fecha = LectorCsv.fecha(fila.celda(columnas.fecha()));
            BigDecimal valor = LectorCsv.valor(fila.celda(columnas.valor()));
            if (i == primera && fecha == null && valor == null
                    && !LectorCsv.esFechaSinAnio(fila.celda(columnas.fecha()))) {
                continue; // son los títulos
            }
            String motivo = motivoIlegible(fila, ancho, fila.celda(columnas.fecha()), fecha, valor);
            if (motivo != null) {
                ilegibles.add(new Ilegible(fila.linea(), motivo));
                continue;
            }
            String concepto = fila.celda(columnas.concepto());
            if (concepto.length() > Validar.LARGO_TEXTO) {
                concepto = concepto.substring(0, Validar.LARGO_TEXTO);
            }
            leidos.add(new Leido(fila.linea(), fecha, concepto.isEmpty() ? "Sin descripción" : concepto,
                    valor.abs().setScale(2), valor.signum() > 0 == columnas.positivoEntra()
                            ? Direccion.ENTRA : Direccion.SALE, Estado.NUEVO));
        }
        if (leidos.size() > MOVIMIENTOS_MAXIMOS) {
            throw demasiados();
        }
        return new Revision(fondo.getSaldo(), compararConElFondo(leidos, fondo), ilegibles);
    }

    /**
     * Guarda todos los movimientos o ninguno. saldoBanco es lo que muestra el
     * banco: la cantidad inicial del fondo se ajusta para que el saldo sea ese,
     * porque podía incluir ya movimientos anteriores a la creación del fondo.
     */
    @Transactional
    public Fondo guardar(Long fondoId, List<Nuevo> movimientos, BigDecimal saldoBanco) {
        Fondo fondo = buscarFondo(fondoId);
        BigDecimal saldo = Validar.dinero(saldoBanco, "El saldo del banco");
        if (movimientos == null || movimientos.isEmpty()) {
            throw new SolicitudInvalidaException("Marca al menos un movimiento.");
        }
        if (movimientos.size() > MOVIMIENTOS_MAXIMOS) {
            throw demasiados();
        }
        for (Nuevo nuevo : movimientos) {
            finanzasService.agregar(fondo, nuevo.fecha(), nuevo.concepto(), nuevo.monto(), nuevo.direccion());
        }
        fondo.cuadrarSaldo(saldo);
        fondoRepository.flush(); // para que ya tengan id
        return fondo;
    }

    private static String motivoIlegible(LectorCsv.Fila fila, int ancho, String textoFecha, LocalDate fecha,
                                         BigDecimal valor) {
        if (fila.ancho() > ancho) {
            return "Tiene más columnas que el resto.";
        }
        if (LectorCsv.esFechaSinAnio(textoFecha)) {
            return "La fecha no trae el año.";
        }
        if (fecha == null || fecha.getYear() < 1900) {
            return "No se reconoce la fecha.";
        }
        if (valor == null) {
            return "No se reconoce el valor.";
        }
        if (valor.signum() == 0) {
            return "El valor es cero.";
        }
        return null;
    }

    /**
     * Cada movimiento del fondo empareja con uno solo del archivo: si hay dos
     * pasajes iguales y el fondo tiene uno, el otro es nuevo. Primero se buscan
     * los de igual fecha, para que un parecido no le quite la pareja a un repetido.
     */
    private static List<Leido> compararConElFondo(List<Leido> leidos, Fondo fondo) {
        List<Movimiento> sinPareja = new ArrayList<>(fondo.getMovimientos());
        List<Leido> repetidos = marcar(leidos, sinPareja, Estado.REPETIDO,
                (leido, movimiento) -> leido.fecha().equals(movimiento.getFecha()));
        return marcar(repetidos, sinPareja, Estado.PARECIDO, (leido, movimiento) ->
                Math.abs(ChronoUnit.DAYS.between(leido.fecha(), movimiento.getFecha())) <= DIAS_PARECIDO);
    }

    private static List<Leido> marcar(List<Leido> leidos, List<Movimiento> sinPareja, Estado estado,
                                      BiPredicate<Leido, Movimiento> fechaCoincide) {
        List<Leido> marcados = new ArrayList<>();
        for (Leido leido : leidos) {
            Movimiento pareja = leido.estado() != Estado.NUEVO ? null : sinPareja.stream()
                    .filter(movimiento -> movimiento.getDireccion() == leido.direccion()
                            && movimiento.getMonto().compareTo(leido.monto()) == 0
                            && fechaCoincide.test(leido, movimiento))
                    .findFirst().orElse(null);
            if (pareja == null) {
                marcados.add(leido);
            } else {
                sinPareja.remove(pareja);
                marcados.add(new Leido(leido.linea(), leido.fecha(), leido.concepto(), leido.monto(),
                        leido.direccion(), estado));
            }
        }
        return marcados;
    }

    private static List<LectorCsv.Fila> leer(String contenido) {
        if (contenido == null || contenido.isBlank()) {
            throw new SolicitudInvalidaException("El archivo está vacío.");
        }
        if (contenido.length() > LARGO_MAXIMO) {
            throw new SolicitudInvalidaException("El archivo no puede pasar de 1 MB.");
        }
        return LectorCsv.filas(contenido);
    }

    /** Antes pueden venir líneas sueltas, como el título del extracto. */
    private static int primeraConColumnas(List<LectorCsv.Fila> filas) {
        return IntStream.range(0, filas.size())
                .filter(i -> filas.get(i).ancho() >= LectorCsv.COLUMNAS_MINIMAS).findFirst()
                .orElseThrow(() -> new SolicitudInvalidaException(
                        "El archivo no parece un CSV con fecha, descripción y valor."));
    }

    private static void validarColumnas(Columnas columnas, int ancho) {
        if (columnas == null || !existe(columnas.fecha(), ancho) || !existe(columnas.concepto(), ancho)
                || !existe(columnas.valor(), ancho)) {
            throw new SolicitudInvalidaException("Elige las columnas de fecha, descripción y valor.");
        }
        if (columnas.fecha().equals(columnas.concepto()) || columnas.fecha().equals(columnas.valor())
                || columnas.concepto().equals(columnas.valor())) {
            throw new SolicitudInvalidaException("La fecha, la descripción y el valor son columnas distintas.");
        }
    }

    private static boolean existe(Integer columna, int ancho) {
        return columna != null && columna >= 0 && columna < ancho;
    }

    private static SolicitudInvalidaException demasiados() {
        return new SolicitudInvalidaException("Importa máximo 1.000 movimientos a la vez.");
    }

    private Fondo buscarFondo(Long id) {
        return fondoRepository.findByIdAndUsuarioId(id, usuarioActualProvider.obtener().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Fondo no encontrado."));
    }
}

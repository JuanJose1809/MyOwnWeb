package io.github.juanjose1809.webpersonal.inicio;

import io.github.juanjose1809.webpersonal.finanzas.FinanzasService;
import io.github.juanjose1809.webpersonal.finanzas.Fondo;
import io.github.juanjose1809.webpersonal.habitos.EstadoMarca;
import io.github.juanjose1809.webpersonal.habitos.Habito;
import io.github.juanjose1809.webpersonal.habitos.HabitoService;
import io.github.juanjose1809.webpersonal.habitos.TipoHabito;
import io.github.juanjose1809.webpersonal.pendientes.CalendarioService;
import io.github.juanjose1809.webpersonal.pendientes.ListaPendientes;
import io.github.juanjose1809.webpersonal.pendientes.Pendiente;
import io.github.juanjose1809.webpersonal.pendientes.PendienteConFecha;
import io.github.juanjose1809.webpersonal.pendientes.PendienteService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Reglas de docs/specs/inicio.md. Solo junta lo que dan los servicios de cada
 * módulo, que ya filtran por el usuario de la sesión: aquí no se consulta la base.
 */
@Service
public class InicioService {

    /** Regla 5: hasta cuántos días después de hoy un pendiente es cercano. */
    static final int DIAS_CERCANOS = 7;

    private final HabitoService habitoService;
    private final CalendarioService calendarioService;
    private final PendienteService pendienteService;
    private final FinanzasService finanzasService;
    private final Clock reloj;

    public InicioService(HabitoService habitoService, CalendarioService calendarioService,
                         PendienteService pendienteService, FinanzasService finanzasService, Clock reloj) {
        this.habitoService = habitoService;
        this.calendarioService = calendarioService;
        this.pendienteService = pendienteService;
        this.finanzasService = finanzasService;
        this.reloj = reloj;
    }

    public record Inicio(LocalDate hoy, HabitosDeHoy habitos, List<PendienteConFecha> atrasados,
                         List<PendienteConFecha> cercanos, List<Pendiente> pagos, BigDecimal totalPagos,
                         List<Pendiente> cortoPlazo, List<Fondo> fondos) {
    }

    /** Si guardada es false, el mes no tiene hoja todavía y los hábitos van sin id. */
    public record HabitosDeHoy(boolean guardada, int totalDiarios, List<Habito> porMarcar) {
    }

    @Transactional(readOnly = true)
    public Inicio ver() {
        LocalDate hoy = LocalDate.now(reloj);
        List<PendienteConFecha> sinTachar = calendarioService.listar(null, hoy.plusDays(DIAS_CERCANOS)).stream()
                .filter(pendiente -> !pendiente.isBorrado())
                .toList();
        List<Pendiente> sinFecha = pendienteService.listar();
        List<Pendiente> pagos = sinTacharDe(sinFecha, ListaPendientes.COMPRAS);
        return new Inicio(hoy, habitosDe(hoy),
                sinTachar.stream().filter(pendiente -> pendiente.getFecha().isBefore(hoy)).toList(),
                sinTachar.stream().filter(pendiente -> !pendiente.getFecha().isBefore(hoy)).toList(),
                pagos, pagos.stream().map(Pendiente::getPrecio).reduce(BigDecimal.ZERO, BigDecimal::add),
                sinTacharDe(sinFecha, ListaPendientes.CP), finanzasService.situacion().fondos());
    }

    private static List<Pendiente> sinTacharDe(List<Pendiente> pendientes, ListaPendientes lista) {
        return pendientes.stream()
                .filter(pendiente -> pendiente.getLista() == lista && !pendiente.isBorrado())
                .toList();
    }

    /** Regla 7: los diarios con la casilla de hoy vacía. */
    private HabitosDeHoy habitosDe(LocalDate hoy) {
        HabitoService.Hoja hoja = habitoService.ver(YearMonth.from(hoy));
        List<Habito> diarios = hoja.habitos().stream()
                .filter(habito -> habito.getTipo() == TipoHabito.DIARIO)
                .toList();
        return new HabitosDeHoy(hoja.guardada(), diarios.size(), diarios.stream()
                .filter(habito -> habito.estadoDe(hoy.getDayOfMonth()) == EstadoMarca.VACIO)
                .toList());
    }
}

package io.github.juanjose1809.webpersonal.inicio;

import io.github.juanjose1809.webpersonal.finanzas.TipoFondo;
import io.github.juanjose1809.webpersonal.pendientes.PendienteConFecha;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Solo lee. Marcar y tachar se hace en los endpoints de cada módulo. */
@RestController
@RequestMapping("/api/inicio")
public class InicioController {

    public record HabitoResponse(Long id, String nombre) {
    }

    /** casilla es la de hoy en la hoja de ese mes. */
    public record HabitosResponse(String mes, int casilla, boolean guardada, int totalDiarios,
                                  List<HabitoResponse> porMarcar) {
    }

    public record PendienteResponse(Long id, LocalDate fecha, String concepto, int urgencia) {

        static PendienteResponse de(PendienteConFecha pendiente) {
            return new PendienteResponse(pendiente.getId(), pendiente.getFecha(), pendiente.getConcepto(),
                    pendiente.getUrgencia());
        }
    }

    public record PagoResponse(Long id, String texto, BigDecimal precio) {
    }

    public record PagosResponse(BigDecimal total, List<PagoResponse> lista) {
    }

    public record CortoPlazoResponse(Long id, String texto) {
    }

    public record FondoResponse(TipoFondo tipo, String nombre, BigDecimal saldo) {
    }

    public record InicioResponse(LocalDate hoy, HabitosResponse habitos, List<PendienteResponse> atrasados,
                                 List<PendienteResponse> cercanos, PagosResponse pagos,
                                 List<CortoPlazoResponse> cortoPlazo, List<FondoResponse> fondos) {
    }

    private final InicioService inicioService;

    public InicioController(InicioService inicioService) {
        this.inicioService = inicioService;
    }

    @GetMapping
    public InicioResponse ver() {
        InicioService.Inicio inicio = inicioService.ver();
        InicioService.HabitosDeHoy habitos = inicio.habitos();
        return new InicioResponse(inicio.hoy(),
                new HabitosResponse(YearMonth.from(inicio.hoy()).toString(), inicio.hoy().getDayOfMonth(),
                        habitos.guardada(), habitos.totalDiarios(), habitos.porMarcar().stream()
                        .map(habito -> new HabitoResponse(habito.getId(), habito.getNombre())).toList()),
                inicio.atrasados().stream().map(PendienteResponse::de).toList(),
                inicio.cercanos().stream().map(PendienteResponse::de).toList(),
                new PagosResponse(inicio.totalPagos(), inicio.pagos().stream()
                        .map(pago -> new PagoResponse(pago.getId(), pago.getTexto(), pago.getPrecio())).toList()),
                inicio.cortoPlazo().stream()
                        .map(pendiente -> new CortoPlazoResponse(pendiente.getId(), pendiente.getTexto())).toList(),
                inicio.fondos().stream()
                        .map(fondo -> new FondoResponse(fondo.getTipo(), fondo.getNombre(), fondo.getSaldo())).toList());
    }
}

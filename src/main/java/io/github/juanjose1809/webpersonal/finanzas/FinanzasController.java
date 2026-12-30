package io.github.juanjose1809.webpersonal.finanzas;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/finanzas")
public class FinanzasController {

    public record MovimientoResponse(Long id, LocalDate fecha, String concepto, BigDecimal monto,
                                     Direccion direccion) {

        static MovimientoResponse de(Movimiento movimiento) {
            return new MovimientoResponse(movimiento.getId(), movimiento.getFecha(), movimiento.getConcepto(),
                    movimiento.getMonto(), movimiento.getDireccion());
        }
    }

    public record FondoResponse(Long id, TipoFondo tipo, String nombre, BigDecimal saldo,
                                List<MovimientoResponse> movimientos) {

        static FondoResponse de(Fondo fondo) {
            return new FondoResponse(fondo.getId(), fondo.getTipo(), fondo.getNombre(), fondo.getSaldo(),
                    fondo.getMovimientos().stream().map(MovimientoResponse::de).toList());
        }
    }

    public record PersonaResponse(Long id, String nombre, boolean pagado, BigDecimal debe) {
    }

    public record DeudaResponse(Long id, LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo,
                                int participantes, BigDecimal porPersona, BigDecimal porCobrar, BigDecimal miParte,
                                List<PersonaResponse> personas) {

        static DeudaResponse de(Deuda deuda) {
            return new DeudaResponse(deuda.getId(), deuda.getFecha(), deuda.getMontoTotal(), deuda.isMeIncluyo(),
                    deuda.getParticipantes(), deuda.getPorPersona(), deuda.getPorCobrar(), deuda.getMiParte(),
                    deuda.getPersonas().stream()
                            .map(p -> new PersonaResponse(p.getId(), p.getNombre(), p.isPagado(), p.getDebe()))
                            .toList());
        }
    }

    public record SituacionResponse(BigDecimal calculoActual, BigDecimal calculoTotal, List<FondoResponse> fondos,
                                    List<DeudaResponse> deudas) {
    }

    public record FondoRequest(TipoFondo tipo, String nombre, BigDecimal cantidad) {
    }

    public record MovimientoRequest(LocalDate fecha, String concepto, BigDecimal monto, Direccion direccion) {
    }

    public record DeudaRequest(LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo, List<String> personas) {
    }

    public record AjusteRequest(Operacion operacion, BigDecimal monto) {
    }

    private final FinanzasService finanzasService;

    public FinanzasController(FinanzasService finanzasService) {
        this.finanzasService = finanzasService;
    }

    @GetMapping
    public SituacionResponse situacion() {
        FinanzasService.Situacion situacion = finanzasService.situacion();
        return new SituacionResponse(situacion.calculoActual(), situacion.calculoTotal(),
                situacion.fondos().stream().map(FondoResponse::de).toList(),
                situacion.deudas().stream().map(DeudaResponse::de).toList());
    }

    @PostMapping("/fondos")
    @ResponseStatus(HttpStatus.CREATED)
    public FondoResponse crearFondo(@RequestBody FondoRequest solicitud) {
        return FondoResponse.de(finanzasService.crearFondo(
                solicitud.tipo(), solicitud.nombre(), solicitud.cantidad()));
    }

    @DeleteMapping("/fondos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarFondo(@PathVariable Long id) {
        finanzasService.eliminarFondo(id);
    }

    @PostMapping("/fondos/{id}/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoResponse crearMovimiento(@PathVariable Long id, @RequestBody MovimientoRequest solicitud) {
        return MovimientoResponse.de(finanzasService.crearMovimiento(id, solicitud.fecha(), solicitud.concepto(),
                solicitud.monto(), solicitud.direccion()));
    }

    @DeleteMapping("/movimientos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarMovimiento(@PathVariable Long id) {
        finanzasService.eliminarMovimiento(id);
    }

    @PostMapping("/deudas")
    @ResponseStatus(HttpStatus.CREATED)
    public DeudaResponse crearDeuda(@RequestBody DeudaRequest solicitud) {
        return DeudaResponse.de(finanzasService.crearDeuda(solicitud.fecha(), solicitud.montoTotal(),
                solicitud.meIncluyo(), solicitud.personas()));
    }

    @DeleteMapping("/deudas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarDeuda(@PathVariable Long id) {
        finanzasService.eliminarDeuda(id);
    }

    @PutMapping("/personas/{id}/pagado")
    public DeudaResponse pagado(@PathVariable Long id) {
        return DeudaResponse.de(finanzasService.cambiarPagado(id, true));
    }

    @DeleteMapping("/personas/{id}/pagado")
    public DeudaResponse quitarPagado(@PathVariable Long id) {
        return DeudaResponse.de(finanzasService.cambiarPagado(id, false));
    }

    @PostMapping("/personas/{id}/ajustes")
    public DeudaResponse ajustar(@PathVariable Long id, @RequestBody AjusteRequest solicitud) {
        return DeudaResponse.de(finanzasService.ajustarDeuda(id, solicitud.operacion(), solicitud.monto()));
    }
}

package io.github.juanjose1809.webpersonal.pendientes;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/pendientes/con-fecha")
public class CalendarioController {

    public record AgregarRequest(LocalDate fecha, String concepto, Integer urgencia) {
    }

    public record EditarRequest(String concepto, Integer urgencia) {
    }

    private final CalendarioService calendarioService;

    public CalendarioController(CalendarioService calendarioService) {
        this.calendarioService = calendarioService;
    }

    @GetMapping
    public List<PendienteConFechaResponse> listar(@RequestParam(required = false) LocalDate desde,
                                                  @RequestParam(required = false) LocalDate hasta) {
        return calendarioService.listar(desde, hasta).stream().map(PendienteConFechaResponse::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PendienteConFechaResponse agregar(@RequestBody AgregarRequest solicitud) {
        return PendienteConFechaResponse.de(calendarioService.agregar(
                solicitud.fecha(), solicitud.concepto(), solicitud.urgencia()));
    }

    @PutMapping("/{id}")
    public PendienteConFechaResponse editar(@PathVariable Long id, @RequestBody EditarRequest solicitud) {
        return PendienteConFechaResponse.de(calendarioService.editar(
                id, solicitud.concepto(), solicitud.urgencia()));
    }

    @PutMapping("/{id}/borrado")
    public PendienteConFechaResponse borrar(@PathVariable Long id) {
        return PendienteConFechaResponse.de(calendarioService.cambiarBorrado(id, true));
    }

    @DeleteMapping("/{id}/borrado")
    public PendienteConFechaResponse quitarBorrado(@PathVariable Long id) {
        return PendienteConFechaResponse.de(calendarioService.cambiarBorrado(id, false));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        calendarioService.eliminar(id);
    }
}

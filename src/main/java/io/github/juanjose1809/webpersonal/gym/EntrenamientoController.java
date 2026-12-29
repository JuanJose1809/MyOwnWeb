package io.github.juanjose1809.webpersonal.gym;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/gym")
public class EntrenamientoController {

    private final EntrenamientoService entrenamientoService;
    private final SerieService serieService;

    public EntrenamientoController(EntrenamientoService entrenamientoService, SerieService serieService) {
        this.entrenamientoService = entrenamientoService;
        this.serieService = serieService;
    }

    @PostMapping("/entrenamientos")
    @ResponseStatus(HttpStatus.CREATED)
    public EntrenamientoResponse crearEntrenamiento(@RequestBody(required = false) CrearEntrenamientoRequest solicitud) {
        LocalDate fecha = solicitud != null ? solicitud.fecha() : null;
        Entrenamiento entrenamiento = entrenamientoService.crear(fecha);
        return EntrenamientoResponse.de(entrenamiento, List.of());
    }

    @PostMapping("/entrenamientos/{id}/series")
    @ResponseStatus(HttpStatus.CREATED)
    public SerieResponse crearSerie(@PathVariable Long id, @RequestBody CrearSerieRequest solicitud) {
        Serie serie = serieService.crear(id, solicitud.ejercicioId(), solicitud.peso());
        return SerieResponse.de(serie);
    }

    @GetMapping("/historial")
    public List<EntrenamientoResponse> historial(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return entrenamientoService.listarHistorial(desde, hasta).stream()
                .map(EntrenamientoResponse::de)
                .toList();
    }
}

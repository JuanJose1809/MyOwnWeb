package io.github.juanjose1809.webpersonal.gym;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    /**
     * Regla 15: solo hay un entrenamiento por usuario y fecha. Responde 201 si
     * tuvo que crearlo y 200 si ya existía.
     */
    @PostMapping("/entrenamientos")
    public ResponseEntity<EntrenamientoResponse> obtenerOCrearEntrenamiento(
            @RequestBody(required = false) CrearEntrenamientoRequest solicitud) {
        LocalDate fecha = solicitud != null ? solicitud.fecha() : null;
        EntrenamientoService.EntrenamientoObtenido resultado = entrenamientoService.obtenerOCrear(fecha);
        EntrenamientoResponse cuerpo = EntrenamientoResponse.de(resultado.entrenamiento(),
                resultado.series().stream().map(SerieResponse::de).toList());
        return ResponseEntity
                .status(resultado.creado() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(cuerpo);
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

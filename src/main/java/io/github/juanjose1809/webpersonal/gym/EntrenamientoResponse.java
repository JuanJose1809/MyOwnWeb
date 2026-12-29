package io.github.juanjose1809.webpersonal.gym;

import java.time.LocalDate;
import java.util.List;

public record EntrenamientoResponse(Long id, LocalDate fecha, List<SerieResponse> series) {

    static EntrenamientoResponse de(Entrenamiento entrenamiento, List<SerieResponse> series) {
        return new EntrenamientoResponse(entrenamiento.getId(), entrenamiento.getFecha(), series);
    }

    static EntrenamientoResponse de(EntrenamientoService.EntrenamientoConSeries entrenamiento) {
        List<SerieResponse> series = entrenamiento.series().stream().map(SerieResponse::de).toList();
        return new EntrenamientoResponse(entrenamiento.entrenamientoId(), entrenamiento.fecha(), series);
    }
}

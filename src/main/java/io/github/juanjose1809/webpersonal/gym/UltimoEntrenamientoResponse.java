package io.github.juanjose1809.webpersonal.gym;

import java.time.LocalDate;
import java.util.List;

public record UltimoEntrenamientoResponse(LocalDate fecha, List<SerieDeUltimoEntrenamientoResponse> series) {

    static UltimoEntrenamientoResponse de(EntrenamientoService.UltimoEntrenamientoGrupoMuscular ultimo) {
        List<SerieDeUltimoEntrenamientoResponse> series = ultimo.series().stream()
                .map(SerieDeUltimoEntrenamientoResponse::de)
                .toList();
        return new UltimoEntrenamientoResponse(ultimo.fecha(), series);
    }
}

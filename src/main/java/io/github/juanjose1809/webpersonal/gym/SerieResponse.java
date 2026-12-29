package io.github.juanjose1809.webpersonal.gym;

import java.math.BigDecimal;

public record SerieResponse(Long id, Long ejercicioId, String ejercicioNombre, BigDecimal peso) {

    static SerieResponse de(Serie serie) {
        return new SerieResponse(serie.getId(), serie.getEjercicio().getId(), serie.getEjercicio().getNombre(),
                serie.getPeso());
    }

    static SerieResponse de(EntrenamientoService.SerieDeEntrenamiento serie) {
        return new SerieResponse(serie.serieId(), serie.ejercicioId(), serie.ejercicioNombre(), serie.peso());
    }
}

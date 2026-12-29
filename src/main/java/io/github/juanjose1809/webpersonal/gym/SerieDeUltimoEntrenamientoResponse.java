package io.github.juanjose1809.webpersonal.gym;

import java.math.BigDecimal;

public record SerieDeUltimoEntrenamientoResponse(String ejercicio, BigDecimal peso) {

    static SerieDeUltimoEntrenamientoResponse de(EntrenamientoService.SerieDelUltimoEntrenamiento serie) {
        return new SerieDeUltimoEntrenamientoResponse(serie.ejercicio(), serie.peso());
    }
}

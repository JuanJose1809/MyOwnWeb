package io.github.juanjose1809.webpersonal.gym;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Catálogo de grupos musculares fijo (ejemplos de VISION.md); si JuanJo
 * quiere otros nombres, se ajusta esta lista. La siembra de usuarios (cuenta
 * demo) la maneja ahora el paquete auth.
 */
@Component
public class GymDatosIniciales implements CommandLineRunner {

    private static final List<String> GRUPOS_MUSCULARES = List.of(
            "Pierna", "Pecho", "Espalda", "Hombro", "Brazo", "Abdomen");

    private final GrupoMuscularRepository grupoMuscularRepository;

    public GymDatosIniciales(GrupoMuscularRepository grupoMuscularRepository) {
        this.grupoMuscularRepository = grupoMuscularRepository;
    }

    @Override
    public void run(String... args) {
        if (grupoMuscularRepository.count() == 0) {
            GRUPOS_MUSCULARES.forEach(nombre -> grupoMuscularRepository.save(new GrupoMuscular(nombre)));
        }
    }
}

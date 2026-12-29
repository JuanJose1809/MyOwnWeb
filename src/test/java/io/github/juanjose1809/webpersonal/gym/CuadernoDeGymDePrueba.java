package io.github.juanjose1809.webpersonal.gym;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;

/**
 * Anota un entrenamiento usando los servicios directamente, sin pasar por la
 * API. Así un test puede darle datos a la cuenta demo, que por la API no puede
 * escribir.
 */
public class CuadernoDeGymDePrueba {

    private final GrupoMuscularRepository grupoMuscularRepository;
    private final EjercicioService ejercicioService;
    private final EntrenamientoService entrenamientoService;
    private final SerieService serieService;

    public CuadernoDeGymDePrueba(GrupoMuscularRepository grupoMuscularRepository, EjercicioService ejercicioService,
                                 EntrenamientoService entrenamientoService, SerieService serieService) {
        this.grupoMuscularRepository = grupoMuscularRepository;
        this.ejercicioService = ejercicioService;
        this.entrenamientoService = entrenamientoService;
        this.serieService = serieService;
    }

    public Anotado anotarComo(String nombreUsuario) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(nombreUsuario, null, List.of()));
        try {
            Long grupoId = grupoMuscularRepository.findAll().getFirst().getId();
            Ejercicio ejercicio = ejercicioService.crear("Ejercicio de prueba " + System.nanoTime(), grupoId);
            Entrenamiento entrenamiento = entrenamientoService.obtenerOCrear(null).entrenamiento();
            Serie serie = serieService.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));
            return new Anotado(grupoId, ejercicio.getId(), entrenamiento.getId(), serie.getId());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    public record Anotado(Long grupoId, Long ejercicioId, Long entrenamientoId, Long serieId) {
    }
}

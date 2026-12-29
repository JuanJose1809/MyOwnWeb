package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioDatosIniciales;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Regla 15 de docs/specs/login.md: entrenamientos inventados para la cuenta
 * demo. Solo los crea si la demo no tiene ninguno; nunca borra ni cambia lo que
 * ya haya. Usa los repositorios porque aquí no hay una sesión iniciada.
 */
@Component
public class DemoGymDatosIniciales {

    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");

    private record EjercicioInventado(String grupo, String nombre, List<Integer> pesos) {
    }

    private record DiaInventado(int haceDias, List<EjercicioInventado> ejercicios) {
    }

    private static final List<DiaInventado> DIAS = List.of(
            new DiaInventado(12, List.of(
                    new EjercicioInventado("Pierna", "Sentadilla", List.of(95, 115, 115)),
                    new EjercicioInventado("Pierna", "Prensa", List.of(180, 200)))),
            new DiaInventado(10, List.of(
                    new EjercicioInventado("Pecho", "Press banca", List.of(75, 85, 85)),
                    new EjercicioInventado("Hombro", "Press militar", List.of(45, 50)))),
            new DiaInventado(8, List.of(
                    new EjercicioInventado("Espalda", "Remo con barra", List.of(70, 80, 80)),
                    new EjercicioInventado("Brazo", "Curl con barra", List.of(40, 45)))),
            new DiaInventado(5, List.of(
                    new EjercicioInventado("Pierna", "Sentadilla", List.of(105, 120, 125)),
                    new EjercicioInventado("Abdomen", "Crunch en polea", List.of(50, 60)))),
            new DiaInventado(3, List.of(
                    new EjercicioInventado("Pecho", "Press banca", List.of(80, 90, 90)),
                    new EjercicioInventado("Hombro", "Press militar", List.of(50, 55)))),
            new DiaInventado(1, List.of(
                    new EjercicioInventado("Espalda", "Remo con barra", List.of(75, 85, 90)),
                    new EjercicioInventado("Brazo", "Curl con barra", List.of(45, 50)))));

    private final UsuarioRepository usuarioRepository;
    private final GrupoMuscularRepository grupoMuscularRepository;
    private final EjercicioRepository ejercicioRepository;
    private final EntrenamientoRepository entrenamientoRepository;
    private final SerieRepository serieRepository;

    public DemoGymDatosIniciales(UsuarioRepository usuarioRepository,
                                  GrupoMuscularRepository grupoMuscularRepository,
                                  EjercicioRepository ejercicioRepository,
                                  EntrenamientoRepository entrenamientoRepository,
                                  SerieRepository serieRepository) {
        this.usuarioRepository = usuarioRepository;
        this.grupoMuscularRepository = grupoMuscularRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.entrenamientoRepository = entrenamientoRepository;
        this.serieRepository = serieRepository;
    }

    /** Espera a que la aplicación esté lista: para entonces ya existen la cuenta demo y los grupos. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void sembrar() {
        usuarioRepository.findByNombreUsuario(UsuarioDatosIniciales.USUARIO_DEMO)
                .filter(Usuario::isEsDemo)
                .filter(demo -> !entrenamientoRepository.existsByUsuarioId(demo.getId()))
                .ifPresent(this::crearEntrenamientos);
    }

    private void crearEntrenamientos(Usuario demo) {
        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        for (DiaInventado dia : DIAS) {
            Entrenamiento entrenamiento = entrenamientoRepository.save(
                    new Entrenamiento(demo, hoy.minusDays(dia.haceDias())));
            for (EjercicioInventado inventado : dia.ejercicios()) {
                Ejercicio ejercicio = buscarOCrear(demo, inventado);
                int orden = 1;
                for (int peso : inventado.pesos()) {
                    serieRepository.save(new Serie(entrenamiento, ejercicio, BigDecimal.valueOf(peso), orden));
                    orden++;
                }
            }
        }
    }

    private Ejercicio buscarOCrear(Usuario demo, EjercicioInventado inventado) {
        String normalizado = EjercicioService.normalizar(inventado.nombre());
        return ejercicioRepository.findByUsuarioIdAndNombreNormalizado(demo.getId(), normalizado)
                .orElseGet(() -> {
                    GrupoMuscular grupo = grupoMuscularRepository.findByNombre(inventado.grupo())
                            .orElseThrow(() -> new IllegalStateException(
                                    "Falta el grupo muscular " + inventado.grupo()));
                    return ejercicioRepository.save(new Ejercicio(demo, inventado.nombre(), normalizado, grupo));
                });
    }
}

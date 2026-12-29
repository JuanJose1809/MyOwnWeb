package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioRegistrado;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Regla 14 de gym.md: cada cuenta nueva empieza con la misma lista de ejercicios
 * comunes. Las cuentas que ya existían no la reciben (decisión de JuanJo).
 */
@Component
public class EjerciciosIniciales {

    private static final Map<String, List<String>> POR_GRUPO = Map.of(
            "Pierna", List.of("Sentadilla", "Prensa", "Peso muerto rumano", "Extensión de cuádriceps",
                    "Curl femoral", "Elevación de talones"),
            "Pecho", List.of("Press banca", "Press inclinado", "Aperturas", "Fondos"),
            "Espalda", List.of("Jalón al pecho", "Remo con barra", "Remo en polea", "Dominadas"),
            "Hombro", List.of("Press militar", "Elevaciones laterales", "Pájaros", "Face pull"),
            "Brazo", List.of("Curl con barra", "Curl martillo", "Extensión de tríceps en polea", "Press francés"),
            "Abdomen", List.of("Crunch en polea", "Elevación de piernas", "Crunch en máquina"));

    private final EjercicioRepository ejercicioRepository;
    private final GrupoMuscularRepository grupoMuscularRepository;

    public EjerciciosIniciales(EjercicioRepository ejercicioRepository,
                                GrupoMuscularRepository grupoMuscularRepository) {
        this.ejercicioRepository = ejercicioRepository;
        this.grupoMuscularRepository = grupoMuscularRepository;
    }

    /**
     * Usa el usuario del aviso y no el de la sesión, porque al registrarse
     * todavía no hay sesión iniciada.
     */
    @EventListener
    public void alRegistrarse(UsuarioRegistrado aviso) {
        Usuario usuario = aviso.usuario();
        POR_GRUPO.forEach((nombreGrupo, ejercicios) -> {
            GrupoMuscular grupo = grupoMuscularRepository.findByNombre(nombreGrupo)
                    .orElseThrow(() -> new IllegalStateException("Falta el grupo muscular " + nombreGrupo));
            ejercicios.forEach(nombre -> ejercicioRepository.save(
                    new Ejercicio(usuario, nombre, EjercicioService.normalizar(nombre), grupo)));
        });
    }
}

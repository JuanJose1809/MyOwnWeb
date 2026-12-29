package io.github.juanjose1809.webpersonal.gym;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class EjercicioService {

    private final EjercicioRepository ejercicioRepository;
    private final GrupoMuscularRepository grupoMuscularRepository;

    public EjercicioService(EjercicioRepository ejercicioRepository,
                             GrupoMuscularRepository grupoMuscularRepository) {
        this.ejercicioRepository = ejercicioRepository;
        this.grupoMuscularRepository = grupoMuscularRepository;
    }

    /**
     * Regla 10: el nombre se normaliza (minúsculas, espacios recortados) antes de
     * comparar. Si ya existe un ejercicio igual, se devuelve ese en vez de crear otro;
     * si ese existente estaba desactivado (regla 11), se reactiva, porque el usuario
     * lo está pidiendo de vuelta.
     */
    @Transactional
    public Ejercicio crear(String nombre, Long grupoMuscularId) {
        if (nombre == null || nombre.isBlank()) {
            throw new SolicitudInvalidaException("El nombre del ejercicio es obligatorio.");
        }
        String nombreNormalizado = normalizar(nombre);

        return ejercicioRepository.findByNombreNormalizado(nombreNormalizado)
                .map(existente -> {
                    if (!existente.isActivo()) {
                        existente.activar();
                    }
                    return existente;
                })
                .orElseGet(() -> {
                    GrupoMuscular grupoMuscular = grupoMuscularRepository.findById(grupoMuscularId)
                            .orElseThrow(() -> new RecursoNoEncontradoException("Grupo muscular no encontrado."));
                    return ejercicioRepository.save(new Ejercicio(nombre.strip(), nombreNormalizado, grupoMuscular));
                });
    }

    public List<Ejercicio> listarActivos(Long grupoMuscularId) {
        if (grupoMuscularId != null) {
            return ejercicioRepository.findByActivoTrueAndGrupoMuscularId(grupoMuscularId);
        }
        return ejercicioRepository.findByActivoTrue();
    }

    @Transactional
    public void desactivar(Long id) {
        Ejercicio ejercicio = ejercicioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado."));
        ejercicio.desactivar();
    }

    static String normalizar(String nombre) {
        return nombre.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}

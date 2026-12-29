package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class EjercicioService {

    private final EjercicioRepository ejercicioRepository;
    private final GrupoMuscularRepository grupoMuscularRepository;
    private final UsuarioActualProvider usuarioActualProvider;

    public EjercicioService(EjercicioRepository ejercicioRepository,
                             GrupoMuscularRepository grupoMuscularRepository,
                             UsuarioActualProvider usuarioActualProvider) {
        this.ejercicioRepository = ejercicioRepository;
        this.grupoMuscularRepository = grupoMuscularRepository;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    /**
     * Regla 10: el nombre se normaliza (minúsculas, espacios recortados) antes de
     * comparar, solo contra los ejercicios de ese usuario. Si ya existe uno igual,
     * se devuelve ese en vez de crear otro; si estaba desactivado (regla 11), se
     * reactiva, porque el usuario lo está pidiendo de vuelta.
     */
    @Transactional
    public Ejercicio crear(String nombre, Long grupoMuscularId) {
        if (nombre == null || nombre.isBlank()) {
            throw new SolicitudInvalidaException("El nombre del ejercicio es obligatorio.");
        }
        String nombreNormalizado = normalizar(nombre);

        Usuario usuario = usuarioActualProvider.obtener();

        return ejercicioRepository.findByUsuarioIdAndNombreNormalizado(usuario.getId(), nombreNormalizado)
                .map(existente -> {
                    if (!existente.isActivo()) {
                        existente.activar();
                    }
                    return existente;
                })
                .orElseGet(() -> {
                    GrupoMuscular grupoMuscular = grupoMuscularRepository.findById(grupoMuscularId)
                            .orElseThrow(() -> new RecursoNoEncontradoException("Grupo muscular no encontrado."));
                    return ejercicioRepository.save(
                            new Ejercicio(usuario, nombre.strip(), nombreNormalizado, grupoMuscular));
                });
    }

    public List<Ejercicio> listarActivos(Long grupoMuscularId) {
        Long usuarioId = usuarioActualProvider.obtener().getId();
        if (grupoMuscularId != null) {
            return ejercicioRepository.findByUsuarioIdAndActivoTrueAndGrupoMuscularId(usuarioId, grupoMuscularId);
        }
        return ejercicioRepository.findByUsuarioIdAndActivoTrue(usuarioId);
    }

    @Transactional
    public void desactivar(Long id) {
        Ejercicio ejercicio = ejercicioRepository.findByIdAndUsuarioId(id, usuarioActualProvider.obtener().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado."));
        ejercicio.desactivar();
    }

    static String normalizar(String nombre) {
        return nombre.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}

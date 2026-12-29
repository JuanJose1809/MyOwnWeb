package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class SerieService {

    private final SerieRepository serieRepository;
    private final EntrenamientoRepository entrenamientoRepository;
    private final EjercicioRepository ejercicioRepository;
    private final UsuarioActualProvider usuarioActualProvider;

    public SerieService(SerieRepository serieRepository,
                         EntrenamientoRepository entrenamientoRepository,
                         EjercicioRepository ejercicioRepository,
                         UsuarioActualProvider usuarioActualProvider) {
        this.serieRepository = serieRepository;
        this.entrenamientoRepository = entrenamientoRepository;
        this.ejercicioRepository = ejercicioRepository;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    @Transactional
    public Serie crear(Long entrenamientoId, Long ejercicioId, BigDecimal peso) {
        validarPeso(peso);
        Entrenamiento entrenamiento = buscarEntrenamientoDelUsuarioActual(entrenamientoId);
        Ejercicio ejercicio = buscarEjercicioActivo(ejercicioId);
        return serieRepository.save(new Serie(entrenamiento, ejercicio, peso));
    }

    /**
     * Regla 6: un registro se puede corregir. Ambos campos son opcionales para
     * poder corregir solo el peso o solo el ejercicio.
     */
    @Transactional
    public Serie corregir(Long serieId, Long nuevoEjercicioId, BigDecimal nuevoPeso) {
        Serie serie = buscarSerieDelUsuarioActual(serieId);
        if (nuevoPeso != null) {
            validarPeso(nuevoPeso);
            serie.setPeso(nuevoPeso);
        }
        if (nuevoEjercicioId != null) {
            serie.setEjercicio(buscarEjercicioActivo(nuevoEjercicioId));
        }
        return serie;
    }

    /**
     * Si al borrar la serie el entrenamiento se queda sin ninguna, el
     * entrenamiento también se borra en vez de quedar como una fecha vacía
     * en el historial.
     */
    @Transactional
    public void borrar(Long serieId) {
        Serie serie = buscarSerieDelUsuarioActual(serieId);
        Entrenamiento entrenamiento = serie.getEntrenamiento();
        serieRepository.delete(serie);
        if (serieRepository.findByEntrenamientoId(entrenamiento.getId()).isEmpty()) {
            entrenamientoRepository.delete(entrenamiento);
        }
    }

    private void validarPeso(BigDecimal peso) {
        if (peso == null || peso.compareTo(BigDecimal.ZERO) < 0) {
            throw new SolicitudInvalidaException("El peso debe ser 0 o mayor.");
        }
    }

    private Ejercicio buscarEjercicioActivo(Long ejercicioId) {
        return ejercicioRepository.findById(ejercicioId)
                .filter(Ejercicio::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado."));
    }

    private Entrenamiento buscarEntrenamientoDelUsuarioActual(Long entrenamientoId) {
        Long usuarioId = usuarioActualProvider.obtener().getId();
        Entrenamiento entrenamiento = entrenamientoRepository.findById(entrenamientoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Entrenamiento no encontrado."));
        if (!entrenamiento.getUsuario().getId().equals(usuarioId)) {
            throw new RecursoNoEncontradoException("Entrenamiento no encontrado.");
        }
        return entrenamiento;
    }

    private Serie buscarSerieDelUsuarioActual(Long serieId) {
        Long usuarioId = usuarioActualProvider.obtener().getId();
        Serie serie = serieRepository.findById(serieId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Serie no encontrada."));
        if (!serie.getEntrenamiento().getUsuario().getId().equals(usuarioId)) {
            throw new RecursoNoEncontradoException("Serie no encontrada.");
        }
        return serie;
    }
}

package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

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

    /** Regla 16: la serie nueva queda de última entre las de su ejercicio ese día. */
    @Transactional
    public Serie crear(Long entrenamientoId, Long ejercicioId, BigDecimal peso) {
        validarPeso(peso);
        Entrenamiento entrenamiento = bloquearEntrenamientoDelUsuarioActual(entrenamientoId);
        Ejercicio ejercicio = buscarEjercicioActivoDelUsuarioActual(ejercicioId);
        int orden = serieRepository.ultimoOrden(entrenamientoId, ejercicioId) + 1;
        return serieRepository.save(new Serie(entrenamiento, ejercicio, peso, orden));
    }

    /**
     * Regla 6: un registro se puede corregir. Ambos campos son opcionales para
     * poder corregir solo el peso o solo el ejercicio. Regla 16: si cambia de
     * ejercicio, queda de última en el nuevo y el anterior se renumera.
     */
    @Transactional
    public Serie corregir(Long serieId, Long nuevoEjercicioId, BigDecimal nuevoPeso) {
        Serie serie = buscarSerieDelUsuarioActual(serieId);
        if (nuevoPeso != null) {
            validarPeso(nuevoPeso);
            serie.setPeso(nuevoPeso);
        }
        if (nuevoEjercicioId != null) {
            Ejercicio nuevo = buscarEjercicioActivoDelUsuarioActual(nuevoEjercicioId);
            Long anteriorId = serie.getEjercicio().getId();
            if (!nuevo.getId().equals(anteriorId)) {
                Long entrenamientoId = serie.getEntrenamiento().getId();
                serie.setOrden(serieRepository.ultimoOrden(entrenamientoId, nuevo.getId()) + 1);
                serie.setEjercicio(nuevo);
                renumerar(entrenamientoId, anteriorId);
            }
        }
        return serie;
    }

    /**
     * Si al borrar la serie el entrenamiento se queda sin ninguna, el
     * entrenamiento también se borra en vez de quedar como una fecha vacía
     * en el historial. Si quedan otras del mismo ejercicio, se renumeran
     * (regla 16) para que no falte ningún número.
     */
    @Transactional
    public void borrar(Long serieId) {
        Serie serie = buscarSerieDelUsuarioActual(serieId);
        Entrenamiento entrenamiento = serie.getEntrenamiento();
        serieRepository.delete(serie);
        if (serieRepository.existsByEntrenamientoId(entrenamiento.getId())) {
            renumerar(entrenamiento.getId(), serie.getEjercicio().getId());
        } else {
            entrenamientoRepository.delete(entrenamiento);
        }
    }

    private void renumerar(Long entrenamientoId, Long ejercicioId) {
        List<Serie> series = serieRepository
                .findByEntrenamientoIdAndEjercicioIdOrderByOrdenAsc(entrenamientoId, ejercicioId);
        for (int i = 0; i < series.size(); i++) {
            series.get(i).setOrden(i + 1);
        }
    }

    private void validarPeso(BigDecimal peso) {
        if (peso == null || peso.compareTo(BigDecimal.ZERO) < 0) {
            throw new SolicitudInvalidaException("El peso debe ser 0 o mayor.");
        }
    }

    private Ejercicio buscarEjercicioActivoDelUsuarioActual(Long ejercicioId) {
        return ejercicioRepository.findByIdAndUsuarioId(ejercicioId, usuarioActualProvider.obtener().getId())
                .filter(Ejercicio::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado."));
    }

    private Entrenamiento bloquearEntrenamientoDelUsuarioActual(Long entrenamientoId) {
        return entrenamientoRepository.bloquear(entrenamientoId, usuarioActualProvider.obtener().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Entrenamiento no encontrado."));
    }

    /**
     * Bloquea primero el entrenamiento y después lee la serie, para no trabajar
     * con un número que otra petición esté cambiando en ese momento.
     */
    private Serie buscarSerieDelUsuarioActual(Long serieId) {
        return entrenamientoRepository.bloquearPorSerie(serieId, usuarioActualProvider.obtener().getId())
                .flatMap(entrenamiento -> serieRepository.findById(serieId))
                .orElseThrow(() -> new RecursoNoEncontradoException("Serie no encontrada."));
    }
}

package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class EntrenamientoService {

    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final LocalDate SIN_LIMITE_INFERIOR = LocalDate.of(2000, 1, 1);

    private final EntrenamientoRepository entrenamientoRepository;
    private final SerieRepository serieRepository;
    private final GrupoMuscularRepository grupoMuscularRepository;
    private final UsuarioActualProvider usuarioActualProvider;
    private final Clock reloj;

    @Autowired
    public EntrenamientoService(EntrenamientoRepository entrenamientoRepository,
                                 SerieRepository serieRepository,
                                 GrupoMuscularRepository grupoMuscularRepository,
                                 UsuarioActualProvider usuarioActualProvider) {
        this(entrenamientoRepository, serieRepository, grupoMuscularRepository, usuarioActualProvider,
                Clock.system(ZONA_COLOMBIA));
    }

    EntrenamientoService(EntrenamientoRepository entrenamientoRepository,
                          SerieRepository serieRepository,
                          GrupoMuscularRepository grupoMuscularRepository,
                          UsuarioActualProvider usuarioActualProvider,
                          Clock reloj) {
        this.entrenamientoRepository = entrenamientoRepository;
        this.serieRepository = serieRepository;
        this.grupoMuscularRepository = grupoMuscularRepository;
        this.usuarioActualProvider = usuarioActualProvider;
        this.reloj = reloj;
    }

    /**
     * Regla 15: si el usuario ya tiene un entrenamiento en esa fecha, se devuelve
     * ese; si no, se crea. Regla 9: fecha pasada se permite, futura no; si no se
     * envía fecha, es hoy (hora de Colombia, por CLAUDE.md).
     *
     * No lleva @Transactional a propósito: cada llamada al repositorio va en su
     * propia transacción. Así, si dos peticiones simultáneas pasan la búsqueda a
     * la vez y la restricción de la base rechaza la segunda, esa transacción
     * queda descartada sola y todavía se puede volver a buscar. Con una
     * transacción que envolviera todo, el rechazo la dejaría marcada para
     * deshacer y la segunda búsqueda también fallaría.
     */
    public EntrenamientoObtenido obtenerOCrear(LocalDate fecha) {
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate fechaEfectiva = fecha != null ? fecha : hoy;
        if (fechaEfectiva.isAfter(hoy)) {
            throw new SolicitudInvalidaException("No se puede registrar un entrenamiento en el futuro.");
        }
        Usuario usuario = usuarioActualProvider.obtener();

        Optional<Entrenamiento> existente =
                entrenamientoRepository.findByUsuarioIdAndFecha(usuario.getId(), fechaEfectiva);
        if (existente.isPresent()) {
            return new EntrenamientoObtenido(existente.get(), seriesDe(existente.get()), false);
        }

        try {
            Entrenamiento nuevo = entrenamientoRepository.saveAndFlush(new Entrenamiento(usuario, fechaEfectiva));
            return new EntrenamientoObtenido(nuevo, List.of(), true);
        } catch (DataIntegrityViolationException ex) {
            // Otra petición lo creó entre la búsqueda y el guardado: se usa el suyo.
            Entrenamiento delOtro = entrenamientoRepository
                    .findByUsuarioIdAndFecha(usuario.getId(), fechaEfectiva)
                    .orElseThrow(() -> ex);
            return new EntrenamientoObtenido(delOtro, seriesDe(delOtro), false);
        }
    }

    /**
     * Regla 5: al registrar se muestra lo hecho la última vez que se entrenó ese
     * grupo muscular (solo las series de ese grupo, no las de otros grupos que se
     * hayan entrenado el mismo día).
     */
    public Optional<UltimoEntrenamientoGrupoMuscular> obtenerUltimoPorGrupoMuscular(Long grupoMuscularId) {
        if (!grupoMuscularRepository.existsById(grupoMuscularId)) {
            throw new RecursoNoEncontradoException("Grupo muscular no encontrado.");
        }
        Usuario usuario = usuarioActualProvider.obtener();
        List<Entrenamiento> resultado = entrenamientoRepository.buscarUltimoPorUsuarioYGrupoMuscular(
                usuario.getId(), grupoMuscularId, PageRequest.of(0, 1));
        if (resultado.isEmpty()) {
            return Optional.empty();
        }
        Entrenamiento ultimo = resultado.get(0);
        List<SerieDelUltimoEntrenamiento> series = seriesOrdenadas(ultimo.getId()).stream()
                .filter(serie -> serie.getEjercicio().getGrupoMuscular().getId().equals(grupoMuscularId))
                .map(serie -> new SerieDelUltimoEntrenamiento(serie.getEjercicio().getNombre(),
                        serie.getPeso(), serie.getOrden()))
                .toList();
        return Optional.of(new UltimoEntrenamientoGrupoMuscular(ultimo.getFecha(), series));
    }

    /**
     * Historial completo del usuario (regla 6: se puede corregir y borrar).
     * Sin desde/hasta, trae todo lo registrado hasta hoy.
     */
    public List<EntrenamientoConSeries> listarHistorial(LocalDate desde, LocalDate hasta) {
        Usuario usuario = usuarioActualProvider.obtener();
        LocalDate desdeEfectivo = desde != null ? desde : SIN_LIMITE_INFERIOR;
        LocalDate hastaEfectivo = hasta != null ? hasta : LocalDate.now(reloj);
        return entrenamientoRepository
                .findByUsuarioIdAndFechaBetweenOrderByFechaDescIdDesc(usuario.getId(), desdeEfectivo, hastaEfectivo)
                .stream()
                .map(this::conSeries)
                .toList();
    }

    private EntrenamientoConSeries conSeries(Entrenamiento entrenamiento) {
        return new EntrenamientoConSeries(entrenamiento.getId(), entrenamiento.getFecha(), seriesDe(entrenamiento));
    }

    private List<SerieDeEntrenamiento> seriesDe(Entrenamiento entrenamiento) {
        return seriesOrdenadas(entrenamiento.getId()).stream()
                .map(serie -> new SerieDeEntrenamiento(serie.getId(), serie.getEjercicio().getId(),
                        serie.getEjercicio().getNombre(), serie.getPeso(), serie.getOrden()))
                .toList();
    }

    /**
     * Regla 16: junta las series de cada ejercicio y las deja en su orden (1.ª, 2.ª,
     * 3.ª...), aunque se hayan registrado alternadas con las de otro ejercicio.
     */
    private List<Serie> seriesOrdenadas(Long entrenamientoId) {
        Map<Long, List<Serie>> porEjercicio = new LinkedHashMap<>();
        serieRepository.findByEntrenamientoIdOrderByOrdenAscIdAsc(entrenamientoId).forEach(serie ->
                porEjercicio.computeIfAbsent(serie.getEjercicio().getId(), id -> new ArrayList<>()).add(serie));
        return porEjercicio.values().stream().flatMap(List::stream).toList();
    }

    /** creado dice si hubo que crearlo, para responder 201 en vez de 200. */
    public record EntrenamientoObtenido(Entrenamiento entrenamiento, List<SerieDeEntrenamiento> series,
                                        boolean creado) {
    }

    public record SerieDelUltimoEntrenamiento(String ejercicio, BigDecimal peso, int orden) {
    }

    public record UltimoEntrenamientoGrupoMuscular(LocalDate fecha, List<SerieDelUltimoEntrenamiento> series) {
    }

    public record SerieDeEntrenamiento(Long serieId, Long ejercicioId, String ejercicioNombre, BigDecimal peso,
                                       int orden) {
    }

    public record EntrenamientoConSeries(Long entrenamientoId, LocalDate fecha, List<SerieDeEntrenamiento> series) {
    }
}

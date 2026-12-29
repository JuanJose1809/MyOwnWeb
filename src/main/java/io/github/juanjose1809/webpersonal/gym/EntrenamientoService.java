package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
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
     * Regla 9: fecha pasada se permite, futura no. Si no se envía fecha, es hoy
     * (hora de Colombia, por CLAUDE.md).
     */
    @Transactional
    public Entrenamiento crear(LocalDate fecha) {
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate fechaEfectiva = fecha != null ? fecha : hoy;
        if (fechaEfectiva.isAfter(hoy)) {
            throw new SolicitudInvalidaException("No se puede registrar un entrenamiento en el futuro.");
        }
        Usuario usuario = usuarioActualProvider.obtener();
        return entrenamientoRepository.save(new Entrenamiento(usuario, fechaEfectiva));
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
        List<SerieDelUltimoEntrenamiento> series = serieRepository.findByEntrenamientoId(ultimo.getId()).stream()
                .filter(serie -> serie.getEjercicio().getGrupoMuscular().getId().equals(grupoMuscularId))
                .map(serie -> new SerieDelUltimoEntrenamiento(serie.getEjercicio().getNombre(), serie.getPeso()))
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
        List<SerieDeEntrenamiento> series = serieRepository.findByEntrenamientoId(entrenamiento.getId()).stream()
                .map(serie -> new SerieDeEntrenamiento(serie.getId(), serie.getEjercicio().getId(),
                        serie.getEjercicio().getNombre(), serie.getPeso()))
                .toList();
        return new EntrenamientoConSeries(entrenamiento.getId(), entrenamiento.getFecha(), series);
    }

    public record SerieDelUltimoEntrenamiento(String ejercicio, BigDecimal peso) {
    }

    public record UltimoEntrenamientoGrupoMuscular(LocalDate fecha, List<SerieDelUltimoEntrenamiento> series) {
    }

    public record SerieDeEntrenamiento(Long serieId, Long ejercicioId, String ejercicioNombre, BigDecimal peso) {
    }

    public record EntrenamientoConSeries(Long entrenamientoId, LocalDate fecha, List<SerieDeEntrenamiento> series) {
    }
}

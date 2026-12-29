package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.RecursoNoEncontradoException;
import io.github.juanjose1809.webpersonal.comun.SolicitudInvalidaException;
import io.github.juanjose1809.webpersonal.comun.Validar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/** Vista con fecha de docs/specs/pendientes.md. */
@Service
public class CalendarioService {

    private static final LocalDate PRIMERA_FECHA = LocalDate.of(1900, 1, 1);
    private static final LocalDate ULTIMA_FECHA = LocalDate.of(9999, 12, 31);

    private final PendienteConFechaRepository repository;
    private final UsuarioActualProvider usuarioActualProvider;

    public CalendarioService(PendienteConFechaRepository repository, UsuarioActualProvider usuarioActualProvider) {
        this.repository = repository;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    /** Por fecha y, dentro de cada día, por urgencia (regla 23). Sin desde o hasta no hay límite. */
    @Transactional(readOnly = true)
    public List<PendienteConFecha> listar(LocalDate desde, LocalDate hasta) {
        return repository.findByUsuarioIdAndFechaBetweenOrderByFechaAscUrgenciaDescIdAsc(
                usuarioId(), desde != null ? desde : PRIMERA_FECHA, hasta != null ? hasta : ULTIMA_FECHA);
    }

    /** Regla 24: fecha, concepto y urgencia del 1 al 10. */
    @Transactional
    public PendienteConFecha agregar(LocalDate fecha, String concepto, Integer urgencia) {
        if (fecha == null || fecha.isBefore(PRIMERA_FECHA) || fecha.isAfter(ULTIMA_FECHA)) {
            throw new SolicitudInvalidaException("Escribe una fecha válida.");
        }
        String limpio = Validar.texto(concepto, "El concepto");
        return repository.save(new PendienteConFecha(
                usuarioActualProvider.obtener(), fecha, limpio, validarUrgencia(urgencia)));
    }

    /** Regla 27: cambia el concepto y la urgencia. La fecha y el tachado quedan igual. */
    @Transactional
    public PendienteConFecha editar(Long id, String concepto, Integer urgencia) {
        PendienteConFecha pendiente = buscar(id);
        pendiente.editar(Validar.texto(concepto, "El concepto"), validarUrgencia(urgencia));
        return pendiente;
    }

    @Transactional
    public PendienteConFecha cambiarBorrado(Long id, boolean borrado) {
        PendienteConFecha pendiente = buscar(id);
        pendiente.setBorrado(borrado);
        return pendiente;
    }

    @Transactional
    public void eliminar(Long id) {
        repository.delete(buscar(id));
    }

    private static int validarUrgencia(Integer urgencia) {
        if (urgencia == null || urgencia < 1 || urgencia > 10) {
            throw new SolicitudInvalidaException("La urgencia va del 1 al 10.");
        }
        return urgencia;
    }

    private PendienteConFecha buscar(Long id) {
        return repository.findByIdAndUsuarioId(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Pendiente no encontrado."));
    }

    private Long usuarioId() {
        return usuarioActualProvider.obtener().getId();
    }
}

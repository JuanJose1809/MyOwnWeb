package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.RecursoNoEncontradoException;
import io.github.juanjose1809.webpersonal.comun.SolicitudInvalidaException;
import io.github.juanjose1809.webpersonal.comun.Validar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Reglas de docs/specs/finanzas.md. */
@Service
public class FinanzasService {

    private final FondoRepository fondoRepository;
    private final DeudaRepository deudaRepository;
    private final UsuarioActualProvider usuarioActualProvider;

    public FinanzasService(FondoRepository fondoRepository, DeudaRepository deudaRepository,
                           UsuarioActualProvider usuarioActualProvider) {
        this.fondoRepository = fondoRepository;
        this.deudaRepository = deudaRepository;
        this.usuarioActualProvider = usuarioActualProvider;
    }

    /**
     * Regla 16. calculoActual son los fondos menos los gastos acumulados;
     * calculoTotal le suma lo que falta por cobrar.
     */
    public record Situacion(BigDecimal calculoActual, BigDecimal calculoTotal, List<Fondo> fondos,
                            List<Deuda> deudas) {
    }

    @Transactional(readOnly = true)
    public Situacion situacion() {
        Long usuarioId = usuarioId();
        List<Fondo> fondos = fondoRepository.findByUsuarioIdOrderById(usuarioId);
        List<Deuda> deudas = deudaRepository.findByUsuarioIdOrderByFechaAscIdAsc(usuarioId);
        BigDecimal actual = fondos.stream()
                .map(fondo -> fondo.getTipo().resta() ? fondo.getSaldo().negate() : fondo.getSaldo())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal porCobrar = deudas.stream().map(Deuda::getPorCobrar).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Situacion(actual, actual.add(porCobrar), fondos, deudas);
    }

    /** Reglas 8 a 10. En un fondo de Gastos, la cantidad son los gastos acumulados. */
    @Transactional
    public Fondo crearFondo(TipoFondo tipo, String nombre, BigDecimal cantidad) {
        if (tipo == null) {
            throw new SolicitudInvalidaException("Elige el tipo de fondo.");
        }
        return fondoRepository.save(new Fondo(usuarioActualProvider.obtener(), tipo,
                Validar.texto(nombre, "El nombre"), Validar.dinero(cantidad, "La cantidad")));
    }

    /** Elimina el fondo con todos sus movimientos. */
    @Transactional
    public void eliminarFondo(Long id) {
        fondoRepository.delete(buscarFondo(id));
    }

    /** Regla 13. En un fondo de Gastos, lo que entra aumenta lo acumulado y lo que sale lo abona. */
    @Transactional
    public Movimiento crearMovimiento(Long fondoId, LocalDate fecha, String concepto, BigDecimal monto,
                                      Direccion direccion) {
        Movimiento movimiento = agregar(buscarFondo(fondoId), fecha, concepto, monto, direccion);
        fondoRepository.flush(); // para que ya tenga id
        return movimiento;
    }

    /** Lo que se le exige a todo movimiento, escrito a mano o importado. No busca el fondo ni guarda. */
    Movimiento agregar(Fondo fondo, LocalDate fecha, String concepto, BigDecimal monto, Direccion direccion) {
        if (direccion == null) {
            throw new SolicitudInvalidaException("Elige si el dinero entra o sale.");
        }
        return fondo.mover(validarFecha(fecha), Validar.texto(concepto, "El concepto"),
                mayorQueCero(monto, "El monto"), direccion);
    }

    @Transactional
    public void eliminarMovimiento(Long id) {
        Fondo fondo = fondoRepository.findByMovimientosIdAndUsuarioId(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Movimiento no encontrado."));
        fondo.getMovimientos().removeIf(movimiento -> movimiento.getId().equals(id));
    }

    /** Reglas 11, 14 y 15. personas son los nombres de a quienes se les cobra, sin el usuario. */
    @Transactional
    public Deuda crearDeuda(LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo, List<String> personas) {
        LocalDate fechaValida = validarFecha(fecha);
        BigDecimal monto = mayorQueCero(montoTotal, "La cantidad");
        if (personas == null || personas.isEmpty()) {
            throw new SolicitudInvalidaException("Agrega al menos una persona a cobrar.");
        }
        List<String> nombres = personas.stream().map(nombre -> Validar.texto(nombre, "El nombre")).toList();
        return deudaRepository.save(
                new Deuda(usuarioActualProvider.obtener(), fechaValida, monto, meIncluyo, nombres));
    }

    /** Solo cambia lo que falta por cobrar: no mueve plata a ningún fondo. */
    @Transactional
    public Deuda cambiarPagado(Long personaId, boolean pagado) {
        Deuda deuda = deudaRepository.findByPersonasIdAndUsuarioId(personaId, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Persona no encontrada."));
        deuda.getPersonas().stream().filter(persona -> persona.getId().equals(personaId))
                .forEach(persona -> persona.setPagado(pagado));
        return deuda;
    }

    @Transactional
    public void eliminarDeuda(Long id) {
        deudaRepository.delete(deudaRepository.findByIdAndUsuarioId(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Deuda no encontrada.")));
    }

    private static LocalDate validarFecha(LocalDate fecha) {
        if (fecha == null || fecha.getYear() < 1900 || fecha.getYear() > 9999) {
            throw new SolicitudInvalidaException("Escribe una fecha válida.");
        }
        return fecha;
    }

    private static BigDecimal mayorQueCero(BigDecimal valor, String campo) {
        BigDecimal dinero = Validar.dinero(valor, campo);
        if (dinero.signum() <= 0) {
            throw new SolicitudInvalidaException(campo + " debe ser mayor que cero.");
        }
        return dinero;
    }

    private Fondo buscarFondo(Long id) {
        return fondoRepository.findByIdAndUsuarioId(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Fondo no encontrado."));
    }

    private Long usuarioId() {
        return usuarioActualProvider.obtener().getId();
    }
}

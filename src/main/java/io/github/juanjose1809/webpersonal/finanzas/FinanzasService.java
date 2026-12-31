package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.RecursoNoEncontradoException;
import io.github.juanjose1809.webpersonal.comun.SolicitudInvalidaException;
import io.github.juanjose1809.webpersonal.comun.Validar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    public Deuda crearDeuda(LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo, LocalDate fechaPago,
                            List<String> personas) {
        LocalDate fechaValida = validarFecha(fecha);
        BigDecimal monto = mayorQueCero(montoTotal, "La cantidad");
        if (personas == null || personas.isEmpty()) {
            throw new SolicitudInvalidaException("Agrega al menos una persona a cobrar.");
        }
        List<String> nombres = personas.stream().map(nombre -> Validar.texto(nombre, "El nombre")).toList();
        Deuda deuda = new Deuda(usuarioActualProvider.obtener(), fechaValida, monto, meIncluyo, nombres);
        deuda.setFechaPago(validarFechaPago(fechaPago));
        return deudaRepository.save(deuda);
    }

    /** Solo cambia lo que falta por cobrar: no mueve plata a ningún fondo. */
    @Transactional
    public Deuda cambiarPagado(Long personaId, boolean pagado) {
        Deuda deuda = buscarDeudaDe(personaId);
        persona(deuda, personaId).setPagado(pagado);
        return deuda;
    }

    /** Un aumento o un abono, como lo escribe el usuario. Sin concepto se llama "Aumento" o "Abono". */
    public record DatosAjuste(LocalDate fecha, String concepto, BigDecimal monto) {
    }

    /**
     * Reglas 19 y 20. Sumar aumenta lo que debe la persona y restar lo abona.
     * Tampoco mueve plata a ningún fondo. fechaPago queda en la deuda; null la quita.
     */
    @Transactional
    public Deuda ajustarDeuda(Long personaId, Operacion operacion, DatosAjuste datos, LocalDate fechaPago) {
        Deuda deuda = buscarDeudaDe(personaId);
        PersonaDeuda persona = persona(deuda, personaId);
        if (operacion == null) {
            throw new SolicitudInvalidaException("Elige si sumas o restas.");
        }
        if (persona.isPagado()) {
            throw new SolicitudInvalidaException("Ya está marcada como pagada. Quita la marca para cambiarla.");
        }
        BigDecimal antes = persona.getDebe();
        AjusteDeuda ajuste = new AjusteDeuda(persona, operacion);
        escribir(ajuste, datos);
        persona.getAjustes().add(ajuste);
        revisarLoQueDebe(persona, antes, ajuste);
        deuda.setFechaPago(validarFechaPago(fechaPago));
        deudaRepository.flush(); // para que ya tenga id
        return deuda;
    }

    /** Regla 22. No cambia si era un aumento o un abono: para eso se elimina y se hace otro. */
    @Transactional
    public Deuda editarAjuste(Long ajusteId, DatosAjuste datos) {
        Deuda deuda = buscarDeudaDelAjuste(ajusteId);
        PersonaDeuda persona = personaDelAjuste(deuda, ajusteId);
        BigDecimal antes = persona.getDebe();
        AjusteDeuda ajuste = persona.getAjustes().stream().filter(uno -> uno.getId().equals(ajusteId))
                .findFirst().orElseThrow();
        escribir(ajuste, datos);
        revisarLoQueDebe(persona, antes, ajuste);
        return deuda;
    }

    @Transactional
    public Deuda eliminarAjuste(Long ajusteId) {
        Deuda deuda = buscarDeudaDelAjuste(ajusteId);
        PersonaDeuda persona = personaDelAjuste(deuda, ajusteId);
        BigDecimal antes = persona.getDebe();
        persona.getAjustes().removeIf(ajuste -> ajuste.getId().equals(ajusteId));
        revisarLoQueDebe(persona, antes, null);
        return deuda;
    }

    /** Regla 22. nombres trae el nombre de cada persona por su id; las que falten no cambian. */
    @Transactional
    public Deuda editarDeuda(Long id, LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo,
                             LocalDate fechaPago, Map<Long, String> nombres) {
        Deuda deuda = buscarDeuda(id);
        Map<PersonaDeuda, BigDecimal> antes = new LinkedHashMap<>();
        deuda.getPersonas().forEach(persona -> antes.put(persona, persona.getDebe()));
        deuda.cambiar(validarFecha(fecha), mayorQueCero(montoTotal, "La cantidad"), meIncluyo);
        deuda.setFechaPago(validarFechaPago(fechaPago));
        antes.forEach((persona, debia) -> {
            if (nombres.containsKey(persona.getId())) {
                persona.setNombre(Validar.texto(nombres.get(persona.getId()), "El nombre"));
            }
            revisarLoQueDebe(persona, debia, null);
        });
        return deuda;
    }

    private static void escribir(AjusteDeuda ajuste, DatosAjuste datos) {
        String concepto = datos.concepto() == null || datos.concepto().isBlank()
                ? (ajuste.getOperacion() == Operacion.SUMAR ? "Aumento" : "Abono")
                : Validar.texto(datos.concepto(), "El concepto");
        ajuste.cambiar(validarFecha(datos.fecha()), concepto, mayorQueCero(datos.monto(), "El monto"));
    }

    /**
     * Después de un cambio: nadie puede quedar debiendo menos de cero. Quien debe
     * menos de un peso, que la página no muestra, está saldado y pasa a pagado, y
     * esos centavos se cuadran en el ajuste que se acaba de escribir. Quien
     * estaba saldado y vuelve a deber deja de estar pagado.
     */
    private static void revisarLoQueDebe(PersonaDeuda persona, BigDecimal antes, AjusteDeuda escrito) {
        BigDecimal ahora = persona.getDebe();
        if (ahora.compareTo(antes) == 0) {
            return;
        }
        if (ahora.compareTo(BigDecimal.ONE.negate()) <= 0) {
            throw new SolicitudInvalidaException(escrito != null && escrito.getOperacion() == Operacion.RESTAR
                    ? "No puedes restar más de lo que debe."
                    : "Con ese cambio, " + persona.getNombre() + " quedaría debiendo menos de cero.");
        }
        Validar.dinero(ahora, "La deuda");
        if (saldado(ahora)) {
            persona.setPagado(true);
            if (escrito != null) {
                BigDecimal exacto = escrito.getMonto().subtract(
                        escrito.getOperacion() == Operacion.SUMAR ? ahora : ahora.negate());
                if (exacto.signum() > 0) {
                    escrito.cambiar(escrito.getFecha(), escrito.getConcepto(), exacto);
                }
            }
        } else if (saldado(antes)) {
            persona.setPagado(false);
        }
    }

    private static boolean saldado(BigDecimal debe) {
        return debe.abs().compareTo(BigDecimal.ONE) < 0;
    }

    @Transactional
    public void eliminarDeuda(Long id) {
        deudaRepository.delete(buscarDeuda(id));
    }

    /** Regla 21: la fecha estimada de pago puede faltar. */
    private static LocalDate validarFechaPago(LocalDate fecha) {
        return fecha == null ? null : validarFecha(fecha);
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

    private Deuda buscarDeuda(Long id) {
        return deudaRepository.findByIdAndUsuarioId(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Deuda no encontrada."));
    }

    private Deuda buscarDeudaDelAjuste(Long ajusteId) {
        return deudaRepository.findByPersonasAjustesIdAndUsuarioId(ajusteId, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Movimiento no encontrado."));
    }

    private static PersonaDeuda personaDelAjuste(Deuda deuda, Long ajusteId) {
        return deuda.getPersonas().stream()
                .filter(persona -> persona.getAjustes().stream().anyMatch(ajuste -> ajuste.getId().equals(ajusteId)))
                .findFirst().orElseThrow();
    }

    private Deuda buscarDeudaDe(Long personaId) {
        return deudaRepository.findByPersonasIdAndUsuarioId(personaId, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Persona no encontrada."));
    }

    private static PersonaDeuda persona(Deuda deuda, Long personaId) {
        return deuda.getPersonas().stream().filter(persona -> persona.getId().equals(personaId))
                .findFirst().orElseThrow();
    }

    private Fondo buscarFondo(Long id) {
        return fondoRepository.findByIdAndUsuarioId(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Fondo no encontrado."));
    }

    private Long usuarioId() {
        return usuarioActualProvider.obtener().getId();
    }
}

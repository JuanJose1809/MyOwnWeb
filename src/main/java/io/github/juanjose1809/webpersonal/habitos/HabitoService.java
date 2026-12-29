package io.github.juanjose1809.webpersonal.habitos;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.RecursoNoEncontradoException;
import io.github.juanjose1809.webpersonal.comun.SolicitudInvalidaException;
import io.github.juanjose1809.webpersonal.comun.Validar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/** Reglas de docs/specs/habitos.md. */
@Service
public class HabitoService {

    private final HojaDelMesRepository hojaRepository;
    private final HabitoRepository habitoRepository;
    private final UsuarioActualProvider usuarioActualProvider;
    private final Clock reloj;

    public HabitoService(HojaDelMesRepository hojaRepository, HabitoRepository habitoRepository,
                         UsuarioActualProvider usuarioActualProvider, Clock reloj) {
        this.hojaRepository = hojaRepository;
        this.habitoRepository = habitoRepository;
        this.usuarioActualProvider = usuarioActualProvider;
        this.reloj = reloj;
    }

    /** guardada es false si ese mes todavía no tiene hoja y lo que va es cómo empezaría. */
    public record Hoja(YearMonth mes, boolean guardada, String notas, List<Habito> habitos) {
    }

    public YearMonth mesActual() {
        return YearMonth.now(reloj);
    }

    /**
     * Solo lee. Si el mes aún no tiene hoja, muestra los hábitos con los que
     * empezaría, sin id. Para crearla está abrir.
     */
    @Transactional(readOnly = true)
    public Hoja ver(YearMonth mes) {
        validarMes(mes);
        return hojaRepository.findByUsuarioIdAndMes(usuarioId(), mes.atDay(1))
                .map(this::conHabitos)
                .orElseGet(() -> new Hoja(mes, false, "", copiaDelAnterior(null, mes)));
    }

    /**
     * Devuelve la hoja del mes y, si no existe, la crea con los nombres y las metas
     * del mes anterior más reciente y las casillas en blanco.
     */
    @Transactional
    public Hoja abrir(YearMonth mes) {
        return conHabitos(obtenerOCrear(mes));
    }

    @Transactional
    public Habito agregar(YearMonth mes, TipoHabito tipo, String nombre, Integer meta) {
        if (tipo == null) {
            throw new SolicitudInvalidaException("Elige si el hábito es diario, semanal o mensual.");
        }
        String limpio = Validar.texto(nombre, "El nombre");
        Integer metaFinal = tipo == TipoHabito.DIARIO ? validarMeta(meta) : null;
        return habitoRepository.save(new Habito(obtenerOCrear(mes), tipo, limpio, metaFinal));
    }

    /**
     * Regla 3. casilla es el día del mes, la semana (1 a 5) o 1 si es mensual. Se
     * envía el estado que debe quedar, no "el siguiente": así repetir el envío no lo cambia.
     */
    @Transactional
    public Habito marcar(Long id, int casilla, EstadoMarca estado) {
        if (estado == null) {
            throw new SolicitudInvalidaException("Falta el estado de la casilla.");
        }
        Habito habito = bloquear(id);
        if (casilla < 1 || casilla > habito.getTipo().casillas(habito.getHoja().getMes())) {
            throw new SolicitudInvalidaException("Esa casilla no existe en este mes.");
        }
        habito.marcar(casilla, estado);
        return habito;
    }

    @Transactional
    public Habito cambiarNombre(Long id, String nombre) {
        Habito habito = bloquear(id);
        habito.setNombre(Validar.texto(nombre, "El nombre"));
        return habito;
    }

    /** Regla 6. Sin valor, el hábito queda sin meta. */
    @Transactional
    public Habito cambiarMeta(Long id, Integer meta) {
        Habito habito = bloquear(id);
        if (habito.getTipo() != TipoHabito.DIARIO) {
            throw new SolicitudInvalidaException("Solo los hábitos diarios llevan meta.");
        }
        habito.setMeta(validarMeta(meta));
        return habito;
    }

    @Transactional
    public void eliminar(Long id) {
        habitoRepository.delete(bloquear(id));
    }

    @Transactional
    public Hoja cambiarNotas(YearMonth mes, String notas) {
        String nuevas = notas == null ? "" : notas;
        if (nuevas.length() > HojaDelMes.LARGO_NOTAS) {
            throw new SolicitudInvalidaException(
                    "Las notas no pueden pasar de " + HojaDelMes.LARGO_NOTAS + " caracteres.");
        }
        HojaDelMes hoja = obtenerOCrear(mes);
        hoja.setNotas(nuevas);
        return conHabitos(hoja);
    }

    private HojaDelMes obtenerOCrear(YearMonth mes) {
        validarMes(mes);
        Long usuarioId = usuarioId();
        Optional<HojaDelMes> existente = hojaRepository.findByUsuarioIdAndMes(usuarioId, mes.atDay(1));
        if (existente.isPresent()) {
            return existente.get();
        }
        boolean creada = hojaRepository.crearSiFalta(usuarioId, mes.atDay(1)) == 1;
        HojaDelMes hoja = hojaRepository.findByUsuarioIdAndMes(usuarioId, mes.atDay(1)).orElseThrow();
        if (creada) {
            habitoRepository.saveAll(copiaDelAnterior(hoja, mes));
        }
        return hoja;
    }

    private List<Habito> copiaDelAnterior(HojaDelMes destino, YearMonth mes) {
        return hojaRepository.findFirstByUsuarioIdAndMesLessThanOrderByMesDesc(usuarioId(), mes.atDay(1))
                .map(anterior -> habitoRepository.findByHojaIdOrderById(anterior.getId()).stream()
                        .map(h -> new Habito(destino, h.getTipo(), h.getNombre(), h.getMeta()))
                        .toList())
                .orElse(List.of());
    }

    private Hoja conHabitos(HojaDelMes hoja) {
        return new Hoja(hoja.getMes(), true, hoja.getNotas(), habitoRepository.findByHojaIdOrderById(hoja.getId()));
    }

    private static void validarMes(YearMonth mes) {
        if (mes == null || mes.getYear() < 1900 || mes.getYear() > 9999) {
            throw new SolicitudInvalidaException("Escribe un mes válido.");
        }
    }

    private static Integer validarMeta(Integer meta) {
        if (meta != null && meta < 0) {
            throw new SolicitudInvalidaException("La meta debe ser 0 o mayor.");
        }
        return meta;
    }

    private Habito bloquear(Long id) {
        return habitoRepository.bloquear(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Hábito no encontrado."));
    }

    private Long usuarioId() {
        return usuarioActualProvider.obtener().getId();
    }
}

package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.comun.RecursoNoEncontradoException;
import io.github.juanjose1809.webpersonal.comun.SolicitudInvalidaException;
import io.github.juanjose1809.webpersonal.comun.Validar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;

/** Vista sin fecha de docs/specs/pendientes.md: las cinco listas y Compras y Deudas. */
@Service
public class PendienteService {

    private static final String TITULO_ESTUDIO = "Estudio";
    private static final int PASO_AVANCE = 10;

    private final PendienteRepository pendienteRepository;
    private final AjustesPendientesRepository ajustesRepository;
    private final UsuarioActualProvider usuarioActualProvider;
    private final Clock reloj;

    public PendienteService(PendienteRepository pendienteRepository, AjustesPendientesRepository ajustesRepository,
                            UsuarioActualProvider usuarioActualProvider, Clock reloj) {
        this.pendienteRepository = pendienteRepository;
        this.ajustesRepository = ajustesRepository;
        this.usuarioActualProvider = usuarioActualProvider;
        this.reloj = reloj;
    }

    /** Todos los del usuario, también los borrados de otros meses, en el orden en que se agregaron. */
    @Transactional(readOnly = true)
    public List<Pendiente> listar() {
        return pendienteRepository.findByUsuarioIdOrderById(usuarioId());
    }

    @Transactional(readOnly = true)
    public String tituloEstudio() {
        return ajustesRepository.findById(usuarioId())
                .map(AjustesPendientes::getTituloEstudio)
                .orElse(TITULO_ESTUDIO);
    }

    /** Regla 2. Si se deja vacío, vuelve a "Estudio". */
    @Transactional
    public String cambiarTituloEstudio(String titulo) {
        String nuevo = titulo == null || titulo.isBlank() ? TITULO_ESTUDIO : Validar.texto(titulo, "El título");
        ajustesRepository.save(new AjustesPendientes(usuarioId(), nuevo));
        return nuevo;
    }

    /**
     * numero solo se usa en Interés (si falta, empieza en 1) y precio
     * solo en Compras y Deudas, donde es obligatorio.
     */
    @Transactional
    public Pendiente agregar(ListaPendientes lista, String texto, Integer numero, BigDecimal precio) {
        String limpio = Validar.texto(texto, "El texto");
        Integer numeroInicial = null;
        if (lista.llevaNumero()) {
            numeroInicial = numero == null ? 1 : Math.max(1, numero);
        }
        return pendienteRepository.save(new Pendiente(usuarioActualProvider.obtener(), lista, limpio,
                numeroInicial, validarPrecio(lista, precio)));
    }

    /** Regla 27: cambia el texto y, en Compras y Deudas, el precio. No toca el tachado ni el número. */
    @Transactional
    public Pendiente editar(Long id, String texto, BigDecimal precio) {
        Pendiente pendiente = bloquear(id);
        pendiente.editar(Validar.texto(texto, "El texto"), validarPrecio(pendiente.getLista(), precio));
        return pendiente;
    }

    /** Regla 11: borrar solo tacha. Guarda el mes en que se completó, para el historial (regla 16). */
    @Transactional
    public Pendiente cambiarBorrado(Long id, boolean borrado) {
        Pendiente pendiente = bloquear(id);
        if (borrado) {
            pendiente.borrar(YearMonth.now(reloj));
        } else {
            pendiente.quitarBorrado();
        }
        return pendiente;
    }

    /** En Interés suma uno al número; en Estudio, 10 al porcentaje (regla 28). */
    @Transactional
    public Pendiente sumar(Long id) {
        Pendiente pendiente = bloquearConNumero(id);
        if (pendiente.getLista().llevaAvance()) {
            pendiente.setAvance(Math.min(100, pendiente.getAvance() + PASO_AVANCE));
            return pendiente;
        }
        pendiente.setNumero(pendiente.getNumero() + 1);
        pendiente.quitarBorrado();
        return pendiente;
    }

    /** Regla 10: en Interés, al llegar a 0 queda borrado solo. Nunca baja de 0. */
    @Transactional
    public Pendiente restar(Long id) {
        Pendiente pendiente = bloquearConNumero(id);
        if (pendiente.getLista().llevaAvance()) {
            pendiente.setAvance(Math.max(0, pendiente.getAvance() - PASO_AVANCE));
            return pendiente;
        }
        pendiente.setNumero(Math.max(0, pendiente.getNumero() - 1));
        if (pendiente.getNumero() == 0) {
            pendiente.borrar(YearMonth.now(reloj));
        }
        return pendiente;
    }

    /** Regla 11: eliminar lo quita del todo. */
    @Transactional
    public void eliminar(Long id) {
        pendienteRepository.delete(bloquear(id));
    }

    /** Obligatorio en Compras y Deudas; en las demás listas no hay precio. */
    private static BigDecimal validarPrecio(ListaPendientes lista, BigDecimal precio) {
        if (!lista.llevaPrecio()) {
            return null;
        }
        BigDecimal valido = Validar.dinero(precio, "El precio");
        if (valido.signum() < 0) {
            throw new SolicitudInvalidaException("El precio debe ser 0 o mayor.");
        }
        return valido;
    }

    private Pendiente bloquearConNumero(Long id) {
        Pendiente pendiente = bloquear(id);
        ListaPendientes lista = pendiente.getLista();
        if (!lista.llevaNumero() && !lista.llevaAvance()) {
            throw new SolicitudInvalidaException("Ese pendiente no lleva número.");
        }
        return pendiente;
    }

    private Pendiente bloquear(Long id) {
        return pendienteRepository.bloquear(id, usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Pendiente no encontrado."));
    }

    private Long usuarioId() {
        return usuarioActualProvider.obtener().getId();
    }
}

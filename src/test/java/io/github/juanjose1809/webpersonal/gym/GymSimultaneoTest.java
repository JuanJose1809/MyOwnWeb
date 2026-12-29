package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.RegistroService;
import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioRegistrado;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reglas 15 y 16 cuando llegan varias peticiones a la vez, y regla 14 cuando el
 * registro falla a la mitad. No es @Transactional: necesita transacciones reales,
 * así que limpia lo que crea.
 */
@SpringBootTest
class GymSimultaneoTest {

    private static final int PETICIONES = 6;
    private static final LocalDate FECHA = LocalDate.of(2026, 1, 5);

    @Autowired
    private RegistroService registroService;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private GrupoMuscularRepository grupoMuscularRepository;
    @Autowired
    private EjercicioRepository ejercicioRepository;
    @Autowired
    private EntrenamientoService entrenamientoService;
    @Autowired
    private SerieService serieService;
    @Autowired
    private JdbcTemplate jdbc;

    private Usuario usuario;

    @BeforeEach
    void crearCuenta() {
        usuario = registroService.registrar("sim_" + System.nanoTime() % 1_000_000_000L, "clave-inventada");
    }

    @AfterEach
    void borrarLoCreado() {
        jdbc.update("delete from series where entrenamiento_id in (select id from entrenamientos where usuario_id = ?)",
                usuario.getId());
        jdbc.update("delete from entrenamientos where usuario_id = ?", usuario.getId());
        jdbc.update("delete from ejercicios where usuario_id = ?", usuario.getId());
        jdbc.update("delete from pendientes where usuario_id = ?", usuario.getId());
        usuarioRepository.deleteById(usuario.getId());
    }

    /** Hace fallar el registro de una cuenta, después de sembrar su lista. */
    @TestConfiguration
    static class RegistroQueFalla {
        @EventListener
        @Order(Ordered.LOWEST_PRECEDENCE)
        void fallar(UsuarioRegistrado aviso) {
            if (aviso.usuario().getNombreUsuario().equals("cuenta_que_falla")) {
                throw new IllegalStateException("fallo de prueba");
            }
        }
    }

    @Test
    void siElRegistroFallaNoQuedaNiLaCuentaNiSuLista() {
        long ejerciciosAntes = ejercicioRepository.count();

        assertThatThrownBy(() -> registroService.registrar("cuenta_que_falla", "clave-inventada"))
                .hasMessage("fallo de prueba");

        assertThat(usuarioRepository.findByNombreUsuario("cuenta_que_falla")).isEmpty();
        assertThat(ejercicioRepository.count()).isEqualTo(ejerciciosAntes);
    }

    @Test
    void variasPeticionesDeLaMismaFechaDanUnSoloEntrenamiento() throws Exception {
        List<Long> ids = aLaVez(() -> entrenamientoService.obtenerOCrear(FECHA).entrenamiento().getId());

        assertThat(ids).hasSize(PETICIONES);
        assertThat(ids.stream().distinct()).hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from entrenamientos where usuario_id = ?",
                Long.class, usuario.getId())).isEqualTo(1);
    }

    @Test
    void variasSeriesALaVezNoRepitenNumero() throws Exception {
        Long entrenamiento = aLaVez(() -> entrenamientoService.obtenerOCrear(FECHA).entrenamiento().getId()).get(0);
        Ejercicio ejercicio = ejercicioRepository.save(new Ejercicio(usuario, "Ejercicio simultáneo",
                "ejercicio simultáneo", grupoMuscularRepository.findAll().get(0)));

        aLaVez(() -> serieService.crear(entrenamiento, ejercicio.getId(), new BigDecimal("50")).getId());

        assertThat(jdbc.queryForList("select orden from series where entrenamiento_id = ? order by orden",
                Integer.class, entrenamiento))
                .isEqualTo(IntStream.rangeClosed(1, PETICIONES).boxed().toList());
    }

    private <T> List<T> aLaVez(Callable<T> accion) throws Exception {
        CyclicBarrier salida = new CyclicBarrier(PETICIONES);
        ExecutorService hilos = Executors.newFixedThreadPool(PETICIONES);
        try {
            List<Future<T>> pendientes = new ArrayList<>();
            for (int i = 0; i < PETICIONES; i++) {
                pendientes.add(hilos.submit(() -> {
                    SecurityContextHolder.getContext().setAuthentication(
                            new TestingAuthenticationToken(usuario.getNombreUsuario(), "n/a", "ROLE_USER"));
                    try {
                        salida.await(10, TimeUnit.SECONDS);
                        return accion.call();
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            List<T> resultados = new ArrayList<>();
            for (Future<T> pendiente : pendientes) {
                resultados.add(pendiente.get(30, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            hilos.shutdownNow();
        }
    }
}

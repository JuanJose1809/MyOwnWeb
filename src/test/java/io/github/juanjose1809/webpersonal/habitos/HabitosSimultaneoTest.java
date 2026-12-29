package io.github.juanjose1809.webpersonal.habitos;

import io.github.juanjose1809.webpersonal.auth.RegistroService;
import io.github.juanjose1809.webpersonal.auth.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** La página y el bot pueden escribir a la vez. Sin @Transactional: cada hilo necesita su propia transacción. */
@SpringBootTest
class HabitosSimultaneoTest {

    private static final int PETICIONES = 6;
    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);
    private static final YearMonth ENERO = YearMonth.of(2027, 1);

    @Autowired
    private RegistroService registroService;
    @Autowired
    private HabitoService habitoService;
    @Autowired
    private JdbcTemplate jdbc;

    private Usuario usuario;

    @BeforeEach
    void crearCuenta() {
        usuario = registroService.registrar("hab_" + System.nanoTime() % 1_000_000_000L, "clave-inventada");
        entrar();
    }

    @AfterEach
    void borrarLoCreado() {
        SecurityContextHolder.clearContext();
        String susHojas = " in (select id from habitos_hojas where usuario_id = ?)";
        jdbc.update("delete from habitos_marcas where habito_id in (select id from habitos where hoja_id" + susHojas
                + ")", usuario.getId());
        jdbc.update("delete from habitos where hoja_id" + susHojas, usuario.getId());
        for (String tabla : List.of("habitos_hojas", "pendientes", "ejercicios")) {
            jdbc.update("delete from " + tabla + " where usuario_id = ?", usuario.getId());
        }
        jdbc.update("delete from usuarios where id = ?", usuario.getId());
    }

    @Test
    void abrirElMismoMesALaVezLoCopiaUnaSolaVez() throws Exception {
        habitoService.agregar(DICIEMBRE, TipoHabito.DIARIO, "Leer", 20);

        aLaVez(() -> habitoService.abrir(ENERO));

        assertThat(habitoService.ver(ENERO).habitos()).hasSize(1);
    }

    @Test
    void marcarLaMismaCasillaALaVezNoFalla() throws Exception {
        Long id = habitoService.agregar(DICIEMBRE, TipoHabito.DIARIO, "Leer", 20).getId();

        aLaVez(() -> habitoService.marcar(id, 1, EstadoMarca.CUMPLIDO));

        assertThat(habitoService.ver(DICIEMBRE).habitos().getFirst().getTotal()).isEqualTo(1);
    }

    private void entrar() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(usuario.getNombreUsuario(), null, List.of()));
    }

    private void aLaVez(Callable<?> accion) throws Exception {
        CyclicBarrier salida = new CyclicBarrier(PETICIONES);
        try (ExecutorService hilos = Executors.newFixedThreadPool(PETICIONES)) {
            List<? extends Future<?>> resultados = IntStream.range(0, PETICIONES).mapToObj(i -> hilos.submit(() -> {
                entrar();
                salida.await();
                return accion.call();
            })).toList();
            for (Future<?> resultado : resultados) {
                resultado.get();
            }
        }
    }
}

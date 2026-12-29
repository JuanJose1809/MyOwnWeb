package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioDatosIniciales;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Regla 15 de docs/specs/login.md, parte de gym. Cada test se deshace al terminar. */
@SpringBootTest
@Transactional
class DemoGymDatosInicialesTest {

    @Autowired
    private DemoGymDatosIniciales datosDemo;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private EntrenamientoRepository entrenamientoRepository;
    @Autowired
    private SerieRepository serieRepository;

    private Usuario demo;

    @BeforeEach
    void vaciarLaDemo() {
        demo = usuarioRepository.findByNombreUsuario(UsuarioDatosIniciales.USUARIO_DEMO).orElseThrow();
        List<Entrenamiento> anteriores = entrenamientosDeLaDemo();
        anteriores.forEach(e -> serieRepository.deleteAll(
                serieRepository.findByEntrenamientoIdOrderByOrdenAscIdAsc(e.getId())));
        entrenamientoRepository.deleteAll(anteriores);
        entrenamientoRepository.flush();
    }

    @Test
    void laDemoVaciaRecibeEntrenamientosPasadosConSeriesNumeradas() {
        datosDemo.sembrar();

        List<Entrenamiento> entrenamientos = entrenamientosDeLaDemo();
        assertThat(entrenamientos).hasSize(6)
                .allSatisfy(e -> assertThat(e.getFecha()).isBefore(LocalDate.now(java.time.ZoneId.of("America/Bogota"))));
        assertThat(serieRepository.findByEntrenamientoIdOrderByOrdenAscIdAsc(entrenamientos.getFirst().getId()))
                .filteredOn(s -> s.getEjercicio().getNombre().equals("Remo con barra"))
                .extracting(Serie::getOrden).containsExactly(1, 2, 3);
    }

    @Test
    void siLaDemoYaTieneEntrenamientosNoAgregaNiBorraNada() {
        Entrenamiento existente = entrenamientoRepository.save(new Entrenamiento(demo, LocalDate.of(2020, 1, 1)));

        datosDemo.sembrar();

        assertThat(entrenamientosDeLaDemo()).containsExactly(existente);
    }

    @Test
    void noTocaLasDemasCuentas() {
        Usuario otra = usuarioRepository.save(new Usuario("otra_" + System.nanoTime(), "hash-no-importa"));

        datosDemo.sembrar();

        assertThat(entrenamientoRepository.existsByUsuarioId(otra.getId())).isFalse();
    }

    private List<Entrenamiento> entrenamientosDeLaDemo() {
        return entrenamientoRepository.findByUsuarioIdAndFechaBetweenOrderByFechaDescIdDesc(
                demo.getId(), LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1));
    }
}

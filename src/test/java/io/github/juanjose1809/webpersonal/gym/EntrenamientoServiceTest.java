package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EntrenamientoServiceTest {

    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final LocalDate HOY = LocalDate.of(2026, 12, 18);
    private static final Clock RELOJ_FIJO = Clock.fixed(HOY.atStartOfDay(ZONA_COLOMBIA).toInstant(), ZONA_COLOMBIA);

    @Autowired
    private EntrenamientoRepository entrenamientoRepository;
    @Autowired
    private SerieRepository serieRepository;
    @Autowired
    private GrupoMuscularRepository grupoMuscularRepository;
    @Autowired
    private EjercicioRepository ejercicioRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    private EntrenamientoService servicio(Usuario usuarioActual) {
        UsuarioActualProvider provider = new UsuarioActualProvider(usuarioRepository) {
            @Override
            public Usuario obtener() {
                return usuarioActual;
            }
        };
        return new EntrenamientoService(entrenamientoRepository, serieRepository, grupoMuscularRepository, provider,
                RELOJ_FIJO);
    }

    @Test
    void creaEntrenamientoConFechaPasada() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));

        Entrenamiento entrenamiento = servicio(usuario).obtenerOCrear(HOY.minusDays(3)).entrenamiento();

        assertThat(entrenamiento.getId()).isNotNull();
        assertThat(entrenamiento.getFecha()).isEqualTo(HOY.minusDays(3));
    }

    @Test
    void usaHoySiNoSeEnviaFecha() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));

        Entrenamiento entrenamiento = servicio(usuario).obtenerOCrear(null).entrenamiento();

        assertThat(entrenamiento.getFecha()).isEqualTo(HOY);
    }

    @Test
    void rechazaFechaFutura() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        EntrenamientoService servicio = servicio(usuario);

        assertThatThrownBy(() -> servicio.obtenerOCrear(HOY.plusDays(1)))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("No se puede registrar un entrenamiento en el futuro.");
    }

    /** Cuántos entrenamientos tiene ese usuario, sin contar los de los demás. */
    private long cuantosEntrenamientosTiene(Usuario usuario) {
        return entrenamientoRepository.findAll().stream()
                .filter(e -> e.getUsuario().getId().equals(usuario.getId()))
                .count();
    }

    // Regla 15: un solo entrenamiento por usuario y fecha.

    @Test
    void mismoUsuarioYMismaFechaDevuelveElMismoEntrenamiento() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        EntrenamientoService servicio = servicio(usuario);

        var primero = servicio.obtenerOCrear(HOY);
        var segundo = servicio.obtenerOCrear(HOY);

        assertThat(segundo.entrenamiento().getId()).isEqualTo(primero.entrenamiento().getId());
        assertThat(primero.creado()).isTrue();
        assertThat(segundo.creado()).isFalse();
        assertThat(cuantosEntrenamientosTiene(usuario)).isEqualTo(1);
    }

    @Test
    void mismoUsuarioConFechasDistintasCreaDosEntrenamientos() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        EntrenamientoService servicio = servicio(usuario);

        var deHoy = servicio.obtenerOCrear(HOY);
        var deAyer = servicio.obtenerOCrear(HOY.minusDays(1));

        assertThat(deAyer.entrenamiento().getId()).isNotEqualTo(deHoy.entrenamiento().getId());
        assertThat(deAyer.creado()).isTrue();
        assertThat(cuantosEntrenamientosTiene(usuario)).isEqualTo(2);
    }

    @Test
    void dosUsuariosEnLaMismaFechaTienenCadaUnoElSuyo() {
        Usuario usuarioA = usuarioRepository.save(new Usuario("Usuario A", "hash-no-importa-en-tests"));
        Usuario usuarioB = usuarioRepository.save(new Usuario("Usuario B", "hash-no-importa-en-tests"));

        var deA = servicio(usuarioA).obtenerOCrear(HOY);
        var deB = servicio(usuarioB).obtenerOCrear(HOY);

        assertThat(deB.entrenamiento().getId()).isNotEqualTo(deA.entrenamiento().getId());
        assertThat(deA.entrenamiento().getUsuario().getId()).isEqualTo(usuarioA.getId());
        assertThat(deB.entrenamiento().getUsuario().getId()).isEqualTo(usuarioB.getId());
        assertThat(cuantosEntrenamientosTiene(usuarioA)).isEqualTo(1);
        assertThat(cuantosEntrenamientosTiene(usuarioB)).isEqualTo(1);
    }

    @Test
    void ultimoPorGrupoMuscularEsVacioSiNuncaSeEntreno() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        GrupoMuscular pierna = grupoMuscularRepository.save(new GrupoMuscular("Pierna-test-" + System.nanoTime()));

        assertThat(servicio(usuario).obtenerUltimoPorGrupoMuscular(pierna.getId())).isEmpty();
    }

    @Test
    void ultimoPorGrupoMuscularTraeSoloLasSeriesDeEseGrupoDelDiaMasReciente() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        GrupoMuscular pierna = grupoMuscularRepository.save(new GrupoMuscular("Pierna-test-" + System.nanoTime()));
        GrupoMuscular pecho = grupoMuscularRepository.save(new GrupoMuscular("Pecho-test-" + System.nanoTime()));
        Ejercicio sentadilla = ejercicioRepository.save(new Ejercicio(usuario, "Sentadilla", "sentadilla-" + System.nanoTime(), pierna));
        Ejercicio pressBanca = ejercicioRepository.save(new Ejercicio(usuario, "Press banca", "press-banca-" + System.nanoTime(), pecho));

        Entrenamiento entrenamientoViejo = entrenamientoRepository.save(new Entrenamiento(usuario, HOY.minusDays(7)));
        serieRepository.save(new Serie(entrenamientoViejo, sentadilla, new BigDecimal("80"), 1));

        Entrenamiento entrenamientoReciente = entrenamientoRepository.save(new Entrenamiento(usuario, HOY.minusDays(1)));
        serieRepository.save(new Serie(entrenamientoReciente, sentadilla, new BigDecimal("90"), 1));
        serieRepository.save(new Serie(entrenamientoReciente, pressBanca, new BigDecimal("45"), 1));

        var ultimo = servicio(usuario).obtenerUltimoPorGrupoMuscular(pierna.getId()).orElseThrow();

        assertThat(ultimo.fecha()).isEqualTo(HOY.minusDays(1));
        assertThat(ultimo.series()).hasSize(1);
        assertThat(ultimo.series().get(0).ejercicio()).isEqualTo("Sentadilla");
        assertThat(ultimo.series().get(0).peso()).isEqualByComparingTo("90");
    }

    @Test
    void ultimoPorGrupoMuscularFallaSiElGrupoNoExiste() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        EntrenamientoService servicio = servicio(usuario);

        assertThatThrownBy(() -> servicio.obtenerUltimoPorGrupoMuscular(999_999L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Grupo muscular no encontrado.");
    }

    @Test
    void elHistorialDeUnUsuarioNoIncluyeEntrenamientosDeOtro() {
        Usuario usuarioA = usuarioRepository.save(new Usuario("Usuario A", "hash-no-importa-en-tests"));
        Usuario usuarioB = usuarioRepository.save(new Usuario("Usuario B", "hash-no-importa-en-tests"));
        entrenamientoRepository.save(new Entrenamiento(usuarioA, HOY));
        Entrenamiento entrenamientoDeB = entrenamientoRepository.save(new Entrenamiento(usuarioB, HOY));

        var historialDeA = servicio(usuarioA).listarHistorial(null, null);

        assertThat(historialDeA).noneMatch(e -> e.entrenamientoId().equals(entrenamientoDeB.getId()));
    }

    @Test
    void ultimoPorGrupoMuscularNoVeElEntrenamientoDeOtroUsuario() {
        Usuario usuarioA = usuarioRepository.save(new Usuario("Usuario A", "hash-no-importa-en-tests"));
        Usuario usuarioB = usuarioRepository.save(new Usuario("Usuario B", "hash-no-importa-en-tests"));
        GrupoMuscular pierna = grupoMuscularRepository.save(new GrupoMuscular("Pierna-test-" + System.nanoTime()));
        Ejercicio sentadilla = ejercicioRepository.save(
                new Ejercicio(usuarioB, "Sentadilla", "sentadilla-" + System.nanoTime(), pierna));
        Entrenamiento entrenamientoDeB = entrenamientoRepository.save(new Entrenamiento(usuarioB, HOY));
        serieRepository.save(new Serie(entrenamientoDeB, sentadilla, new BigDecimal("100"), 1));

        assertThat(servicio(usuarioA).obtenerUltimoPorGrupoMuscular(pierna.getId())).isEmpty();
    }
}

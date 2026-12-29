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

        Entrenamiento entrenamiento = servicio(usuario).crear(HOY.minusDays(3));

        assertThat(entrenamiento.getId()).isNotNull();
        assertThat(entrenamiento.getFecha()).isEqualTo(HOY.minusDays(3));
    }

    @Test
    void usaHoySiNoSeEnviaFecha() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));

        Entrenamiento entrenamiento = servicio(usuario).crear(null);

        assertThat(entrenamiento.getFecha()).isEqualTo(HOY);
    }

    @Test
    void rechazaFechaFutura() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        EntrenamientoService servicio = servicio(usuario);

        assertThatThrownBy(() -> servicio.crear(HOY.plusDays(1)))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("No se puede registrar un entrenamiento en el futuro.");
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
        Ejercicio sentadilla = ejercicioRepository.save(new Ejercicio("Sentadilla", "sentadilla-" + System.nanoTime(), pierna));
        Ejercicio pressBanca = ejercicioRepository.save(new Ejercicio("Press banca", "press-banca-" + System.nanoTime(), pecho));

        Entrenamiento entrenamientoViejo = entrenamientoRepository.save(new Entrenamiento(usuario, HOY.minusDays(7)));
        serieRepository.save(new Serie(entrenamientoViejo, sentadilla, new BigDecimal("80")));

        Entrenamiento entrenamientoReciente = entrenamientoRepository.save(new Entrenamiento(usuario, HOY.minusDays(1)));
        serieRepository.save(new Serie(entrenamientoReciente, sentadilla, new BigDecimal("90")));
        serieRepository.save(new Serie(entrenamientoReciente, pressBanca, new BigDecimal("45")));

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
                new Ejercicio("Sentadilla", "sentadilla-" + System.nanoTime(), pierna));
        Entrenamiento entrenamientoDeB = entrenamientoRepository.save(new Entrenamiento(usuarioB, HOY));
        serieRepository.save(new Serie(entrenamientoDeB, sentadilla, new BigDecimal("100")));

        assertThat(servicio(usuarioA).obtenerUltimoPorGrupoMuscular(pierna.getId())).isEmpty();
    }
}

package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import io.github.juanjose1809.webpersonal.auth.UsuarioActualProvider;
import io.github.juanjose1809.webpersonal.auth.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SerieServiceTest {

    @Autowired
    private SerieRepository serieRepository;
    @Autowired
    private EntrenamientoRepository entrenamientoRepository;
    @Autowired
    private EjercicioRepository ejercicioRepository;
    @Autowired
    private GrupoMuscularRepository grupoMuscularRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    private SerieService servicioComo(Usuario usuarioActual) {
        UsuarioActualProvider provider = new UsuarioActualProvider(usuarioRepository) {
            @Override
            public Usuario obtener() {
                return usuarioActual;
            }
        };
        return new SerieService(serieRepository, entrenamientoRepository, ejercicioRepository, provider);
    }

    private Ejercicio nuevoEjercicioActivo(Usuario dueño) {
        long sufijo = System.nanoTime();
        GrupoMuscular grupo = grupoMuscularRepository.save(new GrupoMuscular("Pierna-test-" + sufijo));
        return ejercicioRepository.save(new Ejercicio(dueño, "Sentadilla-" + sufijo, "sentadilla-" + sufijo, grupo));
    }

    @Test
    void creaUnaSerieConPesoValido() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(usuario, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(usuario);

        Serie serie = servicioComo(usuario).crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));

        assertThat(serie.getId()).isNotNull();
        assertThat(serie.getPeso()).isEqualByComparingTo("90");
    }

    @Test
    void rechazaPesoNegativo() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(usuario, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(usuario);
        SerieService servicio = servicioComo(usuario);

        assertThatThrownBy(() -> servicio.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("-1")))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El peso debe ser 0 o mayor.");
    }

    @Test
    void corrigeElPesoDeUnaSerie() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(usuario, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(usuario);
        SerieService servicio = servicioComo(usuario);
        Serie serie = servicio.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));

        Serie corregida = servicio.corregir(serie.getId(), null, new BigDecimal("95"));

        assertThat(corregida.getPeso()).isEqualByComparingTo("95");
    }

    @Test
    void borraUnaSerie() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(usuario, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(usuario);
        SerieService servicio = servicioComo(usuario);
        Serie serie = servicio.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));

        servicio.borrar(serie.getId());

        assertThat(serieRepository.findById(serie.getId())).isEmpty();
    }

    @Test
    void borrarLaUltimaSerieDeUnEntrenamientoBorraElEntrenamiento() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(usuario, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(usuario);
        SerieService servicio = servicioComo(usuario);
        Serie serie = servicio.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));

        servicio.borrar(serie.getId());

        assertThat(entrenamientoRepository.findById(entrenamiento.getId())).isEmpty();
    }

    @Test
    void borrarUnaSerieDeVariasNoBorraElEntrenamiento() {
        Usuario usuario = usuarioRepository.save(new Usuario("Usuario de prueba", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(usuario, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(usuario);
        SerieService servicio = servicioComo(usuario);
        Serie primera = servicio.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));
        servicio.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("95"));

        servicio.borrar(primera.getId());

        assertThat(entrenamientoRepository.findById(entrenamiento.getId())).isPresent();
    }

    @Test
    void unUsuarioNoPuedeTocarLaSerieDeOtro() {
        Usuario dueño = usuarioRepository.save(new Usuario("Dueño", "hash-no-importa-en-tests"));
        Usuario otro = usuarioRepository.save(new Usuario("Otro", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(dueño, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(dueño);
        Serie serie = servicioComo(dueño).crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("90"));
        SerieService servicioComoOtro = servicioComo(otro);

        assertThatThrownBy(() -> servicioComoOtro.corregir(serie.getId(), null, new BigDecimal("1")))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Serie no encontrada.");
        assertThatThrownBy(() -> servicioComoOtro.borrar(serie.getId()))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Serie no encontrada.");
    }

    @Test
    void noPermiteCrearSerieEnEntrenamientoDeOtroUsuario() {
        Usuario dueño = usuarioRepository.save(new Usuario("Dueño", "hash-no-importa-en-tests"));
        Usuario otro = usuarioRepository.save(new Usuario("Otro", "hash-no-importa-en-tests"));
        Entrenamiento entrenamiento = entrenamientoRepository.save(new Entrenamiento(dueño, LocalDate.now()));
        Ejercicio ejercicio = nuevoEjercicioActivo(dueño);
        SerieService servicioComoOtro = servicioComo(otro);

        assertThatThrownBy(() -> servicioComoOtro.crear(entrenamiento.getId(), ejercicio.getId(), new BigDecimal("1")))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Entrenamiento no encontrado.");
    }
}

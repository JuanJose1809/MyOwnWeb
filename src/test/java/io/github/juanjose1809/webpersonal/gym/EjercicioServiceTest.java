package io.github.juanjose1809.webpersonal.gym;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(EjercicioService.class)
class EjercicioServiceTest {

    @Autowired
    private EjercicioService ejercicioService;

    @Autowired
    private GrupoMuscularRepository grupoMuscularRepository;

    @Autowired
    private EjercicioRepository ejercicioRepository;

    @Test
    void creaUnEjercicioNuevo() {
        GrupoMuscular pierna = grupoMuscularRepository.save(nuevoGrupo("Pierna"));

        Ejercicio creado = ejercicioService.crear("Sentadilla", pierna.getId());

        assertThat(creado.getId()).isNotNull();
        assertThat(creado.getNombre()).isEqualTo("Sentadilla");
        assertThat(creado.isActivo()).isTrue();
    }

    @Test
    void noCreaDuplicadoEscritoDistinto() {
        GrupoMuscular pecho = grupoMuscularRepository.save(nuevoGrupo("Pecho"));
        Ejercicio original = ejercicioService.crear("Press banca", pecho.getId());

        Ejercicio repetido = ejercicioService.crear("  Press Banca  ", pecho.getId());

        assertThat(repetido.getId()).isEqualTo(original.getId());
        assertThat(ejercicioRepository.findByNombreNormalizado("press banca")).contains(original);
    }

    @Test
    void fallaSiGrupoMuscularNoExiste() {
        assertThatThrownBy(() -> ejercicioService.crear("Curl", 999_999L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("Grupo muscular no encontrado.");
    }

    @Test
    void fallaSiNombreEstaVacio() {
        GrupoMuscular brazo = grupoMuscularRepository.save(nuevoGrupo("Brazo"));

        assertThatThrownBy(() -> ejercicioService.crear("   ", brazo.getId()))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessage("El nombre del ejercicio es obligatorio.");
    }

    @Test
    void desactivarLoSacaDeActivosYVolverACrearloLoReactiva() {
        GrupoMuscular espalda = grupoMuscularRepository.save(nuevoGrupo("Espalda"));
        Ejercicio ejercicio = ejercicioService.crear("Remo", espalda.getId());

        ejercicioService.desactivar(ejercicio.getId());
        assertThat(ejercicioRepository.findById(ejercicio.getId()).orElseThrow().isActivo()).isFalse();
        assertThat(ejercicioService.listarActivos(null)).noneMatch(e -> e.getId().equals(ejercicio.getId()));

        Ejercicio reactivado = ejercicioService.crear("remo", espalda.getId());

        assertThat(reactivado.getId()).isEqualTo(ejercicio.getId());
        assertThat(reactivado.isActivo()).isTrue();
    }

    private static GrupoMuscular nuevoGrupo(String nombre) {
        return new GrupoMuscular(nombre + "-test-" + System.nanoTime());
    }
}

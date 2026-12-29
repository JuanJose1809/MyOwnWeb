package io.github.juanjose1809.webpersonal.gym;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Regla 7: toda consulta pide el usuario, para que ninguna devuelva ejercicios de otro. */
public interface EjercicioRepository extends JpaRepository<Ejercicio, Long> {

    Optional<Ejercicio> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Ejercicio> findByUsuarioIdAndNombreNormalizado(Long usuarioId, String nombreNormalizado);

    List<Ejercicio> findByUsuarioIdAndActivoTrue(Long usuarioId);

    List<Ejercicio> findByUsuarioIdAndActivoTrueAndGrupoMuscularId(Long usuarioId, Long grupoMuscularId);
}

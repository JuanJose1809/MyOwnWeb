package io.github.juanjose1809.webpersonal.gym;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EjercicioRepository extends JpaRepository<Ejercicio, Long> {

    Optional<Ejercicio> findByNombreNormalizado(String nombreNormalizado);

    List<Ejercicio> findByActivoTrue();

    List<Ejercicio> findByActivoTrueAndGrupoMuscularId(Long grupoMuscularId);
}

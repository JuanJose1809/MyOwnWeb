package io.github.juanjose1809.webpersonal.gym;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GrupoMuscularRepository extends JpaRepository<GrupoMuscular, Long> {

    Optional<GrupoMuscular> findByNombre(String nombre);
}

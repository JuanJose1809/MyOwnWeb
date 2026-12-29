package io.github.juanjose1809.webpersonal.gym;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SerieRepository extends JpaRepository<Serie, Long> {

    List<Serie> findByEntrenamientoId(Long entrenamientoId);
}

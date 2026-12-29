package io.github.juanjose1809.webpersonal.gym;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SerieRepository extends JpaRepository<Serie, Long> {

    List<Serie> findByEntrenamientoIdOrderByOrdenAscIdAsc(Long entrenamientoId);

    List<Serie> findByEntrenamientoIdAndEjercicioIdOrderByOrdenAsc(Long entrenamientoId, Long ejercicioId);

    boolean existsByEntrenamientoId(Long entrenamientoId);

    /** Regla 16: el número más alto ya usado, o 0 si ese ejercicio aún no tiene series ese día. */
    @Query("""
            select coalesce(max(s.orden), 0) from Serie s
            where s.entrenamiento.id = :entrenamientoId and s.ejercicio.id = :ejercicioId
            """)
    int ultimoOrden(@Param("entrenamientoId") Long entrenamientoId, @Param("ejercicioId") Long ejercicioId);
}

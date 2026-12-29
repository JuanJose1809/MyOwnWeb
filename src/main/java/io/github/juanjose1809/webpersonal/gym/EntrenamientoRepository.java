package io.github.juanjose1809.webpersonal.gym;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface EntrenamientoRepository extends JpaRepository<Entrenamiento, Long> {

    /**
     * Regla 5 de gym.md: para saber la última vez que se entrenó un grupo muscular,
     * se busca el entrenamiento más reciente del usuario que tenga al menos una serie
     * de un ejercicio de ese grupo. Se usa Pageable en vez de LIMIT porque Spring Data
     * no soporta "top 1" sobre un EXISTS con subconsulta derivada del nombre del método.
     */
    @Query("""
            select e from Entrenamiento e
            where e.usuario.id = :usuarioId
              and exists (
                  select 1 from Serie s
                  where s.entrenamiento = e
                    and s.ejercicio.grupoMuscular.id = :grupoMuscularId
              )
            order by e.fecha desc, e.id desc
            """)
    List<Entrenamiento> buscarUltimoPorUsuarioYGrupoMuscular(
            @Param("usuarioId") Long usuarioId,
            @Param("grupoMuscularId") Long grupoMuscularId,
            Pageable pageable);

    List<Entrenamiento> findByUsuarioIdAndFechaBetweenOrderByFechaDescIdDesc(
            Long usuarioId, LocalDate desde, LocalDate hasta);
}

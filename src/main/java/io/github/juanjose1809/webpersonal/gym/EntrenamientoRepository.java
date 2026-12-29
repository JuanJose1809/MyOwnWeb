package io.github.juanjose1809.webpersonal.gym;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EntrenamientoRepository extends JpaRepository<Entrenamiento, Long> {

    /**
     * Regla 16: bloquea el entrenamiento mientras se numeran sus series, para que
     * dos peticiones a la vez no reciban el mismo número. Regla 7: pide el usuario.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Entrenamiento e where e.id = :id and e.usuario.id = :usuarioId")
    Optional<Entrenamiento> bloquear(@Param("id") Long id, @Param("usuarioId") Long usuarioId);

    /** Igual que bloquear, pero a partir de una de sus series. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select e from Entrenamiento e
            where e.usuario.id = :usuarioId
              and e.id = (select s.entrenamiento.id from Serie s where s.id = :serieId)
            """)
    Optional<Entrenamiento> bloquearPorSerie(@Param("serieId") Long serieId, @Param("usuarioId") Long usuarioId);

    boolean existsByUsuarioId(Long usuarioId);

    /** Regla 15: solo puede haber un entrenamiento por usuario y fecha. */
    Optional<Entrenamiento> findByUsuarioIdAndFecha(Long usuarioId, LocalDate fecha);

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

package io.github.juanjose1809.webpersonal.habitos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface HojaDelMesRepository extends JpaRepository<HojaDelMes, Long> {

    Optional<HojaDelMes> findByUsuarioIdAndMes(Long usuarioId, LocalDate mes);

    Optional<HojaDelMes> findFirstByUsuarioIdAndMesLessThanOrderByMesDesc(Long usuarioId, LocalDate mes);

    /**
     * Devuelve 1 si la creó y 0 si ya existía. Si dos peticiones abren el mismo mes
     * a la vez, la segunda espera a la primera y recibe 0, sin error.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into habitos_hojas (usuario_id, mes, notas) values (:usuarioId, :mes, '')
            on conflict (usuario_id, mes) do nothing
            """)
    int crearSiFalta(@Param("usuarioId") Long usuarioId, @Param("mes") LocalDate mes);

    void deleteByUsuarioId(Long usuarioId);
}

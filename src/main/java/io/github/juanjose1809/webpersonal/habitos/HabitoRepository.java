package io.github.juanjose1809.webpersonal.habitos;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HabitoRepository extends JpaRepository<Habito, Long> {

    List<Habito> findByHojaIdOrderById(Long hojaId);

    /** Bloquea la fila para que dos marcas a la vez en la misma casilla no choquen. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Habito h where h.id = :id and h.hoja.usuario.id = :usuarioId")
    Optional<Habito> bloquear(@Param("id") Long id, @Param("usuarioId") Long usuarioId);

    void deleteByHojaUsuarioId(Long usuarioId);
}

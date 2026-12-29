package io.github.juanjose1809.webpersonal.pendientes;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PendienteRepository extends JpaRepository<Pendiente, Long> {

    List<Pendiente> findByUsuarioIdOrderById(Long usuarioId);

    /** Bloquea la fila para que dos clics seguidos en + o − no se pisen. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pendiente p where p.id = :id and p.usuario.id = :usuarioId")
    Optional<Pendiente> bloquear(@Param("id") Long id, @Param("usuarioId") Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}

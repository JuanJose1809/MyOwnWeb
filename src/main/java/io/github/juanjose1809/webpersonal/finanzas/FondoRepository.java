package io.github.juanjose1809.webpersonal.finanzas;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FondoRepository extends JpaRepository<Fondo, Long> {

    List<Fondo> findByUsuarioIdOrderById(Long usuarioId);

    Optional<Fondo> findByIdAndUsuarioId(Long id, Long usuarioId);

    /** El fondo del usuario que tiene ese movimiento. */
    Optional<Fondo> findByMovimientosIdAndUsuarioId(Long movimientoId, Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}

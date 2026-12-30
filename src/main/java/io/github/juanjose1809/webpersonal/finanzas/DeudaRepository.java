package io.github.juanjose1809.webpersonal.finanzas;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeudaRepository extends JpaRepository<Deuda, Long> {

    List<Deuda> findByUsuarioIdOrderByFechaAscIdAsc(Long usuarioId);

    Optional<Deuda> findByIdAndUsuarioId(Long id, Long usuarioId);

    /** La deuda del usuario en la que está esa persona. */
    Optional<Deuda> findByPersonasIdAndUsuarioId(Long personaId, Long usuarioId);

    /** La deuda del usuario en la que está ese aumento o abono. */
    Optional<Deuda> findByPersonasAjustesIdAndUsuarioId(Long ajusteId, Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}

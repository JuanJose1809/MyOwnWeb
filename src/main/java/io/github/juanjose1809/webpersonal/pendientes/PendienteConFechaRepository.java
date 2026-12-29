package io.github.juanjose1809.webpersonal.pendientes;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PendienteConFechaRepository extends JpaRepository<PendienteConFecha, Long> {

    /** Regla 23: en cada día, lo más urgente primero; a igual urgencia, lo que se agregó primero. */
    List<PendienteConFecha> findByUsuarioIdAndFechaBetweenOrderByFechaAscUrgenciaDescIdAsc(
            Long usuarioId, LocalDate desde, LocalDate hasta);

    Optional<PendienteConFecha> findByIdAndUsuarioId(Long id, Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}

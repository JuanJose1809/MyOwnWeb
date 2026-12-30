package io.github.juanjose1809.webpersonal.bot;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

interface ConexionBotRepository extends JpaRepository<ConexionBot, Long> {

    /** Bloquea la fila para que dos mensajes seguidos de la misma persona se atiendan uno a uno. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ConexionBot c where c.canal = :canal and c.personaId = :personaId")
    Optional<ConexionBot> bloquear(@Param("canal") Canal canal, @Param("personaId") String personaId);

    boolean existsByCanalAndPersonaId(Canal canal, String personaId);

    boolean existsByUsuarioIdAndCanal(Long usuarioId, Canal canal);

    void deleteByUsuarioIdAndCanal(Long usuarioId, Canal canal);
}

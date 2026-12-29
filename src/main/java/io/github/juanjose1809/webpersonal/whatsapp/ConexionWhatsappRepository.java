package io.github.juanjose1809.webpersonal.whatsapp;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

interface ConexionWhatsappRepository extends JpaRepository<ConexionWhatsapp, Long> {

    /** Bloquea la fila para que dos mensajes seguidos de la misma persona se atiendan uno a uno. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ConexionWhatsapp c where c.whatsappId = :whatsappId")
    Optional<ConexionWhatsapp> bloquear(@Param("whatsappId") String whatsappId);

    boolean existsByWhatsappId(String whatsappId);

    boolean existsByUsuarioId(Long usuarioId);

    void deleteByUsuarioId(Long usuarioId);
}

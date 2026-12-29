package io.github.juanjose1809.webpersonal.whatsapp;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

interface CodigoWhatsappRepository extends JpaRepository<CodigoWhatsapp, Long> {

    Optional<CodigoWhatsapp> findByUsuarioId(Long usuarioId);

    Optional<CodigoWhatsapp> findByCodigoHashAndVenceEnAfter(String codigoHash, Instant ahora);
}

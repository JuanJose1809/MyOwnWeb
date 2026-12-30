package io.github.juanjose1809.webpersonal.bot;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

interface CodigoBotRepository extends JpaRepository<CodigoBot, Long> {

    Optional<CodigoBot> findByUsuarioIdAndCanal(Long usuarioId, Canal canal);

    Optional<CodigoBot> findByCodigoHashAndCanalAndVenceEnAfter(String codigoHash, Canal canal, Instant ahora);
}

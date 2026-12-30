package io.github.juanjose1809.webpersonal.bot;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Código para conectar un canal. Solo se guarda su hash, y hay uno por cuenta y canal. */
@Entity
@Table(name = "whatsapp_codigos")
class CodigoBot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Canal canal;

    @Column(name = "codigo_hash", nullable = false, length = 64)
    private String codigoHash;

    @Column(name = "vence_en", nullable = false)
    private Instant venceEn;

    protected CodigoBot() {
    }

    CodigoBot(Usuario usuario, Canal canal) {
        this.usuario = usuario;
        this.canal = canal;
    }

    Usuario getUsuario() {
        return usuario;
    }

    void renovar(String codigoHash, Instant venceEn) {
        this.codigoHash = codigoHash;
        this.venceEn = venceEn;
    }
}

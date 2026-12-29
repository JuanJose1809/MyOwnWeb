package io.github.juanjose1809.webpersonal.whatsapp;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Código para conectar un WhatsApp. Solo se guarda su hash, y hay uno por cuenta. */
@Entity
@Table(name = "whatsapp_codigos")
class CodigoWhatsapp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Column(name = "codigo_hash", nullable = false, length = 64)
    private String codigoHash;

    @Column(name = "vence_en", nullable = false)
    private Instant venceEn;

    protected CodigoWhatsapp() {
    }

    CodigoWhatsapp(Usuario usuario) {
        this.usuario = usuario;
    }

    Usuario getUsuario() {
        return usuario;
    }

    void renovar(String codigoHash, Instant venceEn) {
        this.codigoHash = codigoHash;
        this.venceEn = venceEn;
    }
}

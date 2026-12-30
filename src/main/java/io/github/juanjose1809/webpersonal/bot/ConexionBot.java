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

/** Regla 20 de whatsapp.md, en cada canal: una conexión por cuenta y una cuenta por persona. */
@Entity
@Table(name = "whatsapp_conexiones")
class ConexionBot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Canal canal;

    /** Quién es en su canal: el identificador que Meta envía siempre, o el número de usuario de Telegram. */
    @Column(name = "whatsapp_id", nullable = false)
    private String personaId;

    @Column(nullable = false, length = 50)
    private String paso;

    @Column(nullable = false, columnDefinition = "text")
    private String datos;

    @Column(columnDefinition = "text")
    private String deshacer;

    @Column(name = "ultimo_mensaje", nullable = false)
    private Instant ultimoMensaje;

    protected ConexionBot() {
    }

    ConexionBot(Usuario usuario, Canal canal, String personaId, Instant ahora) {
        this.usuario = usuario;
        this.canal = canal;
        this.personaId = personaId;
        this.ultimoMensaje = ahora;
        this.paso = Estado.MENU.paso();
        this.datos = "{}";
    }

    Usuario getUsuario() {
        return usuario;
    }

    String getPaso() {
        return paso;
    }

    String getDatos() {
        return datos;
    }

    String getDeshacer() {
        return deshacer;
    }

    Instant getUltimoMensaje() {
        return ultimoMensaje;
    }

    void actualizar(String paso, String datos, String deshacer, Instant ultimoMensaje) {
        this.paso = paso;
        this.datos = datos;
        this.deshacer = deshacer;
        this.ultimoMensaje = ultimoMensaje;
    }
}

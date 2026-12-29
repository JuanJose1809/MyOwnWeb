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

/** Regla 20 de whatsapp.md: un WhatsApp por cuenta y una cuenta por WhatsApp. */
@Entity
@Table(name = "whatsapp_conexiones")
class ConexionWhatsapp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    /** El identificador que Meta envía siempre. El teléfono puede no llegar. */
    @Column(name = "whatsapp_id", nullable = false, unique = true)
    private String whatsappId;

    @Column(nullable = false, length = 50)
    private String paso;

    @Column(nullable = false, columnDefinition = "text")
    private String datos;

    @Column(columnDefinition = "text")
    private String deshacer;

    @Column(name = "ultimo_mensaje", nullable = false)
    private Instant ultimoMensaje;

    protected ConexionWhatsapp() {
    }

    ConexionWhatsapp(Usuario usuario, String whatsappId, Instant ahora) {
        this.usuario = usuario;
        this.whatsappId = whatsappId;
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

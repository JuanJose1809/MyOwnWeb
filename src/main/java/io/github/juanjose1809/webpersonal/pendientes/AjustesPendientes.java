package io.github.juanjose1809.webpersonal.pendientes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Regla 2: el título del cuadro Estudio que escribió cada usuario. */
@Entity
@Table(name = "pendientes_ajustes")
public class AjustesPendientes {

    @Id
    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "titulo_estudio", nullable = false, length = 500)
    private String tituloEstudio;

    protected AjustesPendientes() {
    }

    public AjustesPendientes(Long usuarioId, String tituloEstudio) {
        this.usuarioId = usuarioId;
        this.tituloEstudio = tituloEstudio;
    }

    public String getTituloEstudio() {
        return tituloEstudio;
    }
}

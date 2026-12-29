package io.github.juanjose1809.webpersonal.gym;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;

/**
 * Regla 15: la base también impide dos entrenamientos del mismo usuario en la
 * misma fecha, para que no dependa solo de la comprobación del servicio.
 */
@Entity
@Table(name = "entrenamientos", uniqueConstraints = @UniqueConstraint(
        name = "uk_entrenamiento_usuario_fecha", columnNames = {"usuario_id", "fecha"}))
public class Entrenamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate fecha;

    protected Entrenamiento() {
    }

    public Entrenamiento(Usuario usuario, LocalDate fecha) {
        this.usuario = usuario;
        this.fecha = fecha;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public LocalDate getFecha() {
        return fecha;
    }
}

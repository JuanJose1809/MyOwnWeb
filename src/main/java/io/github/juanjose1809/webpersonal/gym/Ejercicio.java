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

/**
 * nombreNormalizado existe solo para la regla 10 de gym.md: bloquear duplicados
 * escritos distinto (may/min, espacios). nombre conserva lo que escribió el usuario.
 * Regla 3: cada ejercicio es de un usuario, por eso el nombre es único por usuario
 * y no en toda la tabla.
 */
@Entity
@Table(name = "ejercicios", uniqueConstraints = @UniqueConstraint(
        name = "uk_ejercicio_usuario_nombre", columnNames = {"usuario_id", "nombre_normalizado"}))
public class Ejercicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private String nombre;

    @Column(name = "nombre_normalizado", nullable = false)
    private String nombreNormalizado;

    @ManyToOne(optional = false)
    @JoinColumn(name = "grupo_muscular_id", nullable = false)
    private GrupoMuscular grupoMuscular;

    @Column(nullable = false)
    private boolean activo;

    protected Ejercicio() {
    }

    public Ejercicio(Usuario usuario, String nombre, String nombreNormalizado, GrupoMuscular grupoMuscular) {
        this.usuario = usuario;
        this.nombre = nombre;
        this.nombreNormalizado = nombreNormalizado;
        this.grupoMuscular = grupoMuscular;
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getNombre() {
        return nombre;
    }

    public String getNombreNormalizado() {
        return nombreNormalizado;
    }

    public GrupoMuscular getGrupoMuscular() {
        return grupoMuscular;
    }

    public boolean isActivo() {
        return activo;
    }

    public void desactivar() {
        this.activo = false;
    }

    public void activar() {
        this.activo = true;
    }
}

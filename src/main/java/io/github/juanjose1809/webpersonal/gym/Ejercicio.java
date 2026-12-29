package io.github.juanjose1809.webpersonal.gym;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * nombreNormalizado existe solo para la regla 10 de gym.md: bloquear duplicados
 * escritos distinto (may/min, espacios). nombre conserva lo que escribió el usuario.
 */
@Entity
@Table(name = "ejercicios")
public class Ejercicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(name = "nombre_normalizado", nullable = false, unique = true)
    private String nombreNormalizado;

    @ManyToOne(optional = false)
    @JoinColumn(name = "grupo_muscular_id", nullable = false)
    private GrupoMuscular grupoMuscular;

    @Column(nullable = false)
    private boolean activo;

    protected Ejercicio() {
    }

    public Ejercicio(String nombre, String nombreNormalizado, GrupoMuscular grupoMuscular) {
        this.nombre = nombre;
        this.nombreNormalizado = nombreNormalizado;
        this.grupoMuscular = grupoMuscular;
        this.activo = true;
    }

    public Long getId() {
        return id;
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

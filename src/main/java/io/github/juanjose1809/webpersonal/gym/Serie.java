package io.github.juanjose1809.webpersonal.gym;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "series")
public class Serie {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "entrenamiento_id", nullable = false)
    private Entrenamiento entrenamiento;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ejercicio_id", nullable = false)
    private Ejercicio ejercicio;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal peso;

    protected Serie() {
    }

    public Serie(Entrenamiento entrenamiento, Ejercicio ejercicio, BigDecimal peso) {
        this.entrenamiento = entrenamiento;
        this.ejercicio = ejercicio;
        this.peso = peso;
    }

    public Long getId() {
        return id;
    }

    public Entrenamiento getEntrenamiento() {
        return entrenamiento;
    }

    public Ejercicio getEjercicio() {
        return ejercicio;
    }

    public BigDecimal getPeso() {
        return peso;
    }

    public void setEjercicio(Ejercicio ejercicio) {
        this.ejercicio = ejercicio;
    }

    public void setPeso(BigDecimal peso) {
        this.peso = peso;
    }
}

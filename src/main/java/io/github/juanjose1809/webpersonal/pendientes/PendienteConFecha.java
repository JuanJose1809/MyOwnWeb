package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "pendientes_con_fecha")
public class PendienteConFecha {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, length = 500)
    private String concepto;

    @Column(nullable = false)
    private int urgencia;

    @Column(nullable = false)
    private boolean borrado;

    protected PendienteConFecha() {
    }

    public PendienteConFecha(Usuario usuario, LocalDate fecha, String concepto, int urgencia) {
        this.usuario = usuario;
        this.fecha = fecha;
        this.concepto = concepto;
        this.urgencia = urgencia;
    }

    public void editar(String concepto, int urgencia) {
        this.concepto = concepto;
        this.urgencia = urgencia;
    }

    public void setBorrado(boolean borrado) {
        this.borrado = borrado;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getConcepto() {
        return concepto;
    }

    public int getUrgencia() {
        return urgencia;
    }

    public boolean isBorrado() {
        return borrado;
    }
}

package io.github.juanjose1809.webpersonal.habitos;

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
import java.time.YearMonth;

@Entity
@Table(name = "habitos_hojas")
public class HojaDelMes {

    static final int LARGO_NOTAS = 10000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate mes;

    @Column(nullable = false, length = LARGO_NOTAS)
    private String notas = "";

    protected HojaDelMes() {
    }

    public HojaDelMes(Usuario usuario, YearMonth mes) {
        this.usuario = usuario;
        this.mes = mes.atDay(1);
    }

    public void setNotas(String notas) {
        this.notas = notas;
    }

    public Long getId() {
        return id;
    }

    public YearMonth getMes() {
        return YearMonth.from(mes);
    }

    public String getNotas() {
        return notas;
    }
}

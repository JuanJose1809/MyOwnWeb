package io.github.juanjose1809.webpersonal.pendientes;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/** Pendiente sin fecha. "Borrado" es tachado (hecho), no eliminado (regla 11). */
@Entity
@Table(name = "pendientes")
public class Pendiente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ListaPendientes lista;

    @Column(nullable = false, length = 500)
    private String texto;

    private Integer numero;

    /** De 0 a 100, solo en Estudio. */
    private Integer avance;

    @Column(precision = 14, scale = 2)
    private BigDecimal precio;

    @Column(name = "mes_completado")
    private LocalDate mesCompletado;

    protected Pendiente() {
    }

    public Pendiente(Usuario usuario, ListaPendientes lista, String texto, Integer numero, BigDecimal precio) {
        this.usuario = usuario;
        this.lista = lista;
        this.texto = texto;
        this.numero = numero;
        this.avance = lista.llevaAvance() ? 0 : null;
        this.precio = precio;
    }

    public void editar(String texto, BigDecimal precio) {
        this.texto = texto;
        this.precio = precio;
    }

    /** Si ya estaba borrado conserva el mes en que se completó. */
    public void borrar(YearMonth mes) {
        if (mesCompletado == null) {
            mesCompletado = mes.atDay(1);
        }
    }

    public void quitarBorrado() {
        mesCompletado = null;
    }

    public boolean isBorrado() {
        return mesCompletado != null;
    }

    public YearMonth getMesCompletado() {
        return mesCompletado == null ? null : YearMonth.from(mesCompletado);
    }

    public void setNumero(int numero) {
        this.numero = numero;
    }

    public void setAvance(int avance) {
        this.avance = avance;
    }

    public Long getId() {
        return id;
    }

    public ListaPendientes getLista() {
        return lista;
    }

    public String getTexto() {
        return texto;
    }

    public Integer getNumero() {
        return numero;
    }

    /** Vacío fuera de Estudio. */
    public Integer getAvance() {
        return avance == null && lista.llevaAvance() ? Integer.valueOf(0) : avance;
    }

    public BigDecimal getPrecio() {
        return precio;
    }
}

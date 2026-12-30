package io.github.juanjose1809.webpersonal.finanzas;

import io.github.juanjose1809.webpersonal.auth.Usuario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Deuda a cobrar: lo que otros le deben al usuario. */
@Entity
@Table(name = "deudas")
public class Deuda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "monto_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "me_incluyo", nullable = false)
    private boolean meIncluyo;

    /** Regla 21: cuándo se espera que paguen. Puede faltar. */
    @Column(name = "fecha_pago")
    private LocalDate fechaPago;

    @OneToMany(mappedBy = "deuda", fetch = FetchType.EAGER, cascade = CascadeType.ALL, orphanRemoval = true)
    @Fetch(FetchMode.SUBSELECT)
    @OrderBy("id")
    private List<PersonaDeuda> personas = new ArrayList<>();

    protected Deuda() {
    }

    public Deuda(Usuario usuario, LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo, List<String> nombres) {
        this.usuario = usuario;
        this.fecha = fecha;
        this.montoTotal = montoTotal;
        this.meIncluyo = meIncluyo;
        nombres.forEach(nombre -> personas.add(new PersonaDeuda(this, nombre)));
    }

    void cambiar(LocalDate fecha, BigDecimal montoTotal, boolean meIncluyo) {
        this.fecha = fecha;
        this.montoTotal = montoTotal;
        this.meIncluyo = meIncluyo;
    }

    public void setFechaPago(LocalDate fechaPago) {
        this.fechaPago = fechaPago;
    }

    public LocalDate getFechaPago() {
        return fechaPago;
    }

    /** Regla 15: si el usuario se incluye, la cuenta también se divide con él. */
    public int getParticipantes() {
        return personas.size() + (meIncluyo ? 1 : 0);
    }

    public BigDecimal getPorPersona() {
        return partes(1);
    }

    /** Reglas 15 y 19: solo se cobra la parte de los demás, con sus ajustes, y solo a quienes no han pagado. */
    public BigDecimal getPorCobrar() {
        List<PersonaDeuda> sinPagar = personas.stream().filter(persona -> !persona.isPagado()).toList();
        return sinPagar.stream().map(PersonaDeuda::getAjuste).reduce(partes(sinPagar.size()), BigDecimal::add)
                .max(BigDecimal.ZERO); // por los centavos que se redondean en cada parte
    }

    /** La parte propia, que no se cobra. */
    public BigDecimal getMiParte() {
        return partes(meIncluyo ? 1 : 0);
    }

    /** Divide al final, para que tres partes de 100 sumen 100 y no 99,99. */
    private BigDecimal partes(long cuantas) {
        return montoTotal.multiply(BigDecimal.valueOf(cuantas))
                .divide(BigDecimal.valueOf(getParticipantes()), 2, RoundingMode.HALF_UP);
    }

    public Long getId() {
        return id;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public BigDecimal getMontoTotal() {
        return montoTotal;
    }

    public boolean isMeIncluyo() {
        return meIncluyo;
    }

    public List<PersonaDeuda> getPersonas() {
        return personas;
    }
}

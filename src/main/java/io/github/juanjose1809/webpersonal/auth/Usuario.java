package io.github.juanjose1809.webpersonal.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre_usuario", nullable = false, unique = true)
    private String nombreUsuario;

    @Column(name = "contrasena_hash", nullable = false)
    private String contrasenaHash;

    @Column(name = "es_demo", nullable = false)
    private boolean esDemo;

    protected Usuario() {
    }

    public Usuario(String nombreUsuario, String contrasenaHash) {
        this(nombreUsuario, contrasenaHash, false);
    }

    public Usuario(String nombreUsuario, String contrasenaHash, boolean esDemo) {
        this.nombreUsuario = nombreUsuario;
        this.contrasenaHash = contrasenaHash;
        this.esDemo = esDemo;
    }

    public Long getId() {
        return id;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public boolean isEsDemo() {
        return esDemo;
    }
}

package io.github.juanjose1809.webpersonal.comun;

import io.github.juanjose1809.webpersonal.auth.Usuario;

import java.time.LocalDate;

/** Cada módulo la implementa para dar sus datos inventados a la cuenta demo. */
public interface DatosDemo {

    /** Borra lo que la demo tenga en este módulo y lo vuelve a crear con fechas cercanas a hoy. */
    void renovar(Usuario demo, LocalDate hoy);
}

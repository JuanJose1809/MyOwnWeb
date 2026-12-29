package io.github.juanjose1809.webpersonal.finanzas;

/** Regla 7. */
public enum TipoFondo {
    CUENTA, AHORRO, GASTOS, INVERSIONES;

    /** Los gastos acumulados son plata que se debe: restan del Cálculo actual. */
    public boolean resta() {
        return this == GASTOS;
    }
}

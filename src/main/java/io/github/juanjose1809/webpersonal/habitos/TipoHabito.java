package io.github.juanjose1809.webpersonal.habitos;

import java.time.YearMonth;

/** Las secciones DAILY, WEEKLY y MONTHLY de la hoja (regla 1). */
public enum TipoHabito {
    DIARIO, SEMANAL, MENSUAL;

    private static final int SEMANAS = 5;

    /** Cuántas casillas tiene un hábito de este tipo en ese mes. */
    public int casillas(YearMonth mes) {
        return switch (this) {
            case DIARIO -> mes.lengthOfMonth();
            case SEMANAL -> SEMANAS;
            case MENSUAL -> 1;
        };
    }
}

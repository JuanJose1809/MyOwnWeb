package io.github.juanjose1809.webpersonal.whatsapp;

import java.time.LocalDate;

/**
 * Un apartado del menú (gym, pendientes...). BotService lleva la conversación;
 * cada apartado solo define sus pasos. Para sumar uno basta con crear otro
 * componente que implemente esto, con @Order para su puesto en el menú.
 */
interface ApartadoBot {

    /** Prefijo de sus pasos: "gym" para "gym.series". */
    String clave();

    String nombre();

    Estado inicio();

    /**
     * Texto del paso. Se llama al llegar a él y al repetir la pregunta. hoy es
     * siempre el día en Colombia en que se escribió el mensaje.
     */
    Pantalla mostrar(Estado estado, LocalDate hoy);

    Resultado responder(Estado estado, String texto, LocalDate hoy);

    /** A dónde lleva el 0. */
    Estado volver(Estado estado);

    /** Revierte lo guardado. Recibe el mismo texto que entregó en Resultado.deshacer. */
    String deshacer(String datos);
}

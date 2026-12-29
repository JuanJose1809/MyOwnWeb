package io.github.juanjose1809.webpersonal.auth;

/**
 * Aviso de que se acaba de crear una cuenta. Permite que otros módulos preparen
 * sus datos iniciales sin que auth dependa de ellos.
 */
public record UsuarioRegistrado(Usuario usuario) {
}

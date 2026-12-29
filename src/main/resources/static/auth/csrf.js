/**
 * Regla 19 de docs/specs/login.md: todo envío que cambia algo lleva el token
 * que el servidor dejó en la cookie XSRF-TOKEN. Se incluye antes que los demás
 * scripts de la página. Está en /auth/ porque el login y el registro, que son
 * públicos, también lo usan.
 */
function leerTokenCsrf() {
    const cookie = document.cookie.split('; ').find((parte) => parte.startsWith('XSRF-TOKEN='));
    return cookie ? cookie.slice('XSRF-TOKEN='.length) : '';
}

/** Igual que fetch, pero con el token. Las lecturas (GET) no lo necesitan. */
async function enviarConToken(url, opciones) {
    if (!leerTokenCsrf()) {
        // Si la cookie se borró con la página abierta, cualquier lectura trae otra.
        await fetch('/api/auth/yo', { cache: 'no-store' });
    }
    return fetch(url, {
        ...opciones,
        headers: { ...opciones.headers, 'X-XSRF-TOKEN': leerTokenCsrf() },
    });
}

const el = (id) => document.getElementById(id);

const USUARIO_DEMO = 'demo';
const CONTRASENA_DEMO = 'demo1234';

function mostrarError(mensaje) {
    const elemento = el('mensaje-error');
    elemento.textContent = mensaje;
    elemento.hidden = false;
}

function limpiarError() {
    const elemento = el('mensaje-error');
    elemento.hidden = true;
    elemento.textContent = '';
}

async function iniciarSesion(nombreUsuario, contrasena, boton) {
    limpiarError();
    boton.disabled = true;
    try {
        const respuesta = await enviarConToken('/api/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ nombreUsuario, contrasena }),
        });
        if (!respuesta.ok) {
            let mensaje = 'Usuario o contraseña incorrectos.';
            try {
                const cuerpo = await respuesta.json();
                if (cuerpo && cuerpo.mensaje) {
                    mensaje = cuerpo.mensaje;
                }
            } catch (ignorado) {
                // el cuerpo no era JSON, se deja el mensaje genérico
            }
            mostrarError(mensaje);
            return;
        }
        window.location.href = '/pendientes/calendario.html';
    } catch (error) {
        mostrarError('No se pudo conectar. Intenta de nuevo.');
    } finally {
        boton.disabled = false;
    }
}

el('form-login').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const nombreUsuario = el('nombreUsuario').value.trim();
    const contrasena = el('contrasena').value;
    if (!nombreUsuario || !contrasena) {
        return;
    }
    iniciarSesion(nombreUsuario, contrasena, evento.submitter);
});

el('boton-demo').addEventListener('click', (evento) => {
    iniciarSesion(USUARIO_DEMO, CONTRASENA_DEMO, evento.currentTarget);
});

const el = (id) => document.getElementById(id);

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

async function peticion(url, opciones) {
    const respuesta = await enviarConToken(url, opciones);
    if (!respuesta.ok) {
        let mensaje = 'Ocurrió un error.';
        try {
            const cuerpo = await respuesta.json();
            if (cuerpo && cuerpo.mensaje) {
                mensaje = cuerpo.mensaje;
            }
        } catch (ignorado) {
            // el cuerpo no era JSON, se deja el mensaje genérico
        }
        throw new Error(mensaje);
    }
    return respuesta;
}

el('form-registro').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    limpiarError();

    const nombreUsuario = el('nombreUsuario').value.trim();
    const contrasena = el('contrasena').value;
    const codigoInvitacion = el('codigoInvitacion').value.trim();
    const confirmarContrasena = el('confirmarContrasena').value;

    if (!nombreUsuario || !contrasena) {
        return;
    }
    if (contrasena !== confirmarContrasena) {
        mostrarError('Las contraseñas no coinciden.');
        return;
    }

    const boton = evento.submitter;
    boton.disabled = true;
    try {
        await peticion('/api/auth/registro', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ nombreUsuario, contrasena, codigoInvitacion }),
        });
        await peticion('/api/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ nombreUsuario, contrasena }),
        });
        window.location.href = '/pendientes/calendario.html';
    } catch (error) {
        mostrarError(error.message);
    } finally {
        boton.disabled = false;
    }
});

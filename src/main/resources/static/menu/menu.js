(function () {
    const CLAVE_MENU_COLAPSADO = 'menu-colapsado';

    // Al volver con el botón Atrás, el navegador puede mostrar la página tal como
    // quedó en memoria, con datos de una sesión ya cerrada. Se pide de nuevo.
    window.addEventListener('pageshow', (evento) => {
        if (evento.persisted) {
            window.location.reload();
        }
    });

    const botonLogout = document.getElementById('boton-logout');

    /** La sesión sigue abierta: hay que decirlo, no mandar al login como si se hubiera cerrado. */
    function avisarQueNoCerro(mensaje) {
        let aviso = document.getElementById('error-logout');
        if (!aviso) {
            aviso = document.createElement('p');
            aviso.id = 'error-logout';
            aviso.className = 'error';
            aviso.setAttribute('role', 'alert');
            botonLogout.after(aviso);
        }
        aviso.textContent = mensaje;
    }

    botonLogout.addEventListener('click', async () => {
        try {
            const respuesta = await enviarConToken('/api/auth/logout', { method: 'POST' });
            if (respuesta.ok) {
                window.location.href = '/auth/login.html';
                return;
            }
        } catch (error) {
            // sin conexión: se avisa igual que con un rechazo
        }
        avisarQueNoCerro('No se cerró la sesión. Recarga la página e intenta de nuevo.');
    });

    const botonToggle = document.getElementById('boton-toggle-menu');
    if (botonToggle) {
        if (localStorage.getItem(CLAVE_MENU_COLAPSADO) === '1') {
            document.body.classList.add('menu-colapsado');
        }
        botonToggle.addEventListener('click', () => {
            document.body.classList.toggle('menu-colapsado');
            localStorage.setItem(
                CLAVE_MENU_COLAPSADO,
                document.body.classList.contains('menu-colapsado') ? '1' : '0'
            );
        });
    }
})();

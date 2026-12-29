(function () {
    const CLAVE_MENU_COLAPSADO = 'menu-colapsado';

    document.getElementById('boton-logout').addEventListener('click', async () => {
        try {
            await fetch('/api/auth/logout', { method: 'POST' });
        } catch (error) {
            // si falla la llamada igual mandamos al login
        }
        window.location.href = '/auth/login.html';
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

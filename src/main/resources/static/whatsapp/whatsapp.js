(function () {
    const FALLO = 'No se pudo completar. Recarga la página e intenta de nuevo.';
    const porId = (id) => document.getElementById(id);

    function mostrarError(mensaje) {
        porId('whatsapp-error').textContent = mensaje || '';
        porId('whatsapp-error').hidden = !mensaje;
    }

    async function cargar() {
        const respuesta = await fetch('/api/whatsapp/conexion', { cache: 'no-store' });
        if (!respuesta.ok) {
            throw new Error('conexion');
        }
        const { disponible, conectado } = await respuesta.json();
        porId('whatsapp-codigo').hidden = true;
        porId('boton-conectar').hidden = conectado || !disponible;
        porId('boton-desconectar').hidden = !conectado;
        porId('whatsapp-estado').textContent = conectado
            ? 'Tu cuenta tiene un WhatsApp conectado.'
            : disponible ? 'Tu cuenta no tiene un WhatsApp conectado.' : 'El bot todavía no está activado.';
    }

    async function enviar(url, metodo) {
        mostrarError('');
        const respuesta = await enviarConToken(url, { method: metodo });
        if (!respuesta.ok) {
            const cuerpo = await respuesta.json().catch(() => ({}));
            mostrarError(cuerpo.mensaje || FALLO);
            return null;
        }
        return respuesta;
    }

    porId('boton-conectar').addEventListener('click', async () => {
        try {
            const respuesta = await enviar('/api/whatsapp/codigo', 'POST');
            if (respuesta) {
                const { codigo, minutos } = await respuesta.json();
                porId('whatsapp-mensaje').textContent = `conectar ${codigo}`;
                porId('whatsapp-vigencia').textContent =
                    `Sirve una sola vez y vence en ${minutos} minutos. Después de enviarlo, recarga esta página.`;
                porId('whatsapp-codigo').hidden = false;
                porId('boton-conectar').textContent = 'Generar otro código';
            }
        } catch (error) {
            mostrarError(FALLO);
        }
    });

    porId('boton-desconectar').addEventListener('click', async () => {
        try {
            if (await enviar('/api/whatsapp/conexion', 'DELETE')) {
                await cargar();
            }
        } catch (error) {
            mostrarError(FALLO);
        }
    });

    cargar().catch(() => mostrarError(FALLO));
})();

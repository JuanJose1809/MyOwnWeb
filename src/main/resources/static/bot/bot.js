(function () {
    const FALLO = 'No se pudo completar. Recarga la página e intenta de nuevo.';
    const NOMBRES = { telegram: 'Telegram', whatsapp: 'WhatsApp' };
    const CADA_CUANTO_REVISA = 4000;

    document.querySelectorAll('[data-canal]').forEach((seccion) => {
        const canal = seccion.dataset.canal;
        const nombre = NOMBRES[canal];
        const parte = (cual) => seccion.querySelector(`[data-parte="${cual}"]`);
        let revision = null;

        function mostrarError(mensaje) {
            parte('error').textContent = mensaje || '';
            parte('error').hidden = !mensaje;
        }

        async function consultar() {
            const respuesta = await fetch(`/api/${canal}/conexion`, { cache: 'no-store' });
            if (!respuesta.ok) {
                throw new Error('conexion');
            }
            return respuesta.json();
        }

        function mostrar({ disponible, conectado, aviso }) {
            clearInterval(revision);
            parte('codigo').hidden = true;
            parte('conectar').hidden = conectado || !disponible;
            parte('conectar').textContent = `Conectar ${nombre}`;
            parte('desconectar').hidden = !conectado;
            const estado = conectado ? `Tu cuenta tiene un ${nombre} conectado.`
                : disponible ? `Tu cuenta no tiene un ${nombre} conectado.` : '';
            parte('estado').textContent = [estado, aviso].filter(Boolean).join(' ');
        }

        /** Mientras el código sirve, la página se entera sola de que ya se conectó. */
        function esperarConexion(minutos) {
            const limite = Date.now() + minutos * 60000;
            clearInterval(revision);
            revision = setInterval(async () => {
                if (Date.now() > limite) {
                    clearInterval(revision);
                    parte('codigo').hidden = true;
                    mostrarError('El código venció. Genera otro.');
                    return;
                }
                const datos = await consultar().catch(() => null);
                if (datos && datos.conectado) {
                    mostrar(datos);
                }
            }, CADA_CUANTO_REVISA);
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

        parte('conectar').addEventListener('click', async () => {
            try {
                const respuesta = await enviar(`/api/${canal}/codigo`, 'POST');
                if (respuesta) {
                    const { codigo, minutos, bot, enlace } = await respuesta.json();
                    parte('mensaje').textContent = `conectar ${codigo}`;
                    parte('vigencia').textContent = `El código sirve una sola vez y vence en ${minutos} minutos. `
                        + 'Esta página avisa cuando quede conectado.';
                    if (enlace) {
                        parte('enlace').href = enlace;
                        parte('bot').textContent = bot;
                    }
                    parte('codigo').hidden = false;
                    parte('conectar').textContent = 'Generar otro código';
                    esperarConexion(minutos);
                }
            } catch (error) {
                mostrarError(FALLO);
            }
        });

        parte('desconectar').addEventListener('click', async () => {
            try {
                if (await enviar(`/api/${canal}/conexion`, 'DELETE')) {
                    mostrar(await consultar());
                }
            } catch (error) {
                mostrarError(FALLO);
            }
        });

        consultar().then(mostrar).catch(() => mostrarError(FALLO));
    });
})();

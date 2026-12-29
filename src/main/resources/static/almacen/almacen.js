/**
 * Único archivo que usa localStorage para pendientes, hábitos y finanzas
 * (reglas 15 a 17 de docs/specs/login.md). Primero pregunta al servidor quién
 * inició sesión y solo después carga los scripts de la página, para que ningún
 * módulo lea datos sin saber de quién son.
 *
 * Cada página lo incluye así:
 * <script src="/almacen/almacen.js" data-scripts="/modulo/uno.js /modulo/dos.js"></script>
 */
const Almacen = (function () {
    'use strict';

    const AVISO_DEMO = 'La cuenta demo es de solo lectura.';

    /** Claves de antes de separar por cuenta. Solo /respaldo/ las mueve. */
    const CLAVES_ANTERIORES = ['pendientes-sin-fecha', 'pendientes-con-fecha', 'habitos', 'finanzas'];

    let cuenta = null;

    function claveDeCuenta(nombre) {
        return `cuenta:${cuenta.nombreUsuario}:${nombre}`;
    }

    function esDemo() {
        return cuenta.esDemo;
    }

    function leer(nombre) {
        if (esDemo()) {
            const datos = DatosDemo[nombre];
            return datos === undefined ? null : structuredClone(datos);
        }
        const guardado = localStorage.getItem(claveDeCuenta(nombre));
        if (!guardado) {
            return null;
        }
        try {
            return JSON.parse(guardado);
        } catch (error) {
            return null; // si el JSON quedó corrupto, se empieza de cero
        }
    }

    /** En la demo no guarda nada. */
    function escribir(nombre, valor) {
        if (!esDemo()) {
            localStorage.setItem(claveDeCuenta(nombre), JSON.stringify(valor));
        }
    }

    /**
     * Cada módulo la llama antes de guardar un cambio del usuario. En la demo
     * avisa, llama a restaurar para volver a los datos originales y devuelve true.
     */
    function rechazarEnDemo(restaurar) {
        if (!esDemo()) {
            return false;
        }
        restaurar();
        avisar(AVISO_DEMO);
        return true;
    }

    let ocultarAviso = null;

    /** Va fijo y por encima de todo para que se vea aunque haya una ventana abierta. */
    function mostrarAviso() {
        let aviso = document.getElementById('aviso-almacen');
        if (!aviso) {
            aviso = document.createElement('p');
            aviso.id = 'aviso-almacen';
            aviso.className = 'error';
            aviso.setAttribute('role', 'status');
            aviso.style.cssText = 'position:fixed;bottom:1rem;right:1rem;z-index:1000;margin:0;'
                + 'padding:0.75rem 1rem;background:var(--card-bg);border:1px solid var(--border);border-radius:8px';
            document.body.appendChild(aviso);
        }
        clearTimeout(ocultarAviso);
        aviso.textContent = '';
        aviso.hidden = false;
        return aviso;
    }

    function avisar(mensaje) {
        const aviso = mostrarAviso();
        aviso.textContent = mensaje;
        ocultarAviso = setTimeout(() => { aviso.hidden = true; }, 4000);
    }

    const NO_CARGO = 'No se pudieron cargar los datos. Recarga la página.';

    /** Lectura del servidor. Con la sesión vencida manda al login. */
    async function pedir(ruta) {
        const respuesta = await fetch(ruta, { cache: 'no-store' });
        if (respuesta.status === 401) {
            window.location.replace('/auth/login.html');
        }
        if (!respuesta.ok) {
            throw new Error(`No se pudo leer ${ruta}`);
        }
        return respuesta.json();
    }

    /** Devuelve '' si el servidor aceptó el cambio, o el motivo para mostrarlo. */
    async function enviar(metodo, ruta, cuerpo) {
        try {
            const respuesta = await enviarConToken(ruta, {
                method: metodo,
                headers: { 'Content-Type': 'application/json' },
                body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
            });
            if (respuesta.ok) {
                return '';
            }
            if (respuesta.status === 401) {
                return 'Tu sesión se cerró. Entra de nuevo.';
            }
            const error = await respuesta.json().catch(() => ({}));
            return error.mensaje || 'No se pudo guardar el cambio.';
        } catch (error) {
            return 'No hay conexión con el servidor. El cambio no se guardó.';
        }
    }

    let cola = Promise.resolve();
    let enCola = 0;
    let recargaPendiente = false;

    /**
     * Manda un cambio al servidor. Los cambios van de a uno y en orden, para que
     * varios clics seguidos no se crucen. Al terminar el último se llama a
     * recargar, que vuelve a mostrar lo que quedó guardado de verdad: así, si el
     * servidor rechaza algo (la demo, por ejemplo), la pantalla vuelve atrás.
     * Con soloSiFalla, recargar se llama únicamente en ese caso.
     * Devuelve true si se guardó.
     */
    function cambiar(metodo, ruta, cuerpo, recargar, { soloSiFalla = false } = {}) {
        enCola += 1;
        const resultado = cola.then(async () => {
            const error = await enviar(metodo, ruta, cuerpo);
            enCola -= 1;
            if (error) {
                avisar(error);
                recargaPendiente = true;
            } else if (!soloSiFalla) {
                recargaPendiente = true;
            }
            if (enCola === 0 && recargaPendiente) {
                recargaPendiente = false;
                await recargar().catch(() => avisar(NO_CARGO));
            }
            return !error;
        });
        cola = resultado;
        return resultado;
    }

    /** Primera carga de una página: si falla, lo dice y no queda en blanco sin explicación. */
    function cargar(recargar) {
        recargar().catch(() => { mostrarAviso().textContent = NO_CARGO; });
    }

    function avisarDatosAnteriores() {
        const hay = CLAVES_ANTERIORES.some((clave) => localStorage.getItem(clave) !== null);
        if (!hay || window.location.pathname.startsWith('/respaldo/')) {
            return;
        }
        const enlace = document.createElement('a');
        enlace.href = '/respaldo/index.html';
        enlace.textContent = 'Descárgalos y muévelos a tu cuenta';
        enlace.style.color = 'var(--accent)';
        mostrarAviso().append('Hay datos anteriores en este navegador. ', enlace);
    }

    function cargarScript(src) {
        return new Promise((resolver, rechazar) => {
            const script = document.createElement('script');
            script.src = src;
            script.onload = resolver;
            script.onerror = () => rechazar(new Error(`No se pudo cargar ${src}`));
            document.body.appendChild(script);
        });
    }

    async function iniciar(scripts) {
        const respuesta = await fetch('/api/auth/yo', { cache: 'no-store' });
        if (respuesta.status === 401) {
            window.location.replace('/auth/login.html');
            return;
        }
        if (!respuesta.ok) {
            throw new Error('No se pudo saber qué cuenta está abierta.');
        }
        cuenta = await respuesta.json();

        if (esDemo()) {
            await cargarScript('/almacen/datos-demo.js');
        }
        for (const src of scripts) {
            await cargarScript(src); // en orden: cada uno puede usar el anterior
        }
        if (!esDemo()) {
            avisarDatosAnteriores();
        }
    }

    const scripts = document.currentScript.dataset.scripts.split(' ').filter(Boolean);
    iniciar(scripts).catch(() => {
        mostrarAviso().textContent = NO_CARGO;
    });

    return {
        CLAVES_ANTERIORES,
        nombreDeCuenta: () => cuenta.nombreUsuario,
        claveDeCuenta,
        esDemo,
        leer,
        escribir,
        rechazarEnDemo,
        pedir,
        cambiar,
        cargar,
    };
})();

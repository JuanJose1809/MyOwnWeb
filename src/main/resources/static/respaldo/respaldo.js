/**
 * Regla 17 de docs/specs/login.md: pasa a la cuenta abierta los datos que
 * quedaron en el navegador antes de separar las claves. Trabaja con el texto
 * tal como está guardado, sin interpretarlo, para no perder nada.
 */
(function () {
    'use strict';

    const el = (id) => document.getElementById(id);

    const NOMBRES = {
        'pendientes-sin-fecha': 'Pendientes sin fecha',
        'pendientes-con-fecha': 'Pendientes con fecha',
        habitos: 'Hábitos',
        finanzas: 'Finanzas',
    };

    /** Lo último que se descargó, para no mover algo distinto a lo respaldado. */
    let descargado = null;

    function datosAnteriores() {
        const datos = {};
        Almacen.CLAVES_ANTERIORES.forEach((clave) => {
            const texto = localStorage.getItem(clave);
            if (texto !== null) {
                datos[clave] = texto;
            }
        });
        return datos;
    }

    function mostrarError(mensaje) {
        el('respaldo-error').textContent = mensaje;
        el('respaldo-error').hidden = !mensaje;
    }

    function mostrarLista(claves) {
        el('respaldo-lista').replaceChildren(...claves.map((clave) => {
            const item = document.createElement('li');
            item.textContent = NOMBRES[clave];
            return item;
        }));
        el('respaldo-pasos').hidden = claves.length === 0;
    }

    function descargar() {
        const datos = datosAnteriores();
        const url = URL.createObjectURL(new Blob([JSON.stringify(datos, null, 2)], { type: 'application/json' }));
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = 'respaldo-web-personal.json';
        enlace.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        descargado = JSON.stringify(datos);
        el('boton-mover').disabled = false;
    }

    /** Devuelve false, sin tocar el original, si no se pudo copiar completo. */
    function mover(clave, texto) {
        const destino = Almacen.claveDeCuenta(clave);
        try {
            localStorage.setItem(destino, texto);
        } catch (error) {
            return false; // sin espacio: setItem no deja nada a medias
        }
        if (localStorage.getItem(destino) !== texto) {
            return false;
        }
        localStorage.removeItem(clave);
        return true;
    }

    function moverTodo() {
        const datos = datosAnteriores();
        if (JSON.stringify(datos) !== descargado) {
            el('boton-mover').disabled = true;
            mostrarError('Los datos cambiaron después de la descarga. Descárgalos otra vez.');
            return;
        }

        const ocupadas = [];
        const fallidas = [];
        Object.entries(datos).forEach(([clave, texto]) => {
            if (localStorage.getItem(Almacen.claveDeCuenta(clave)) !== null) {
                ocupadas.push(clave);
            } else if (!mover(clave, texto)) {
                fallidas.push(clave);
            }
        });

        const quedan = [...ocupadas, ...fallidas];
        mostrarLista(quedan);
        if (quedan.length === 0) {
            el('respaldo-estado').textContent = 'Listo: tus datos ya están en tu cuenta.';
            return;
        }
        descargado = JSON.stringify(datosAnteriores());
        el('respaldo-estado').textContent = 'Estos datos no se movieron y siguen guardados donde estaban:';
        mostrarError([
            ocupadas.length ? 'Tu cuenta ya tenía datos en ese apartado y no se sobrescriben.' : '',
            fallidas.length ? 'El navegador no pudo guardar la copia.' : '',
        ].filter(Boolean).join(' '));
    }

    if (Almacen.esDemo()) {
        el('respaldo-estado').textContent = 'El respaldo no está disponible en la demo.';
        return;
    }

    el('form-descargar').addEventListener('submit', (evento) => {
        evento.preventDefault();
        mostrarError('');
        descargar();
    });
    el('form-mover').addEventListener('submit', (evento) => {
        evento.preventDefault();
        mostrarError('');
        moverTodo();
    });

    el('respaldo-cuenta').textContent = Almacen.nombreDeCuenta();
    const claves = Object.keys(datosAnteriores());
    el('respaldo-estado').textContent = claves.length
        ? 'Encontramos estos datos sin cuenta:'
        : 'No hay datos anteriores en este navegador.';
    mostrarLista(claves);
})();

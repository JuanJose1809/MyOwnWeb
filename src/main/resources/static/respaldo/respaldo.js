/**
 * Regla 17 de docs/specs/login.md: descarga lo que quedó en este navegador de
 * cuando pendientes, hábitos y finanzas no usaban la base. No borra ni cambia nada.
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

    function nombreDe(clave) {
        const partes = clave.split(':');
        const nombre = NOMBRES[partes[partes.length - 1]];
        return partes.length > 1 ? `${nombre} (de tu cuenta)` : nombre;
    }

    /** Para que el archivo se pueda leer. Si el texto no es JSON, va tal como está. */
    function legible(texto) {
        try {
            return JSON.parse(texto);
        } catch (error) {
            return texto;
        }
    }

    function descargar(datos) {
        const contenido = Object.fromEntries(Object.entries(datos).map(([clave, texto]) => [clave, legible(texto)]));
        const url = URL.createObjectURL(new Blob([JSON.stringify(contenido, null, 2)], { type: 'application/json' }));
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = 'respaldo-web-personal.json';
        enlace.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        Almacen.marcarDescargado();
    }

    if (Almacen.esDemo()) {
        el('respaldo-estado').textContent = 'El respaldo no está disponible en la demo.';
        return;
    }

    const claves = Object.keys(Almacen.datosDelNavegador());
    el('respaldo-estado').textContent = claves.length
        ? 'Encontramos estos datos:'
        : 'No hay datos anteriores en este navegador.';
    el('respaldo-lista').replaceChildren(...claves.map((clave) => {
        const item = document.createElement('li');
        item.textContent = nombreDe(clave);
        return item;
    }));
    el('respaldo-pasos').hidden = claves.length === 0;
    el('form-descargar').addEventListener('submit', (evento) => {
        evento.preventDefault();
        descargar(Almacen.datosDelNavegador());
    });
})();

/**
 * Estado y piezas que comparten las dos vistas de Pendientes (con fecha y sin
 * fecha). Los datos y las reglas están en el servidor; aquí solo se guarda lo
 * último que respondió, para mostrarlo.
 *
 * Dos conceptos distintos sobre un pendiente:
 * - eliminar: desaparece para siempre.
 * - borrado: se marca como hecho (se ve tachado) y queda en el historial.
 */
const Pendientes = (function () {
    'use strict';

    const RUTA_SIN_FECHA = '/api/pendientes/sin-fecha';
    const RUTA_CON_FECHA = '/api/pendientes/con-fecha';

    /** { tituloEstudio, pendientes } y la lista del calendario, tal como los dio el servidor. */
    let sinFecha = { tituloEstudio: 'Estudio', pendientes: [] };
    let conFecha = [];

    const NOMBRES_MES = [
        'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
        'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
    ];

    function mesActual() {
        const hoy = new Date();
        return `${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, '0')}`;
    }

    function nombreDeMes(mes) {
        const [anio, numero] = mes.split('-');
        return `${NOMBRES_MES[Number(numero) - 1]} de ${anio}`;
    }

    function formatearFecha(fechaIso) {
        const [anio, mes, dia] = fechaIso.split('-');
        return `${dia}/${mes}/${anio}`;
    }

    /** Trae las dos vistas, porque el historial las muestra juntas. */
    async function recargar() {
        [sinFecha, conFecha] = await Promise.all([Almacen.pedir(RUTA_SIN_FECHA), Almacen.pedir(RUTA_CON_FECHA)]);
    }

    // --- historial ---------------------------------------------------------

    let contenedorHistorial = null;
    let filtroHistorial = 'ambos';
    let mesHistorial = mesActual();

    function completadosSinFecha() {
        const grupos = [
            ['ESTUDIO', sinFecha.tituloEstudio],
            ['INTERES', 'Interés'],
            ['PROYECTOS', 'Proyectos'],
            ['CP', 'Pendientes CP'],
            ['LP', 'Pendientes LP'],
            ['COMPRAS', 'Compras y Deudas'],
        ];
        return grupos.flatMap(([lista, grupo]) => sinFecha.pendientes
            .filter((item) => item.lista === lista && item.borrado)
            .map((item) => ({
                grupo,
                texto: lista === 'COMPRAS' ? `${item.texto} ($${item.precio})` : item.texto,
                mes: item.mesCompletado,
            })));
    }

    function completadosCalendario() {
        return conFecha
            .filter((p) => p.borrado)
            .map((p) => ({ ...p, mes: p.fecha.slice(0, 7) }));
    }

    function mesesConHistorial() {
        const meses = new Set([mesActual()]);
        completadosSinFecha().forEach((i) => meses.add(i.mes));
        completadosCalendario().forEach((i) => meses.add(i.mes));
        return Array.from(meses).sort().reverse();
    }

    function crearColumnaHistorial(titulo, filas) {
        const columna = document.createElement('div');
        columna.className = 'historial-columna';

        const encabezado = document.createElement('h3');
        encabezado.textContent = titulo;
        columna.appendChild(encabezado);

        if (filas.length === 0) {
            const vacio = document.createElement('p');
            vacio.className = 'historial-vacio';
            vacio.textContent = 'Nada completado todavía.';
            columna.appendChild(vacio);
            return columna;
        }

        filas.forEach((fila) => columna.appendChild(fila));
        return columna;
    }

    function filaHistorialSinFecha(item) {
        const fila = document.createElement('div');
        fila.className = 'historial-fila';

        const grupo = document.createElement('span');
        grupo.className = 'historial-grupo';
        grupo.textContent = item.grupo;
        fila.appendChild(grupo);

        const texto = document.createElement('span');
        texto.className = 'historial-texto';
        texto.textContent = item.texto;
        fila.appendChild(texto);

        return fila;
    }

    function filaHistorialCalendario(item) {
        const fila = document.createElement('div');
        fila.className = 'historial-fila';

        const fecha = document.createElement('span');
        fecha.className = 'historial-grupo';
        fecha.textContent = formatearFecha(item.fecha);
        fila.appendChild(fecha);

        const texto = document.createElement('span');
        texto.className = 'historial-texto';
        texto.textContent = item.concepto;
        fila.appendChild(texto);

        const urgencia = document.createElement('span');
        urgencia.className = 'historial-urgencia';
        urgencia.textContent = `${item.urgencia}/10`;
        fila.appendChild(urgencia);

        return fila;
    }

    function renderizarHistorial() {
        if (!contenedorHistorial) {
            return;
        }

        const selectorMes = contenedorHistorial.querySelector('#historial-mes');
        const mesesDisponibles = mesesConHistorial();
        if (!mesesDisponibles.includes(mesHistorial) && mesHistorial !== 'todos') {
            mesHistorial = mesActual();
        }
        selectorMes.innerHTML = '';
        const opcionTodos = document.createElement('option');
        opcionTodos.value = 'todos';
        opcionTodos.textContent = 'Todos los meses';
        selectorMes.appendChild(opcionTodos);
        mesesDisponibles.forEach((mes) => {
            const opcion = document.createElement('option');
            opcion.value = mes;
            opcion.textContent = nombreDeMes(mes);
            selectorMes.appendChild(opcion);
        });
        selectorMes.value = mesHistorial;

        contenedorHistorial.querySelectorAll('#historial-filtros button').forEach((boton) => {
            boton.classList.toggle('filtro-activo', boton.dataset.filtro === filtroHistorial);
        });

        const coincideMes = (item) => mesHistorial === 'todos' || item.mes === mesHistorial;

        const columnas = contenedorHistorial.querySelector('#historial-columnas');
        columnas.innerHTML = '';

        if (filtroHistorial === 'ambos' || filtroHistorial === 'calendario') {
            const filas = completadosCalendario().filter(coincideMes).map(filaHistorialCalendario);
            columnas.appendChild(crearColumnaHistorial('Calendario', filas));
        }
        if (filtroHistorial === 'ambos' || filtroHistorial === 'sinfecha') {
            const filas = completadosSinFecha().filter(coincideMes).map(filaHistorialSinFecha);
            columnas.appendChild(crearColumnaHistorial('Sin fecha', filas));
        }
    }

    /**
     * El historial vive detrás de un botón fijo arriba a la derecha: al darle
     * clic se abre como ventana, con los filtros y las columnas adentro.
     */
    function montarHistorial() {
        const boton = document.createElement('button');
        boton.type = 'button';
        boton.id = 'boton-historial';
        boton.className = 'boton-historial';
        boton.textContent = 'Historial';
        document.body.appendChild(boton);

        const fondo = document.createElement('div');
        fondo.className = 'fondo-modal';
        fondo.id = 'fondo-historial';
        fondo.hidden = true;
        document.body.appendChild(fondo);

        const ventana = document.createElement('div');
        ventana.className = 'modal-historial';
        ventana.id = 'modal-historial';
        ventana.setAttribute('role', 'dialog');
        ventana.setAttribute('aria-modal', 'true');
        ventana.hidden = true;
        ventana.innerHTML = `
            <div class="modal-header">
                <h2>Historial</h2>
                <button type="button" id="cerrar-historial" class="boton-cerrar-modal" aria-label="Cerrar">✕</button>
            </div>
            <div class="historial-controles">
                <div class="historial-filtros" id="historial-filtros">
                    <button type="button" data-filtro="ambos">Los dos</button>
                    <button type="button" data-filtro="calendario">Calendario</button>
                    <button type="button" data-filtro="sinfecha">Sin fecha</button>
                </div>
                <label class="historial-mes-label">
                    Mes
                    <select id="historial-mes"></select>
                </label>
            </div>
            <div class="historial-columnas" id="historial-columnas"></div>
        `;
        document.body.appendChild(ventana);

        contenedorHistorial = ventana;

        function abrir() {
            fondo.hidden = false;
            ventana.hidden = false;
            renderizarHistorial();
        }

        function cerrar() {
            fondo.hidden = true;
            ventana.hidden = true;
        }

        boton.addEventListener('click', abrir);
        fondo.addEventListener('click', cerrar);
        ventana.querySelector('#cerrar-historial').addEventListener('click', cerrar);
        document.addEventListener('keydown', (evento) => {
            if (evento.key === 'Escape' && !ventana.hidden) {
                cerrar();
            }
        });

        ventana.querySelectorAll('#historial-filtros button').forEach((filtro) => {
            filtro.addEventListener('click', () => {
                filtroHistorial = filtro.dataset.filtro;
                renderizarHistorial();
            });
        });

        ventana.querySelector('#historial-mes').addEventListener('change', (evento) => {
            mesHistorial = evento.target.value;
            renderizarHistorial();
        });

        renderizarHistorial();
    }

    return {
        RUTA_SIN_FECHA,
        RUTA_CON_FECHA,
        recargar,
        tituloEstudio: () => sinFecha.tituloEstudio,
        deLista: (lista) => sinFecha.pendientes.filter((item) => item.lista === lista),
        conFecha: () => conFecha,
        montarHistorial,
        refrescarHistorial: renderizarHistorial,
    };
})();

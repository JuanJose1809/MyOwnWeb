/**
 * Estado y piezas que comparten las dos vistas de Pendientes (con fecha y sin
 * fecha). Por ahora todo vive en localStorage; cuando esto pase al servidor,
 * este archivo es el único que cambia.
 *
 * Dos conceptos distintos sobre un pendiente:
 * - eliminar: desaparece para siempre.
 * - borrado: se marca como hecho (se ve tachado) y queda en el historial.
 */
const Pendientes = (function () {
    'use strict';

    const CLAVE_SIN_FECHA = 'pendientes-sin-fecha';
    const CLAVE_CON_FECHA = 'pendientes-con-fecha';

    const NOMBRES_MES = [
        'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
        'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
    ];

    function generarId() {
        return `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    }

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

    function leer(clave) {
        const guardado = localStorage.getItem(clave);
        if (!guardado) {
            return null;
        }
        try {
            return JSON.parse(guardado);
        } catch (error) {
            return null; // si el JSON quedó corrupto, se empieza de cero
        }
    }

    function escribir(clave, valor) {
        localStorage.setItem(clave, JSON.stringify(valor));
    }

    // --- sin fecha ---------------------------------------------------------

    function aTexto(item, mes) {
        if (typeof item === 'string') {
            return { id: generarId(), texto: item, borrado: false, mes };
        }
        return {
            id: item.id || generarId(),
            texto: item.texto !== undefined ? item.texto : String(item.nombre || ''),
            borrado: Boolean(item.borrado),
            mes: item.mes || mes,
        };
    }

    function aContador(item, mes) {
        const base = aTexto(item, mes);
        base.numero = (typeof item === 'object' && Number.isFinite(item.numero)) ? item.numero : 1;
        return base;
    }

    function aCompra(item, mes) {
        return {
            id: item.id || generarId(),
            nombre: item.nombre,
            precio: item.precio,
            borrado: Boolean(item.borrado),
            mes: item.mes || mes,
        };
    }

    /**
     * Lo que no quedó borrado en meses pasados pasa al mes actual. Lo borrado
     * conserva su mes para que el historial lo muestre donde se completó.
     */
    function pasarAlMesActual(lista) {
        const actual = mesActual();
        lista.forEach((item) => {
            if (!item.borrado && item.mes < actual) {
                item.mes = actual;
            }
        });
    }

    function cargarSinFecha() {
        const mes = mesActual();
        const crudo = leer(CLAVE_SIN_FECHA);
        if (!crudo) {
            return {
                tituloEstudio: 'Estudio',
                estudio: ['Semestre 5', 'Hábitos Atómicos', 'Claude Code'].map((t) => aTexto(t, mes)),
                interes: [],
                proyectos: [],
                cp: [],
                lp: [],
                compras: [],
            };
        }
        const estado = {
            tituloEstudio: crudo.tituloEstudio || 'Estudio',
            estudio: (crudo.estudio || []).map((i) => aTexto(i, mes)),
            interes: (crudo.interes || []).map((i) => aContador(i, mes)),
            proyectos: (crudo.proyectos || []).map((i) => aContador(i, mes)),
            cp: (crudo.cp || []).map((i) => aTexto(i, mes)),
            lp: (crudo.lp || []).map((i) => aTexto(i, mes)),
            compras: (crudo.compras || []).map((i) => aCompra(i, mes)),
        };
        [estado.estudio, estado.interes, estado.proyectos, estado.cp, estado.lp, estado.compras]
            .forEach(pasarAlMesActual);
        return estado;
    }

    function guardarSinFecha(estado) {
        escribir(CLAVE_SIN_FECHA, estado);
    }

    // --- con fecha ---------------------------------------------------------

    function cargarConFecha() {
        const crudo = leer(CLAVE_CON_FECHA) || [];
        return crudo.map((p) => ({
            id: p.id || generarId(),
            fecha: p.fecha,
            concepto: p.concepto,
            urgencia: Number(p.urgencia) || 1,
            borrado: Boolean(p.borrado),
        }));
    }

    function guardarConFecha(lista) {
        escribir(CLAVE_CON_FECHA, lista);
    }

    // --- historial ---------------------------------------------------------

    let contenedorHistorial = null;
    let filtroHistorial = 'ambos';
    let mesHistorial = mesActual();

    function completadosSinFecha() {
        const estado = cargarSinFecha();
        const grupos = [
            [estado.tituloEstudio, estado.estudio],
            ['Interés', estado.interes],
            ['Proyectos', estado.proyectos],
            ['Pendientes CP', estado.cp],
            ['Pendientes LP', estado.lp],
            ['Compras y Deudas', estado.compras],
        ];
        const resultado = [];
        grupos.forEach(([grupo, lista]) => {
            lista.forEach((item) => {
                if (!item.borrado) {
                    return;
                }
                const texto = item.texto !== undefined
                    ? item.texto
                    : `${item.nombre} ($${item.precio})`;
                resultado.push({ grupo, texto, mes: item.mes });
            });
        });
        return resultado;
    }

    function completadosCalendario() {
        return cargarConFecha()
            .filter((p) => p.borrado)
            .map((p) => ({
                fecha: p.fecha,
                concepto: p.concepto,
                urgencia: p.urgencia,
                mes: p.fecha.slice(0, 7),
            }))
            .sort((a, b) => a.fecha.localeCompare(b.fecha));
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
        generarId,
        mesActual,
        nombreDeMes,
        formatearFecha,
        cargarSinFecha,
        guardarSinFecha,
        cargarConFecha,
        guardarConFecha,
        montarHistorial,
        refrescarHistorial: renderizarHistorial,
    };
})();

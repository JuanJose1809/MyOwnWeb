/** Lo que comparten Finanzas e Inicio: cómo se muestra un monto y el resumen por tipo. */
const Finanzas = (function () {
    'use strict';

    const TIPOS = {
        CUENTA: 'Cuenta',
        AHORRO: 'Ahorro',
        GASTOS: 'Gastos',
        INVERSIONES: 'Inversiones',
    };

    const formatoMoneda = new Intl.NumberFormat('es-CO', {
        style: 'currency',
        currency: 'COP',
        maximumFractionDigits: 0,
    });

    const CLAVE_MONTOS_OCULTOS = 'finanzas-montos-ocultos';

    /** Se recuerda en este navegador: si quedaron ocultos, al volver a entrar siguen ocultos. */
    let montosOcultos = localStorage.getItem(CLAVE_MONTOS_OCULTOS) === '1';

    function alternarMontos() {
        montosOcultos = !montosOcultos;
        localStorage.setItem(CLAVE_MONTOS_OCULTOS, montosOcultos ? '1' : '0');
    }

    /** Todo monto de Finanzas pasa por aquí, para que el botón los oculte todos. */
    function plata(valor) {
        if (montosOcultos) {
            return '$\u00a0••••••'; // siempre igual de largo, para no dar pistas de la cantidad
        }
        return formatoMoneda.format(valor || 0);
    }

    function crear(etiqueta, clase, texto) {
        const elemento = document.createElement(etiqueta);
        elemento.className = clase;
        elemento.textContent = texto;
        return elemento;
    }

    function linea(clase, nombre, valor) {
        const fila = crear('div', clase, '');
        fila.append(crear('span', '', nombre), crear('span', '', plata(valor)));
        return fila;
    }

    /** Un cuadro por tipo, con cada fondo y su total. Los estilos están en finanzas.css. */
    function renderizarResumen(contenedor, fondos) {
        contenedor.textContent = '';
        Object.entries(TIPOS).forEach(([tipo, etiqueta]) => {
            const delTipo = fondos.filter((fondo) => fondo.tipo === tipo);
            const caja = crear('div', 'desglose-tipo', '');
            caja.appendChild(crear('h4', '', etiqueta));
            if (delTipo.length === 0) {
                caja.appendChild(crear('p', 'vacio', 'Sin fondos.'));
            } else {
                caja.append(...delTipo.map((fondo) => linea('desglose-linea', fondo.nombre, fondo.saldo)),
                    linea('desglose-linea desglose-total', 'Total',
                        delTipo.reduce((suma, fondo) => suma + fondo.saldo, 0)));
            }
            contenedor.appendChild(caja);
        });
    }

    return { TIPOS, montosOcultos: () => montosOcultos, alternarMontos, plata, renderizarResumen };
})();

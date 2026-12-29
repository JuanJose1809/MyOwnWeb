/**
 * Datos inventados de la cuenta demo para los módulos que aún no usan el
 * servidor. Las fechas se calculan desde hoy para que la demo nunca se vea
 * vieja ni vacía. Todo es ficticio: aquí nunca van datos reales.
 */
const DatosDemo = (function () {
    'use strict';

    const hoy = new Date();
    const dosCifras = (numero) => String(numero).padStart(2, '0');
    const mesIso = (fecha) => `${fecha.getFullYear()}-${dosCifras(fecha.getMonth() + 1)}`;
    const fechaIso = (fecha) => `${mesIso(fecha)}-${dosCifras(fecha.getDate())}`;
    const enDias = (dias) => fechaIso(new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + dias));

    const mes = mesIso(hoy);

    let consecutivo = 0;
    const id = () => {
        consecutivo += 1;
        return `demo-${consecutivo}`;
    };

    /** Marca los días ya pasados del mes; falla uno de cada `cadaCuantos`. */
    function marcasHastaHoy(cadaCuantos) {
        const marcas = {};
        for (let dia = 1; dia <= hoy.getDate(); dia += 1) {
            marcas[dia] = dia % cadaCuantos === 0 ? 'equis' : 'check';
        }
        return marcas;
    }

    const movimiento = (dias, concepto, monto, direccion) => ({
        id: id(), fecha: enDias(dias), concepto, monto, direccion,
    });

    return {
        habitos: {
            [mes]: {
                daily: [
                    { id: id(), nombre: 'Tomar agua', meta: 25, marcas: marcasHastaHoy(6) },
                    { id: id(), nombre: 'Leer 20 minutos', meta: 20, marcas: marcasHastaHoy(3) },
                    { id: id(), nombre: 'Caminar', meta: 15, marcas: marcasHastaHoy(2) },
                ],
                semanal: [{ id: id(), nombre: 'Limpiar la casa', marcas: { 0: 'check' } }],
                mensual: [{ id: id(), nombre: 'Revisar el presupuesto', marcas: { 0: 'check' } }],
                notas: 'Notas de ejemplo: este mes la meta es leer más.',
            },
        },
        finanzas: {
            fondos: [
                {
                    id: id(), tipo: 'cuenta', nombre: 'Cuenta de ejemplo', montoInicial: 1200000,
                    movimientos: [
                        movimiento(-35, 'Venta de una bicicleta', 350000, 'entra'),
                        movimiento(-10, 'Mercado', 180000, 'sale'),
                        movimiento(-1, 'Pago de un trabajo', 500000, 'entra'),
                    ],
                },
                { id: id(), tipo: 'ahorro', nombre: 'Viaje', montoInicial: 800000, movimientos: [movimiento(-5, 'Aporte del mes', 100000, 'entra')] },
                { id: id(), tipo: 'gastos', nombre: 'Tarjeta de ejemplo', montoInicial: 300000, movimientos: [movimiento(-3, 'Cena', 90000, 'entra')] },
                { id: id(), tipo: 'inversiones', nombre: 'Fondo de inversión', montoInicial: 2000000, movimientos: [] },
            ],
            deudas: [
                {
                    id: id(), fecha: enDias(-4), montoTotal: 120000, meIncluyo: true,
                    personas: [
                        { id: id(), nombre: 'Camila', pagado: true },
                        { id: id(), nombre: 'Andrés', pagado: false },
                        { id: id(), nombre: 'Lucía', pagado: false },
                    ],
                },
            ],
        },
    };
})();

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

    let consecutivo = 0;
    const id = () => {
        consecutivo += 1;
        return `demo-${consecutivo}`;
    };

    const movimiento = (dias, concepto, monto, direccion) => ({
        id: id(), fecha: enDias(dias), concepto, monto, direccion,
    });

    return {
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

/** Reglas de docs/specs/inicio.md. El servidor decide qué sale; aquí solo se muestra y se marca. */
const el = (id) => document.getElementById(id);

const SIN_FECHA = '/api/pendientes/sin-fecha';
const CON_FECHA = '/api/pendientes/con-fecha';

/** Igual que en Hábitos: vacío → cumplido → no cumplido → vacío. */
const SIGUIENTE_ESTADO = { VACIO: 'CUMPLIDO', CUMPLIDO: 'NO_CUMPLIDO', NO_CUMPLIDO: 'VACIO' };
const SIMBOLO = { VACIO: '', CUMPLIDO: '✓', NO_CUMPLIDO: '✗' };
const CLASE = { VACIO: 'celda-dia', CUMPLIDO: 'celda-dia check', NO_CUMPLIDO: 'celda-dia equis' };
const NOMBRE_ESTADO = { VACIO: 'sin marcar', CUMPLIDO: 'cumplido', NO_CUMPLIDO: 'no cumplido' };

const formatoMoneda = new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
});

/** Lo último que dio el servidor, más lo que se ha marcado desde entonces. */
let inicio = null;

async function recargar() {
    inicio = await Almacen.pedir('/api/inicio');
    renderizar();
}

/** Regla 10: igual que la página de Hábitos, abre la hoja del mes si falta. La demo solo la mira. */
async function abrir() {
    await recargar();
    const { mes, guardada, totalDiarios } = inicio.habitos;
    if (!guardada && totalDiarios > 0 && !Almacen.esDemo()) {
        await Almacen.cambiar('POST', `/api/habitos/meses/${mes}`, undefined, recargar);
    }
}

/**
 * Regla 9: lo marcado se queda a la vista, así que solo se vuelve a pedir todo
 * si el servidor rechaza el cambio.
 */
function guardar(metodo, ruta, cuerpo) {
    renderizar();
    Almacen.cambiar(metodo, ruta, cuerpo, recargar, { soloSiFalla: true });
}

/** Las fechas llegan como "2026-12-29"; al mediodía UTC ningún huso cambia el día al sumarles. */
function comoFecha(iso) {
    return new Date(`${iso}T12:00:00Z`);
}

function fechaLarga(iso) {
    return comoFecha(iso).toLocaleDateString('es-CO',
        { weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC' });
}

function tituloDeDia(iso) {
    const dias = (comoFecha(iso) - comoFecha(inicio.hoy)) / 86400000;
    if (dias === 0) {
        return 'Hoy';
    }
    return dias === 1 ? 'Mañana' : fechaLarga(iso);
}

function crear(etiqueta, clase, texto) {
    const elemento = document.createElement(etiqueta);
    elemento.className = clase;
    elemento.textContent = texto;
    return elemento;
}

function vacio(texto) {
    return crear('p', 'inicio-vacio', texto);
}

function botonTachar(item, nombre, ruta) {
    const boton = crear('button', 'item-marcar', '✓');
    boton.type = 'button';
    boton.title = item.borrado ? 'Quitar el borrado' : 'Marcar como hecho (borrado)';
    boton.setAttribute('aria-label', `${boton.title}: ${nombre}`);
    boton.addEventListener('click', () => {
        item.borrado = !item.borrado;
        guardar(item.borrado ? 'PUT' : 'DELETE', `${ruta}/${item.id}/borrado`);
    });
    const acciones = crear('div', 'item-acciones', '');
    acciones.appendChild(boton);
    return acciones;
}

// --- pendientes cercanos ---------------------------------------------------

function filaPendiente(pendiente, atrasado) {
    const fila = crear('div', pendiente.borrado ? 'pendiente-fecha-fila item-borrado' : 'pendiente-fecha-fila', '');
    fila.appendChild(crear('span', 'pendiente-fecha-concepto', pendiente.concepto));
    if (atrasado) {
        const [anio, mes, dia] = pendiente.fecha.split('-');
        fila.appendChild(crear('span', 'inicio-fecha-vieja', `${dia}/${mes}/${anio}`));
    }
    fila.appendChild(crear('span', 'pendiente-fecha-urgencia', `${pendiente.urgencia}/10`));
    fila.appendChild(botonTachar(pendiente, pendiente.concepto, CON_FECHA));
    return fila;
}

function grupoPendientes(titulo, pendientes, atrasado) {
    const lista = crear('div', 'lista-items', '');
    lista.append(...pendientes.map((pendiente) => filaPendiente(pendiente, atrasado)));
    return [crear('h3', atrasado ? 'inicio-dia atrasado' : 'inicio-dia', titulo), lista];
}

function renderizarPendientes() {
    const contenedor = el('lista-pendientes');
    contenedor.textContent = '';
    if (inicio.atrasados.length > 0) {
        contenedor.append(...grupoPendientes('Atrasados', inicio.atrasados, true));
    }
    // Ya vienen en orden: cada fecha aparece una sola vez.
    [...new Set(inicio.cercanos.map((pendiente) => pendiente.fecha))].forEach((fecha) => {
        contenedor.append(...grupoPendientes(tituloDeDia(fecha),
            inicio.cercanos.filter((pendiente) => pendiente.fecha === fecha), false));
    });
    if (inicio.cercanos.length === 0) {
        contenedor.appendChild(vacio('Nada para hoy ni para los próximos 7 días.'));
    }
}

// --- hábitos ----------------------------------------------------------------

function filaHabito(habito) {
    const fila = crear('div', 'item-fila', '');
    const estado = habito.estado || 'VACIO';
    const boton = crear('button', CLASE[estado], SIMBOLO[estado]);
    boton.type = 'button';
    boton.setAttribute('aria-label', `${habito.nombre}: ${NOMBRE_ESTADO[estado]}`);
    boton.disabled = habito.id === null; // el mes aún no tiene hoja
    boton.addEventListener('click', () => {
        habito.estado = SIGUIENTE_ESTADO[estado];
        guardar('PUT', `/api/habitos/${habito.id}/marcas/${inicio.habitos.casilla}`, { estado: habito.estado });
    });
    fila.append(boton, crear('span', 'item-titulo', habito.nombre));
    return fila;
}

function renderizarHabitos() {
    const { porMarcar, totalDiarios } = inicio.habitos;
    const contenedor = el('lista-habitos');
    contenedor.textContent = '';
    contenedor.append(...porMarcar.map(filaHabito));
    if (porMarcar.length === 0) {
        contenedor.appendChild(vacio(totalDiarios > 0
            ? 'Ya marcaste todos los hábitos de hoy.'
            : 'Todavía no tienes hábitos diarios.'));
    }
}

// --- pagos --------------------------------------------------------------------

function filaPago(pago) {
    const fila = crear('div', pago.borrado ? 'item-fila item-borrado' : 'item-fila', '');
    fila.append(crear('span', 'item-titulo', pago.texto),
        crear('span', 'item-precio', formatoMoneda.format(pago.precio)),
        botonTachar(pago, pago.texto, SIN_FECHA));
    return fila;
}

function renderizarPagos() {
    const { lista, total } = inicio.pagos;
    const tachado = lista.filter((pago) => pago.borrado).reduce((suma, pago) => suma + pago.precio, 0);
    const contenedor = el('lista-pagos');
    contenedor.textContent = '';
    contenedor.append(...lista.map(filaPago));
    if (lista.length === 0) {
        contenedor.appendChild(vacio('No tienes compras ni pagos por hacer.'));
    }
    el('total-pagos').textContent = lista.length > 0 ? `Total: ${formatoMoneda.format(total - tachado)}` : '';
}

// --- pendientes de corto plazo -------------------------------------------------

function filaCortoPlazo(pendiente) {
    const fila = crear('div', pendiente.borrado ? 'item-fila item-borrado' : 'item-fila', '');
    fila.append(crear('span', 'item-titulo', pendiente.texto),
        botonTachar(pendiente, pendiente.texto, SIN_FECHA));
    return fila;
}

function renderizarCortoPlazo() {
    const contenedor = el('lista-cp');
    contenedor.textContent = '';
    contenedor.append(...inicio.cortoPlazo.map(filaCortoPlazo));
    if (inicio.cortoPlazo.length === 0) {
        contenedor.appendChild(vacio('No tienes pendientes de corto plazo.'));
    }
}

function renderizar() {
    el('fecha-hoy').textContent = fechaLarga(inicio.hoy);
    Finanzas.renderizarResumen(el('resumen-tipo'), inicio.fondos);
    renderizarPendientes();
    renderizarHabitos();
    renderizarPagos();
    renderizarCortoPlazo();
    el('panel-inicio').hidden = false;
}

Almacen.cargar(abrir);

const el = (id) => document.getElementById(id);

const RUTA = '/api/habitos';

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

/** Clic sobre una casilla: vacío → cumplido → no cumplido → vacío. */
const SIGUIENTE_ESTADO = { VACIO: 'CUMPLIDO', CUMPLIDO: 'NO_CUMPLIDO', NO_CUMPLIDO: 'VACIO' };
const SIMBOLO = { VACIO: '', CUMPLIDO: '✓', NO_CUMPLIDO: '✗' };
const CLASE = { VACIO: '', CUMPLIDO: 'check', NO_CUMPLIDO: 'equis' };

const CASILLAS_SEMANALES = 5;
const CASILLAS_MENSUALES = 1;

let mesVisible = new Date();

function claveDeMes(fecha) {
    return `${fecha.getFullYear()}-${String(fecha.getMonth() + 1).padStart(2, '0')}`;
}

/** La hoja del mes visible, tal como la dio el servidor. */
let hoja = { guardada: true, notas: '', habitos: [] };

function rutaDelMes() {
    return `${RUTA}/meses/${claveDeMes(mesVisible)}`;
}

/** Devuelve false si mientras cargaba se cambió de mes: esa respuesta ya no sirve. */
async function traerHoja() {
    const ruta = rutaDelMes();
    const respuesta = await Almacen.pedir(ruta);
    if (ruta !== rutaDelMes()) {
        return false;
    }
    hoja = respuesta;
    return true;
}

async function recargar() {
    if (await traerHoja()) {
        renderizarTodo();
    }
}

/**
 * Cada mes es su propia hoja. La primera vez que se abre un mes, el servidor la
 * crea con los nombres y metas del mes anterior. Si no hay nada que copiar, no
 * se crea hasta que se escriba algo. La demo solo ve cómo quedaría.
 */
async function abrirMes() {
    if (!await traerHoja()) {
        return;
    }
    if (!hoja.guardada && hoja.habitos.length > 0 && !Almacen.esDemo()) {
        await Almacen.cambiar('POST', rutaDelMes(), undefined, recargar);
        return;
    }
    renderizarTodo();
}

/** Para lo que ya se ve en la pantalla: solo se recarga si el servidor lo rechaza. */
function guardarHabito(habito, metodo, ruta, cuerpo) {
    return Almacen.cambiar(metodo, `${RUTA}/${habito.id}${ruta}`, cuerpo, recargar, { soloSiFalla: true });
}

function deTipo(tipo) {
    return hoja.habitos.filter((habito) => habito.tipo === tipo);
}

function diasDelMes() {
    return new Date(mesVisible.getFullYear(), mesVisible.getMonth() + 1, 0).getDate();
}

function esHoy(dia) {
    const hoy = new Date();
    return hoy.getFullYear() === mesVisible.getFullYear()
        && hoy.getMonth() === mesVisible.getMonth()
        && hoy.getDate() === dia;
}

function celdaMarca(habito, casilla, resaltar) {
    const celda = document.createElement('td');
    const boton = document.createElement('button');
    boton.type = 'button';
    const estado = habito.marcas[casilla] || 'VACIO';
    boton.className = estado === 'VACIO' ? 'celda-dia' : `celda-dia ${CLASE[estado]}`;
    if (resaltar) {
        boton.classList.add('es-hoy');
    }
    boton.textContent = SIMBOLO[estado];
    boton.addEventListener('click', () => {
        const siguiente = SIGUIENTE_ESTADO[estado];
        habito.marcas[casilla] = siguiente;
        renderizarTodo();
        guardarHabito(habito, 'PUT', `/marcas/${casilla}`, { estado: siguiente });
    });
    celda.appendChild(boton);
    return celda;
}

function celdaNombre(habito) {
    const celda = document.createElement('td');
    celda.className = 'celda-nombre';
    const campo = document.createElement('input');
    campo.type = 'text';
    campo.value = habito.nombre;
    campo.addEventListener('change', () => {
        const nombre = campo.value.trim();
        if (nombre) {
            habito.nombre = nombre;
            guardarHabito(habito, 'PUT', '/nombre', { nombre });
        }
        campo.value = habito.nombre;
    });
    celda.appendChild(campo);
    return celda;
}

function celdaEliminar(habito) {
    const celda = document.createElement('td');
    celda.className = 'celda-acciones';
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'borrar-habito';
    boton.textContent = '✕';
    boton.title = 'Eliminar hábito';
    boton.addEventListener('click', () => {
        hoja.habitos = hoja.habitos.filter((otro) => otro !== habito);
        renderizarTodo();
        guardarHabito(habito, 'DELETE', '');
    });
    celda.appendChild(boton);
    return celda;
}

function renderizarDaily() {
    const dias = diasDelMes();

    const cabecera = el('cabecera-daily');
    cabecera.innerHTML = '';
    const thNombre = document.createElement('th');
    thNombre.className = 'col-nombre';
    thNombre.textContent = 'Daily';
    cabecera.appendChild(thNombre);
    for (let dia = 1; dia <= dias; dia += 1) {
        const th = document.createElement('th');
        th.textContent = dia;
        cabecera.appendChild(th);
    }
    const thSum = document.createElement('th');
    thSum.className = 'col-sum';
    thSum.textContent = 'Sum / Meta';
    cabecera.appendChild(thSum);
    cabecera.appendChild(document.createElement('th'));

    const cuerpo = el('cuerpo-daily');
    cuerpo.innerHTML = '';

    deTipo('DIARIO').forEach((habito) => {
        const fila = document.createElement('tr');
        fila.className = 'fila-habito';
        fila.appendChild(celdaNombre(habito));

        for (let dia = 1; dia <= dias; dia += 1) {
            fila.appendChild(celdaMarca(habito, dia, esHoy(dia)));
        }

        const celdaSum = document.createElement('td');
        celdaSum.className = 'celda-sum';

        const total = document.createElement('span');
        total.className = 'sum-total';
        total.textContent = Object.values(habito.marcas).filter((m) => m === 'CUMPLIDO').length;
        celdaSum.appendChild(total);

        const separador = document.createElement('span');
        separador.className = 'sum-separador';
        separador.textContent = '/';
        celdaSum.appendChild(separador);

        const meta = document.createElement('input');
        meta.type = 'number';
        meta.className = 'sum-meta';
        meta.min = '0';
        meta.value = habito.meta !== null ? habito.meta : '';
        meta.title = 'Meta del mes';
        meta.addEventListener('change', () => {
            habito.meta = meta.value === '' ? null : Number(meta.value);
            guardarHabito(habito, 'PUT', '/meta', { meta: habito.meta });
        });
        celdaSum.appendChild(meta);

        fila.appendChild(celdaSum);
        fila.appendChild(celdaEliminar(habito));
        cuerpo.appendChild(fila);
    });
}

function renderizarSimple(cuerpoId, lista, casillas) {
    const cuerpo = el(cuerpoId);
    cuerpo.innerHTML = '';
    lista.forEach((habito) => {
        const fila = document.createElement('tr');
        fila.className = 'fila-habito';
        fila.appendChild(celdaNombre(habito));
        for (let casilla = 1; casilla <= casillas; casilla += 1) {
            fila.appendChild(celdaMarca(habito, casilla, false));
        }
        fila.appendChild(celdaEliminar(habito));
        cuerpo.appendChild(fila);
    });
}

function renderizarTodo() {
    el('titulo-mes').textContent = `${NOMBRES_MES[mesVisible.getMonth()]} ${mesVisible.getFullYear()}`;
    renderizarDaily();
    renderizarSimple('cuerpo-semanal', deTipo('SEMANAL'), CASILLAS_SEMANALES);
    renderizarSimple('cuerpo-mensual', deTipo('MENSUAL'), CASILLAS_MENSUALES);
    // Mientras se escriben las notas no se pisan.
    if (document.activeElement !== el('notas-mes')) {
        el('notas-mes').value = hoja.notas;
    }
}

el('mes-anterior').addEventListener('click', () => {
    mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() - 1, 1);
    Almacen.cargar(abrirMes);
});

el('mes-siguiente').addEventListener('click', () => {
    mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() + 1, 1);
    Almacen.cargar(abrirMes);
});

/** Vacía los campos enseguida, para que un doble Enter no lo agregue dos veces. */
function manejarFormulario(formId, tipo, nombreId, metaId) {
    el(formId).addEventListener('submit', async (evento) => {
        evento.preventDefault();
        const nombre = el(nombreId).value.trim();
        if (!nombre) {
            return;
        }
        const meta = metaId ? el(metaId).value : '';
        el(nombreId).value = '';
        if (metaId) {
            el(metaId).value = '';
        }
        const guardado = await Almacen.cambiar('POST', `${rutaDelMes()}/habitos`,
            { tipo, nombre, meta: meta === '' ? null : Number(meta) }, recargar);
        if (!guardado && !Almacen.esDemo()) {
            el(nombreId).value = el(nombreId).value || nombre;
            if (metaId) {
                el(metaId).value = el(metaId).value || meta;
            }
        }
    });
}

manejarFormulario('form-daily', 'DIARIO', 'nuevo-daily', 'nuevo-daily-meta');
manejarFormulario('form-semanal', 'SEMANAL', 'nuevo-semanal');
manejarFormulario('form-mensual', 'MENSUAL', 'nuevo-mensual');

el('notas-mes').addEventListener('change', async () => {
    const ruta = rutaDelMes();
    const notas = el('notas-mes').value;
    hoja.notas = notas;
    const guardado = await Almacen.cambiar('PUT', `${ruta}/notas`, { notas }, recargar, { soloSiFalla: true });
    if (!guardado && !Almacen.esDemo() && ruta === rutaDelMes()) {
        el('notas-mes').value = notas; // no se pierde lo escrito
    }
});

renderizarTodo();
Almacen.cargar(abrirMes);

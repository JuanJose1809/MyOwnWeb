const el = (id) => document.getElementById(id);

const CLAVE = 'habitos';

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

/** Clic sobre una casilla: vacío → cumplido → no cumplido → vacío. */
const SIGUIENTE_ESTADO = { vacio: 'check', check: 'equis', equis: 'vacio' };
const SIMBOLO = { vacio: '', check: '✓', equis: '✗' };

const CASILLAS_SEMANALES = 5;
const CASILLAS_MENSUALES = 1;

let mesVisible = new Date();

function generarId() {
    return `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

function claveDeMes(fecha) {
    return `${fecha.getFullYear()}-${String(fecha.getMonth() + 1).padStart(2, '0')}`;
}

const todo = Almacen.leer(CLAVE) || {};

function restaurar() {
    Object.keys(todo).forEach((mes) => delete todo[mes]);
    Object.assign(todo, Almacen.leer(CLAVE));
    renderizarTodo();
}

function guardar() {
    if (Almacen.rechazarEnDemo(restaurar)) {
        return;
    }
    Almacen.escribir(CLAVE, todo);
}

/**
 * Cada mes es su propia hoja. Si el mes todavía no existe, se copian los
 * nombres y metas del mes anterior más reciente con las casillas en blanco,
 * para no volver a escribir los mismos hábitos cada mes.
 */
function datosDelMes() {
    const clave = claveDeMes(mesVisible);
    if (!todo[clave]) {
        const anteriores = Object.keys(todo).filter((k) => k < clave).sort();
        const base = anteriores.length ? todo[anteriores[anteriores.length - 1]] : null;
        const copiar = (lista) => (lista || []).map((h) => ({
            id: generarId(),
            nombre: h.nombre,
            meta: h.meta,
            marcas: {},
        }));
        todo[clave] = {
            daily: base ? copiar(base.daily) : [],
            semanal: base ? copiar(base.semanal) : [],
            mensual: base ? copiar(base.mensual) : [],
            notas: '',
        };
        // Una hoja en blanco no se guarda hasta que se escriba algo en ella.
        if (base) {
            Almacen.escribir(CLAVE, todo);
        }
    }
    return todo[clave];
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

function celdaMarca(habito, llave, resaltar) {
    const celda = document.createElement('td');
    const boton = document.createElement('button');
    boton.type = 'button';
    const estado = habito.marcas[llave] || 'vacio';
    boton.className = estado === 'vacio' ? 'celda-dia' : `celda-dia ${estado}`;
    if (resaltar) {
        boton.classList.add('es-hoy');
    }
    boton.textContent = SIMBOLO[estado];
    boton.addEventListener('click', () => {
        const siguiente = SIGUIENTE_ESTADO[estado];
        if (siguiente === 'vacio') {
            delete habito.marcas[llave];
        } else {
            habito.marcas[llave] = siguiente;
        }
        guardar();
        renderizarTodo();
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
        habito.nombre = campo.value.trim() || habito.nombre;
        guardar();
        renderizarTodo();
    });
    celda.appendChild(campo);
    return celda;
}

function celdaEliminar(lista, habito) {
    const celda = document.createElement('td');
    celda.className = 'celda-acciones';
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'borrar-habito';
    boton.textContent = '✕';
    boton.title = 'Eliminar hábito';
    boton.addEventListener('click', () => {
        const indice = lista.indexOf(habito);
        if (indice >= 0) {
            lista.splice(indice, 1);
            guardar();
            renderizarTodo();
        }
    });
    celda.appendChild(boton);
    return celda;
}

function renderizarDaily() {
    const datos = datosDelMes();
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

    datos.daily.forEach((habito) => {
        const fila = document.createElement('tr');
        fila.className = 'fila-habito';
        fila.appendChild(celdaNombre(habito));

        for (let dia = 1; dia <= dias; dia += 1) {
            fila.appendChild(celdaMarca(habito, String(dia), esHoy(dia)));
        }

        const celdaSum = document.createElement('td');
        celdaSum.className = 'celda-sum';

        const total = document.createElement('span');
        total.className = 'sum-total';
        total.textContent = Object.values(habito.marcas).filter((m) => m === 'check').length;
        celdaSum.appendChild(total);

        const separador = document.createElement('span');
        separador.className = 'sum-separador';
        separador.textContent = '/';
        celdaSum.appendChild(separador);

        const meta = document.createElement('input');
        meta.type = 'number';
        meta.className = 'sum-meta';
        meta.min = '0';
        meta.value = habito.meta !== undefined ? habito.meta : '';
        meta.title = 'Meta del mes';
        meta.addEventListener('change', () => {
            habito.meta = meta.value === '' ? undefined : Number(meta.value);
            guardar();
        });
        celdaSum.appendChild(meta);

        fila.appendChild(celdaSum);
        fila.appendChild(celdaEliminar(datos.daily, habito));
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
        for (let i = 0; i < casillas; i += 1) {
            fila.appendChild(celdaMarca(habito, String(i), false));
        }
        fila.appendChild(celdaEliminar(lista, habito));
        cuerpo.appendChild(fila);
    });
}

function renderizarTodo() {
    const datos = datosDelMes();
    el('titulo-mes').textContent = `${NOMBRES_MES[mesVisible.getMonth()]} ${mesVisible.getFullYear()}`;
    renderizarDaily();
    renderizarSimple('cuerpo-semanal', datos.semanal, CASILLAS_SEMANALES);
    renderizarSimple('cuerpo-mensual', datos.mensual, CASILLAS_MENSUALES);
    el('notas-mes').value = datos.notas || '';
}

el('mes-anterior').addEventListener('click', () => {
    mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() - 1, 1);
    renderizarTodo();
});

el('mes-siguiente').addEventListener('click', () => {
    mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() + 1, 1);
    renderizarTodo();
});

el('form-daily').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const nombre = el('nuevo-daily').value.trim();
    if (!nombre) {
        return;
    }
    const metaTexto = el('nuevo-daily-meta').value;
    datosDelMes().daily.push({
        id: generarId(),
        nombre,
        meta: metaTexto === '' ? undefined : Number(metaTexto),
        marcas: {},
    });
    el('nuevo-daily').value = '';
    el('nuevo-daily-meta').value = '';
    guardar();
    renderizarTodo();
});

function manejarFormularioSimple(formId, inputId, nombreLista) {
    el(formId).addEventListener('submit', (evento) => {
        evento.preventDefault();
        const nombre = el(inputId).value.trim();
        if (!nombre) {
            return;
        }
        datosDelMes()[nombreLista].push({ id: generarId(), nombre, marcas: {} });
        el(inputId).value = '';
        guardar();
        renderizarTodo();
    });
}

manejarFormularioSimple('form-semanal', 'nuevo-semanal', 'semanal');
manejarFormularioSimple('form-mensual', 'nuevo-mensual', 'mensual');

el('notas-mes').addEventListener('change', () => {
    datosDelMes().notas = el('notas-mes').value;
    guardar();
});

renderizarTodo();

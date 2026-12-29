const el = (id) => document.getElementById(id);

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

const pendientes = Pendientes.cargarConFecha();

/** Mes que se está viendo; cambia con los botones de anterior/siguiente. */
let mesVisible = new Date();
let diaAbierto = null;

function restaurar() {
    pendientes.splice(0, pendientes.length, ...Pendientes.cargarConFecha());
    renderizarTodo();
}

function guardar() {
    if (Almacen.rechazarEnDemo(restaurar)) {
        return;
    }
    Pendientes.guardarConFecha(pendientes);
}

function fechaIso(anio, mes, dia) {
    return `${anio}-${String(mes + 1).padStart(2, '0')}-${String(dia).padStart(2, '0')}`;
}

/** Más urgente arriba; a igual urgencia, lo agregado primero va primero. */
function pendientesDe(fecha) {
    return pendientes
        .filter((p) => p.fecha === fecha)
        .sort((a, b) => b.urgencia - a.urgencia);
}

function renderizarCalendario() {
    const anio = mesVisible.getFullYear();
    const mes = mesVisible.getMonth();
    const hoy = new Date();

    el('calendario-titulo').textContent = `${NOMBRES_MES[mes]} ${anio}`;

    const primerDiaSemana = new Date(anio, mes, 1).getDay();
    const diasEnElMes = new Date(anio, mes + 1, 0).getDate();

    const grilla = el('calendario-grilla');
    grilla.innerHTML = '';

    for (let i = 0; i < primerDiaSemana; i += 1) {
        const relleno = document.createElement('div');
        relleno.className = 'dia-calendario dia-relleno';
        grilla.appendChild(relleno);
    }

    for (let dia = 1; dia <= diasEnElMes; dia += 1) {
        const fecha = fechaIso(anio, mes, dia);
        const celda = document.createElement('div');
        celda.className = 'dia-calendario';
        if (anio === hoy.getFullYear() && mes === hoy.getMonth() && dia === hoy.getDate()) {
            celda.classList.add('dia-hoy');
        }

        const numero = document.createElement('span');
        numero.className = 'dia-numero';
        numero.textContent = dia;
        celda.appendChild(numero);

        const delDia = pendientesDe(fecha);
        if (delDia.length > 0) {
            const indicador = document.createElement('div');
            indicador.className = 'dia-indicador';
            delDia.slice(0, 5).forEach((pendiente) => {
                const punto = document.createElement('span');
                punto.className = pendiente.borrado ? 'punto-pendiente punto-borrado' : 'punto-pendiente';
                indicador.appendChild(punto);
            });
            celda.appendChild(indicador);
        }

        celda.addEventListener('click', () => abrirDia(fecha));
        grilla.appendChild(celda);
    }
}

function tituloDeDia(fecha) {
    const [anio, mes, dia] = fecha.split('-');
    return `${Number(dia)} de ${NOMBRES_MES[Number(mes) - 1]} de ${anio}`;
}

function renderizarModal() {
    if (!diaAbierto) {
        return;
    }
    el('modal-titulo').textContent = tituloDeDia(diaAbierto);

    const lista = el('modal-lista');
    lista.innerHTML = '';

    const delDia = pendientesDe(diaAbierto);
    if (delDia.length === 0) {
        const vacio = document.createElement('p');
        vacio.className = 'modal-vacio';
        vacio.textContent = 'No hay pendientes para este día.';
        lista.appendChild(vacio);
        return;
    }

    delDia.forEach((pendiente) => {
        const fila = document.createElement('div');
        fila.className = pendiente.borrado
            ? 'pendiente-fecha-fila item-borrado'
            : 'pendiente-fecha-fila';

        const concepto = document.createElement('span');
        concepto.className = 'pendiente-fecha-concepto';
        concepto.textContent = pendiente.concepto;
        fila.appendChild(concepto);

        const urgencia = document.createElement('span');
        urgencia.className = 'pendiente-fecha-urgencia';
        urgencia.textContent = `${pendiente.urgencia}/10`;
        fila.appendChild(urgencia);

        const acciones = document.createElement('div');
        acciones.className = 'item-acciones';

        const marcar = document.createElement('button');
        marcar.type = 'button';
        marcar.className = 'item-marcar';
        marcar.textContent = '✓';
        marcar.title = pendiente.borrado ? 'Quitar el borrado' : 'Marcar como hecho (borrado)';
        marcar.addEventListener('click', () => {
            pendiente.borrado = !pendiente.borrado;
            guardar();
            renderizarTodo();
        });
        acciones.appendChild(marcar);

        const eliminar = document.createElement('button');
        eliminar.type = 'button';
        eliminar.className = 'item-borrar';
        eliminar.textContent = '✕';
        eliminar.title = 'Eliminar';
        eliminar.addEventListener('click', () => {
            const indice = pendientes.indexOf(pendiente);
            if (indice >= 0) {
                pendientes.splice(indice, 1);
                guardar();
                renderizarTodo();
            }
        });
        acciones.appendChild(eliminar);

        fila.appendChild(acciones);
        lista.appendChild(fila);
    });
}

function abrirDia(fecha) {
    diaAbierto = fecha;
    el('fondo-modal').hidden = false;
    el('modal-dia').hidden = false;
    renderizarModal();
    el('concepto-pendiente').focus();
}

function cerrarModal() {
    diaAbierto = null;
    el('fondo-modal').hidden = true;
    el('modal-dia').hidden = true;
}

function renderizarTodo() {
    renderizarCalendario();
    renderizarModal();
    Pendientes.refrescarHistorial();
}

el('mes-anterior').addEventListener('click', () => {
    mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() - 1, 1);
    renderizarCalendario();
});

el('mes-siguiente').addEventListener('click', () => {
    mesVisible = new Date(mesVisible.getFullYear(), mesVisible.getMonth() + 1, 1);
    renderizarCalendario();
});

el('cerrar-modal').addEventListener('click', cerrarModal);
el('fondo-modal').addEventListener('click', cerrarModal);

document.addEventListener('keydown', (evento) => {
    if (evento.key === 'Escape' && diaAbierto) {
        cerrarModal();
    }
});

el('form-pendiente-fecha').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const concepto = el('concepto-pendiente').value.trim();
    const urgencia = Number(el('urgencia-pendiente').value);
    if (!diaAbierto || !concepto || !urgencia) {
        return;
    }
    pendientes.push({
        id: Pendientes.generarId(),
        fecha: diaAbierto,
        concepto,
        urgencia: Math.min(10, Math.max(1, urgencia)),
        borrado: false,
    });
    el('concepto-pendiente').value = '';
    el('urgencia-pendiente').value = '';
    guardar();
    renderizarTodo();
});

Pendientes.montarHistorial();
renderizarTodo();

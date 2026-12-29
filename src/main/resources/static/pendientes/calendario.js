const el = (id) => document.getElementById(id);

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

/** Mes que se está viendo; cambia con los botones de anterior/siguiente. */
let mesVisible = new Date();
let diaAbierto = null;

async function recargar() {
    await Pendientes.recargar();
    renderizarTodo();
}

function cambiar(metodo, ruta, cuerpo) {
    return Almacen.cambiar(metodo, `${Pendientes.RUTA_CON_FECHA}${ruta}`, cuerpo, recargar);
}

function fechaIso(anio, mes, dia) {
    return `${anio}-${String(mes + 1).padStart(2, '0')}-${String(dia).padStart(2, '0')}`;
}

/** Ya vienen del servidor con lo más urgente arriba (regla 23). */
function pendientesDe(fecha) {
    return Pendientes.conFecha().filter((p) => p.fecha === fecha);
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

        acciones.appendChild(Pendientes.botonEditar(fila, [
            { nombre: 'concepto', valor: pendiente.concepto, type: 'text', maxlength: 500, 'aria-label': 'Concepto' },
            { nombre: 'urgencia', valor: pendiente.urgencia, type: 'number', min: 1, max: 10, 'aria-label': 'Urgencia' },
        ], (datos) => cambiar('PUT', `/${pendiente.id}`, datos)));

        const marcar = document.createElement('button');
        marcar.type = 'button';
        marcar.className = 'item-marcar';
        marcar.textContent = '✓';
        marcar.title = pendiente.borrado ? 'Quitar el borrado' : 'Marcar como hecho (borrado)';
        marcar.addEventListener('click', () => {
            marcar.disabled = true;
            cambiar(pendiente.borrado ? 'DELETE' : 'PUT', `/${pendiente.id}/borrado`);
        });
        acciones.appendChild(marcar);

        const eliminar = document.createElement('button');
        eliminar.type = 'button';
        eliminar.className = 'item-borrar';
        eliminar.textContent = '✕';
        eliminar.title = 'Eliminar';
        eliminar.addEventListener('click', () => {
            eliminar.disabled = true;
            cambiar('DELETE', `/${pendiente.id}`);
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

el('form-pendiente-fecha').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    const concepto = el('concepto-pendiente').value.trim();
    const urgencia = Number(el('urgencia-pendiente').value);
    if (!diaAbierto || !concepto || !urgencia) {
        return;
    }
    // Se vacían enseguida para que un doble Enter no lo agregue dos veces.
    el('concepto-pendiente').value = '';
    el('urgencia-pendiente').value = '';
    const guardado = await cambiar('POST', '', { fecha: diaAbierto, concepto, urgencia });
    if (!guardado && !Almacen.esDemo()) {
        el('concepto-pendiente').value = el('concepto-pendiente').value || concepto;
        el('urgencia-pendiente').value = el('urgencia-pendiente').value || urgencia;
    }
});

Pendientes.montarHistorial();
renderizarCalendario();
Almacen.cargar(recargar);

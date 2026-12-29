// "Importar extractos" de docs/specs/finanzas.md. Usa lo que define finanzas.js.
// El servidor lee y compara; nada se guarda hasta pulsar Guardar.

const LARGO_MAXIMO_ARCHIVO = 1000000;

const ESTADOS_IMPORTAR = {
    NUEVO: 'Nuevo',
    PARECIDO: 'Parecido a uno que ya tienes',
    REPETIDO: 'Repetido',
};

/** Cambia cada vez que se abre la ventana o se elige otro archivo: lo que llegue de antes se ignora. */
let turnoImportar = 0;
let importacion = null; // { fondo, contenido, saldoActual, movimientos }

function mostrarErrorImportar(id, mensaje) {
    el(id).textContent = mensaje;
    el(id).hidden = !mensaje;
}

function abrirModalImportar(fondo) {
    turnoImportar += 1;
    importacion = { fondo, contenido: '', saldoActual: 0, movimientos: [] };
    const deuda = fondo.tipo === 'GASTOS';
    el('titulo-modal-importar').textContent = `Importar en ${fondo.nombre}`;
    el('importar-positivos').options[0].textContent = deuda ? 'Compras (aumentan lo que debes)' : 'Dinero que entra';
    el('importar-positivos').options[1].textContent = deuda ? 'Pagos (bajan lo que debes)' : 'Dinero que sale';
    el('importar-positivos').value = 'ENTRA';
    el('etiqueta-saldo-banco').textContent = deuda
        ? '¿Cuánto debes hoy, según el banco?' : '¿Qué saldo muestra hoy el banco?';
    el('importar-archivo').value = '';
    el('importar-saldo').value = '';
    prepararColumnas([]);
    volverAColumnas();
    abrirModal('modal-importar');
    el('importar-archivo').focus();
}

function volverAColumnas() {
    el('form-columnas').hidden = false;
    el('form-importar').hidden = true;
    mostrarErrorImportar('error-columnas', '');
}

/** Los bancos usan UTF-8 o la codificación de Windows; con la equivocada se dañan las tildes. */
async function leerArchivo(archivo) {
    const bytes = await archivo.arrayBuffer();
    try {
        return new TextDecoder('utf-8', { fatal: true }).decode(bytes);
    } catch (error) {
        return new TextDecoder('windows-1252').decode(bytes);
    }
}

/** Llena las listas y propone la columna por su título. Si no lo reconoce, se elige a mano. */
function prepararColumnas(columnas) {
    const pistas = {
        'importar-fecha': /^fecha/i,
        'importar-concepto': /descripci|concepto|detalle/i,
        'importar-valor': /^(valor|monto|importe)/i,
    };
    Object.entries(pistas).forEach(([id, pista]) => {
        const opciones = [new Option('Elige la columna', '')];
        columnas.forEach((columna, indice) => {
            const nombre = columna.nombre || `Columna ${indice + 1}`;
            const ejemplo = columna.ejemplo ? ` (ej. ${columna.ejemplo.slice(0, 40)})` : '';
            opciones.push(new Option(`${nombre}${ejemplo}`, indice));
        });
        el(id).replaceChildren(...opciones);
        const propuesta = columnas.findIndex((columna) => pista.test(columna.nombre));
        el(id).value = propuesta === -1 ? '' : String(propuesta);
    });
    el('importar-columnas').hidden = columnas.length === 0;
    el('form-columnas').querySelector('[type="submit"]').disabled = columnas.length === 0;
}

el('importar-archivo').addEventListener('change', async () => {
    turnoImportar += 1;
    const turno = turnoImportar;
    prepararColumnas([]);
    mostrarErrorImportar('error-columnas', '');
    const archivo = el('importar-archivo').files[0];
    if (!archivo) {
        return;
    }
    try {
        if (/\.(xlsx?|pdf)$/i.test(archivo.name)) {
            throw new Error('Ese archivo no es CSV. Si es de Excel, ábrelo y usa "Guardar como" CSV.');
        }
        if (archivo.size > LARGO_MAXIMO_ARCHIVO) {
            throw new Error('El archivo no puede pasar de 1 MB.');
        }
        const contenido = await leerArchivo(archivo);
        const columnas = await Almacen.consultar(`${RUTA}/importacion/columnas`, { contenido });
        if (turno === turnoImportar) {
            importacion.contenido = contenido;
            prepararColumnas(columnas);
        }
    } catch (error) {
        if (turno === turnoImportar) {
            mostrarErrorImportar('error-columnas', error.message);
        }
    }
});

el('form-columnas').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    const turno = turnoImportar;
    const [fecha, concepto, valor] = ['importar-fecha', 'importar-concepto', 'importar-valor']
        .map((id) => (el(id).value === '' ? null : Number(el(id).value)));
    const boton = el('form-columnas').querySelector('[type="submit"]');
    boton.disabled = true;
    mostrarErrorImportar('error-columnas', '');
    try {
        const revision = await Almacen.consultar(`${RUTA}/fondos/${importacion.fondo.id}/importacion/revision`, {
            contenido: importacion.contenido,
            columnas: { fecha, concepto, valor, positivoEntra: el('importar-positivos').value === 'ENTRA' },
        });
        if (turno === turnoImportar) {
            mostrarRevision(revision);
        }
    } catch (error) {
        if (turno === turnoImportar) {
            mostrarErrorImportar('error-columnas', error.message);
        }
    }
    if (turno === turnoImportar) {
        boton.disabled = false;
    }
});

function mostrarRevision(revision) {
    importacion.saldoActual = revision.saldoActual;
    importacion.movimientos = revision.movimientos
        .map((movimiento) => ({ ...movimiento, incluido: movimiento.estado !== 'REPETIDO' }));

    const ilegibles = el('importar-ilegibles');
    ilegibles.hidden = revision.ilegibles.length === 0;
    ilegibles.open = revision.movimientos.length === 0;
    ilegibles.querySelector('summary').textContent =
        `${revision.ilegibles.length} líneas no se pudieron leer y no se importan`;
    ilegibles.querySelector('ul').replaceChildren(...revision.ilegibles.map(({ linea, motivo }) => {
        const item = document.createElement('li');
        item.textContent = `Línea ${linea}: ${motivo}`;
        return item;
    }));

    el('importar-filas').replaceChildren(...importacion.movimientos.map(filaDeImportar));
    el('form-columnas').hidden = true;
    el('form-importar').hidden = false;
    mostrarErrorImportar('error-importar', '');
    actualizarCuentas();
}

function filaDeImportar(movimiento) {
    const fila = document.createElement('tr');
    const celda = (contenido) => {
        const td = document.createElement('td');
        td.append(contenido);
        fila.appendChild(td);
        return td;
    };

    const incluir = document.createElement('input');
    incluir.type = 'checkbox';
    incluir.checked = movimiento.incluido;
    incluir.setAttribute('aria-label', `Incluir ${movimiento.concepto}`);
    incluir.addEventListener('change', () => {
        movimiento.incluido = incluir.checked;
        fila.classList.toggle('excluido', !movimiento.incluido);
        actualizarCuentas();
    });
    fila.classList.toggle('excluido', !movimiento.incluido);
    celda(incluir);
    celda(formatearFecha(movimiento.fecha));

    const concepto = document.createElement('input');
    concepto.type = 'text';
    concepto.maxLength = 500;
    concepto.value = movimiento.concepto;
    concepto.setAttribute('aria-label', 'Descripción');
    concepto.addEventListener('keydown', (evento) => {
        if (evento.key === 'Enter') {
            evento.preventDefault(); // corregir un texto no debe guardar toda la importación
        }
    });
    concepto.addEventListener('input', () => { movimiento.concepto = concepto.value; });
    celda(concepto);

    celda(plata(movimiento.monto));

    const direccion = document.createElement('select');
    direccion.append(new Option('Entra (+)', 'ENTRA'), new Option('Sale (−)', 'SALE'));
    direccion.value = movimiento.direccion;
    direccion.setAttribute('aria-label', 'Tipo');
    direccion.addEventListener('change', () => {
        movimiento.direccion = direccion.value;
        actualizarCuentas();
    });
    celda(direccion);

    celda(ESTADOS_IMPORTAR[movimiento.estado]).className = `estado-${movimiento.estado.toLowerCase()}`;
    return fila;
}

/** Dice cómo quedaría todo antes de guardar, incluido el ajuste, que si no pasaría sin notarse. */
function actualizarCuentas() {
    const incluidos = importacion.movimientos.filter((movimiento) => movimiento.incluido);
    el('importar-resumen').textContent = `${incluidos.length} de ${importacion.movimientos.length} movimientos marcados.`;
    el('form-importar').querySelector('[type="submit"]').disabled = incluidos.length === 0;

    const sumado = incluidos.reduce(
        (suma, { monto, direccion }) => suma + (direccion === 'ENTRA' ? monto : -monto), importacion.saldoActual);
    let texto = `Hoy el fondo tiene ${plata(importacion.saldoActual)}. Con lo marcado sumaría ${plata(sumado)}.`;
    if (el('importar-saldo').value !== '') {
        const saldo = Number(el('importar-saldo').value);
        const ajuste = Math.round((saldo - sumado) * 100) / 100;
        texto += ajuste === 0
            ? ' Coincide con el banco.'
            : ` Para que quede en ${plata(saldo)}, la cantidad inicial del fondo ${ajuste > 0 ? 'sube' : 'baja'} ${plata(Math.abs(ajuste))}.`
                + ' Es normal si importas movimientos anteriores al fondo; si no, revisa que no falte ni sobre alguno.';
    }
    el('importar-cuentas').textContent = texto;
}

el('importar-saldo').addEventListener('input', actualizarCuentas);
el('importar-volver').addEventListener('click', volverAColumnas);

el('form-importar').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    const movimientos = importacion.movimientos.filter((movimiento) => movimiento.incluido)
        .map(({ fecha, concepto, monto, direccion }) => ({ fecha, concepto: concepto.trim(), monto, direccion }));
    if (movimientos.some((movimiento) => !movimiento.concepto)) {
        mostrarErrorImportar('error-importar', 'Hay un movimiento marcado sin descripción.');
        return;
    }
    mostrarErrorImportar('error-importar', '');
    await guardarVentana(el('form-importar'), `/fondos/${importacion.fondo.id}/importacion`, {
        movimientos, saldoBanco: Number(el('importar-saldo').value),
    });
});

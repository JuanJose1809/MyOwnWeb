const el = (id) => document.getElementById(id);

const CLAVE = 'finanzas';

const TIPOS = {
    cuenta: 'Cuenta',
    ahorro: 'Ahorro',
    gastos: 'Gastos',
    inversiones: 'Inversiones',
};

/** Los gastos son plata que debes, así que restan del disponible. */
const TIPOS_A_FAVOR = ['cuenta', 'ahorro', 'inversiones'];

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

const formatoMoneda = new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
});

function plata(valor) {
    return formatoMoneda.format(valor || 0);
}

function generarId() {
    return `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

function fechaIsoDeHoy() {
    const hoy = new Date();
    return `${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, '0')}-${String(hoy.getDate()).padStart(2, '0')}`;
}

function formatearFecha(iso) {
    const [anio, mes, dia] = iso.split('-');
    return `${dia}/${mes}/${anio}`;
}

function nombreDeMes(clave) {
    const [anio, mes] = clave.split('-');
    return `${NOMBRES_MES[Number(mes) - 1]} ${anio}`;
}

function cargar() {
    const guardado = localStorage.getItem(CLAVE);
    if (!guardado) {
        return { fondos: [], deudas: [] };
    }
    try {
        const datos = JSON.parse(guardado);
        return { fondos: datos.fondos || [], deudas: datos.deudas || [] };
    } catch (error) {
        return { fondos: [], deudas: [] }; // JSON corrupto: se empieza de cero
    }
}

const estado = cargar();

function guardar() {
    localStorage.setItem(CLAVE, JSON.stringify(estado));
}

/** Saldo = lo que se puso al crearlo, más lo que entró, menos lo que salió. */
function saldoDe(fondo) {
    return fondo.movimientos.reduce(
        (total, m) => (m.direccion === 'entra' ? total + m.monto : total - m.monto),
        fondo.montoInicial,
    );
}

/**
 * Si JuanJo se incluye, la cuenta se parte entre todos (él también), pero
 * solo se cobra la parte de los demás: la suya queda como gasto propio.
 */
function calculosDeuda(deuda) {
    const participantes = deuda.personas.length + (deuda.meIncluyo ? 1 : 0);
    const porPersona = participantes > 0 ? deuda.montoTotal / participantes : 0;
    const pendientes = deuda.personas.filter((p) => !p.pagado);
    return {
        participantes,
        porPersona,
        aCobrarTotal: porPersona * deuda.personas.length,
        aCobrarPendiente: porPersona * pendientes.length,
        miParte: deuda.meIncluyo ? porPersona : 0,
    };
}

function totales() {
    let aFavor = 0;
    let gastos = 0;
    estado.fondos.forEach((fondo) => {
        const saldo = saldoDe(fondo);
        if (TIPOS_A_FAVOR.includes(fondo.tipo)) {
            aFavor += saldo;
        } else {
            gastos += saldo;
        }
    });
    const porCobrar = estado.deudas.reduce((t, d) => t + calculosDeuda(d).aCobrarPendiente, 0);
    const actual = aFavor - gastos;
    return { aFavor, gastos, porCobrar, actual, total: actual + porCobrar };
}

// --- ventanas emergentes -------------------------------------------------

function abrirModal(idModal) {
    el('fondo-modal').hidden = false;
    el(idModal).hidden = false;
}

function cerrarModales() {
    el('fondo-modal').hidden = true;
    ['modal-fondo', 'modal-movimiento', 'modal-deuda'].forEach((id) => {
        el(id).hidden = true;
    });
}

document.querySelectorAll('[data-cerrar]').forEach((boton) => {
    boton.addEventListener('click', cerrarModales);
});
el('fondo-modal').addEventListener('click', cerrarModales);
document.addEventListener('keydown', (evento) => {
    if (evento.key === 'Escape') {
        cerrarModales();
    }
});

// --- situación actual ----------------------------------------------------

function renderizarSituacion() {
    const t = totales();

    const actual = el('calculo-actual');
    actual.textContent = plata(t.actual);
    actual.classList.toggle('negativa', t.actual < 0);

    const total = el('calculo-total');
    total.textContent = plata(t.total);
    total.classList.toggle('negativa', t.total < 0);

    const desglose = el('desglose');
    desglose.innerHTML = '';

    Object.entries(TIPOS).forEach(([tipo, etiqueta]) => {
        const fondos = estado.fondos.filter((f) => f.tipo === tipo);
        const caja = document.createElement('div');
        caja.className = 'desglose-tipo';

        const titulo = document.createElement('h4');
        titulo.textContent = etiqueta;
        caja.appendChild(titulo);

        if (fondos.length === 0) {
            const vacio = document.createElement('p');
            vacio.className = 'vacio';
            vacio.textContent = 'Sin fondos.';
            caja.appendChild(vacio);
        } else {
            let suma = 0;
            fondos.forEach((fondo) => {
                const saldo = saldoDe(fondo);
                suma += saldo;
                const linea = document.createElement('div');
                linea.className = 'desglose-linea';
                const nombre = document.createElement('span');
                nombre.textContent = fondo.nombre;
                const valor = document.createElement('span');
                valor.textContent = plata(saldo);
                linea.appendChild(nombre);
                linea.appendChild(valor);
                caja.appendChild(linea);
            });
            const lineaTotal = document.createElement('div');
            lineaTotal.className = 'desglose-linea desglose-total';
            const etiquetaTotal = document.createElement('span');
            etiquetaTotal.textContent = 'Total';
            const valorTotal = document.createElement('span');
            valorTotal.textContent = plata(suma);
            lineaTotal.appendChild(etiquetaTotal);
            lineaTotal.appendChild(valorTotal);
            caja.appendChild(lineaTotal);
        }

        desglose.appendChild(caja);
    });

    renderizarDeudas();
}

function renderizarDeudas() {
    const contenedor = el('lista-deudas');
    contenedor.innerHTML = '';

    if (estado.deudas.length === 0) {
        const vacio = document.createElement('p');
        vacio.className = 'vacio';
        vacio.textContent = 'No hay deudas por cobrar. Se crean desde el apartado Crear.';
        contenedor.appendChild(vacio);
        return;
    }

    [...estado.deudas]
        .sort((a, b) => a.fecha.localeCompare(b.fecha))
        .forEach((deuda) => {
            const calculos = calculosDeuda(deuda);
            const caja = document.createElement('div');
            caja.className = 'deuda';

            const cabecera = document.createElement('div');
            cabecera.className = 'deuda-cabecera';

            const fecha = document.createElement('span');
            fecha.className = 'deuda-fecha';
            fecha.textContent = formatearFecha(deuda.fecha);
            cabecera.appendChild(fecha);

            const monto = document.createElement('span');
            monto.className = 'deuda-monto';
            monto.textContent = plata(deuda.montoTotal);
            cabecera.appendChild(monto);

            const resumen = document.createElement('span');
            resumen.className = 'deuda-resumen';
            const partes = [
                `${calculos.participantes} participantes`,
                `${plata(calculos.porPersona)} c/u`,
                `por cobrar ${plata(calculos.aCobrarPendiente)}`,
            ];
            if (deuda.meIncluyo) {
                partes.push(`tu parte ${plata(calculos.miParte)}`);
            }
            resumen.textContent = partes.join(' · ');
            cabecera.appendChild(resumen);

            const eliminar = document.createElement('button');
            eliminar.type = 'button';
            eliminar.className = 'boton-eliminar';
            eliminar.textContent = '✕';
            eliminar.title = 'Eliminar deuda';
            eliminar.addEventListener('click', () => {
                estado.deudas.splice(estado.deudas.indexOf(deuda), 1);
                guardar();
                renderizarTodo();
            });
            cabecera.appendChild(eliminar);

            caja.appendChild(cabecera);

            const personas = document.createElement('div');
            personas.className = 'deuda-personas';

            deuda.personas.forEach((persona) => {
                const fila = document.createElement('label');
                fila.className = persona.pagado ? 'persona pagado' : 'persona';

                const check = document.createElement('input');
                check.type = 'checkbox';
                check.checked = Boolean(persona.pagado);
                check.addEventListener('change', () => {
                    persona.pagado = check.checked;
                    guardar();
                    renderizarTodo();
                });
                fila.appendChild(check);

                const nombre = document.createElement('span');
                nombre.className = 'persona-nombre';
                nombre.textContent = persona.nombre;
                fila.appendChild(nombre);

                const valor = document.createElement('span');
                valor.className = 'persona-monto';
                valor.textContent = plata(calculos.porPersona);
                fila.appendChild(valor);

                personas.appendChild(fila);
            });

            if (deuda.meIncluyo) {
                const fila = document.createElement('div');
                fila.className = 'persona';

                const yo = document.createElement('span');
                yo.className = 'persona-yo';
                yo.textContent = 'tú';
                fila.appendChild(yo);

                const nombre = document.createElement('span');
                nombre.className = 'persona-nombre';
                nombre.textContent = 'Tu parte (no se cobra, queda como gasto tuyo)';
                fila.appendChild(nombre);

                const valor = document.createElement('span');
                valor.className = 'persona-monto';
                valor.textContent = plata(calculos.miParte);
                fila.appendChild(valor);

                personas.appendChild(fila);
            }

            caja.appendChild(personas);
            contenedor.appendChild(caja);
        });
}

// --- movimientos ---------------------------------------------------------

function renderizarFondos() {
    const contenedor = el('lista-fondos');
    contenedor.innerHTML = '';

    if (estado.fondos.length === 0) {
        const vacio = document.createElement('p');
        vacio.className = 'vacio';
        vacio.textContent = 'Todavía no hay fondos. Créalos desde el apartado Crear.';
        contenedor.appendChild(vacio);
        return;
    }

    estado.fondos.forEach((fondo) => {
        const caja = document.createElement('div');
        caja.className = 'fondo';

        const cabecera = document.createElement('div');
        cabecera.className = 'fondo-cabecera';

        const nombre = document.createElement('span');
        nombre.className = 'fondo-nombre';
        nombre.textContent = fondo.nombre;
        cabecera.appendChild(nombre);

        const etiqueta = document.createElement('span');
        etiqueta.className = `etiqueta-tipo tipo-${fondo.tipo}`;
        etiqueta.textContent = TIPOS[fondo.tipo];
        cabecera.appendChild(etiqueta);

        const saldo = document.createElement('span');
        saldo.className = 'fondo-saldo';
        saldo.textContent = plata(saldoDe(fondo));
        cabecera.appendChild(saldo);

        const agregar = document.createElement('button');
        agregar.type = 'button';
        agregar.className = 'boton-accion';
        agregar.textContent = 'Movimiento';
        agregar.addEventListener('click', () => abrirModalMovimiento(fondo));
        cabecera.appendChild(agregar);

        const eliminar = document.createElement('button');
        eliminar.type = 'button';
        eliminar.className = 'boton-eliminar';
        eliminar.textContent = '✕';
        eliminar.title = 'Eliminar fondo';
        eliminar.addEventListener('click', () => {
            estado.fondos.splice(estado.fondos.indexOf(fondo), 1);
            guardar();
            renderizarTodo();
        });
        cabecera.appendChild(eliminar);

        caja.appendChild(cabecera);

        const porMes = {};
        fondo.movimientos.forEach((m) => {
            const mes = m.fecha.slice(0, 7);
            if (!porMes[mes]) {
                porMes[mes] = [];
            }
            porMes[mes].push(m);
        });

        const meses = Object.keys(porMes).sort().reverse();
        if (meses.length === 0) {
            const vacio = document.createElement('p');
            vacio.className = 'vacio';
            vacio.textContent = 'Sin movimientos todavía.';
            caja.appendChild(vacio);
        }

        meses.forEach((mes) => {
            const bloque = document.createElement('div');
            bloque.className = 'mes-movimientos';

            const titulo = document.createElement('h4');
            titulo.textContent = nombreDeMes(mes);
            bloque.appendChild(titulo);

            porMes[mes]
                .sort((a, b) => b.fecha.localeCompare(a.fecha))
                .forEach((movimiento) => {
                    const fila = document.createElement('div');
                    fila.className = 'movimiento';

                    const fecha = document.createElement('span');
                    fecha.className = 'movimiento-fecha';
                    fecha.textContent = formatearFecha(movimiento.fecha);
                    fila.appendChild(fecha);

                    const concepto = document.createElement('span');
                    concepto.className = 'movimiento-concepto';
                    concepto.textContent = movimiento.concepto;
                    fila.appendChild(concepto);

                    const monto = document.createElement('span');
                    monto.className = `movimiento-monto ${movimiento.direccion}`;
                    monto.textContent = `${movimiento.direccion === 'entra' ? '+' : '−'} ${plata(movimiento.monto)}`;
                    fila.appendChild(monto);

                    const eliminarMov = document.createElement('button');
                    eliminarMov.type = 'button';
                    eliminarMov.className = 'boton-eliminar';
                    eliminarMov.textContent = '✕';
                    eliminarMov.title = 'Eliminar movimiento';
                    eliminarMov.addEventListener('click', () => {
                        fondo.movimientos.splice(fondo.movimientos.indexOf(movimiento), 1);
                        guardar();
                        renderizarTodo();
                    });
                    fila.appendChild(eliminarMov);

                    bloque.appendChild(fila);
                });

            caja.appendChild(bloque);
        });

        contenedor.appendChild(caja);
    });
}

// --- crear ---------------------------------------------------------------

let tipoEnCreacion = null;
let fondoDelMovimiento = null;
let personasNuevaDeuda = [];

function abrirModalFondo(tipo) {
    tipoEnCreacion = tipo;
    el('titulo-modal-fondo').textContent = `Crear fondo de ${TIPOS[tipo].toLowerCase()}`;
    el('etiqueta-monto').textContent = tipo === 'gastos' ? 'Gastos acumulados' : 'Cantidad';
    el('fondo-nombre').value = '';
    el('fondo-monto').value = '';
    el('error-fondo').hidden = true;
    abrirModal('modal-fondo');
    el('fondo-nombre').focus();
}

function abrirModalMovimiento(fondo) {
    fondoDelMovimiento = fondo;
    el('titulo-modal-movimiento').textContent = `Movimiento en ${fondo.nombre}`;
    el('movimiento-fecha').value = fechaIsoDeHoy();
    el('movimiento-concepto').value = '';
    el('movimiento-monto').value = '';
    el('movimiento-direccion').value = 'entra';
    el('error-movimiento').hidden = true;
    abrirModal('modal-movimiento');
    el('movimiento-concepto').focus();
}

function renderizarPersonasNuevas() {
    const lista = el('lista-personas-nueva');
    lista.innerHTML = '';
    personasNuevaDeuda.forEach((nombre, indice) => {
        const chip = document.createElement('li');
        chip.className = 'chip-persona';
        chip.textContent = nombre;
        const quitar = document.createElement('button');
        quitar.type = 'button';
        quitar.textContent = '✕';
        quitar.addEventListener('click', () => {
            personasNuevaDeuda.splice(indice, 1);
            renderizarPersonasNuevas();
        });
        chip.appendChild(quitar);
        lista.appendChild(chip);
    });
}

function abrirModalDeuda() {
    personasNuevaDeuda = [];
    el('deuda-fecha').value = fechaIsoDeHoy();
    el('deuda-monto').value = '';
    el('deuda-persona').value = '';
    el('deuda-me-incluyo').checked = false;
    el('error-deuda').hidden = true;
    renderizarPersonasNuevas();
    abrirModal('modal-deuda');
    el('deuda-monto').focus();
}

document.querySelectorAll('.tarjeta-crear[data-tipo]').forEach((tarjeta) => {
    tarjeta.addEventListener('click', () => abrirModalFondo(tarjeta.dataset.tipo));
});

el('crear-deuda').addEventListener('click', abrirModalDeuda);

el('agregar-persona').addEventListener('click', () => {
    const campo = el('deuda-persona');
    const nombre = campo.value.trim();
    if (!nombre) {
        return;
    }
    personasNuevaDeuda.push(nombre);
    campo.value = '';
    campo.focus();
    renderizarPersonasNuevas();
});

el('deuda-persona').addEventListener('keydown', (evento) => {
    if (evento.key === 'Enter') {
        evento.preventDefault();
        el('agregar-persona').click();
    }
});

el('form-fondo').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const nombre = el('fondo-nombre').value.trim();
    const monto = Number(el('fondo-monto').value);
    if (!nombre || Number.isNaN(monto)) {
        el('error-fondo').textContent = 'Escribe un nombre y una cantidad.';
        el('error-fondo').hidden = false;
        return;
    }
    estado.fondos.push({
        id: generarId(),
        tipo: tipoEnCreacion,
        nombre,
        montoInicial: monto,
        movimientos: [],
    });
    guardar();
    cerrarModales();
    renderizarTodo();
    mostrarPanel('movimientos');
});

el('form-movimiento').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const fecha = el('movimiento-fecha').value;
    const concepto = el('movimiento-concepto').value.trim();
    const monto = Number(el('movimiento-monto').value);
    if (!fecha || !concepto || !(monto > 0)) {
        el('error-movimiento').textContent = 'Completa fecha, concepto y un monto mayor a cero.';
        el('error-movimiento').hidden = false;
        return;
    }
    fondoDelMovimiento.movimientos.push({
        id: generarId(),
        fecha,
        concepto,
        monto,
        direccion: el('movimiento-direccion').value,
    });
    guardar();
    cerrarModales();
    renderizarTodo();
});

el('form-deuda').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const fecha = el('deuda-fecha').value;
    const montoTotal = Number(el('deuda-monto').value);
    if (!fecha || !(montoTotal > 0)) {
        el('error-deuda').textContent = 'Completa la fecha y una cantidad mayor a cero.';
        el('error-deuda').hidden = false;
        return;
    }
    if (personasNuevaDeuda.length === 0) {
        el('error-deuda').textContent = 'Agrega al menos una persona a cobrar.';
        el('error-deuda').hidden = false;
        return;
    }
    estado.deudas.push({
        id: generarId(),
        fecha,
        montoTotal,
        meIncluyo: el('deuda-me-incluyo').checked,
        personas: personasNuevaDeuda.map((nombre) => ({ id: generarId(), nombre, pagado: false })),
    });
    guardar();
    cerrarModales();
    renderizarTodo();
    mostrarPanel('situacion');
});

// --- pestañas ------------------------------------------------------------

function mostrarPanel(nombre) {
    ['situacion', 'movimientos', 'crear'].forEach((panel) => {
        el(`panel-${panel}`).hidden = panel !== nombre;
    });
    document.querySelectorAll('#pestanas button').forEach((boton) => {
        boton.classList.toggle('pestana-activa', boton.dataset.panel === nombre);
    });
}

document.querySelectorAll('#pestanas button').forEach((boton) => {
    boton.addEventListener('click', () => mostrarPanel(boton.dataset.panel));
});

function renderizarTodo() {
    renderizarSituacion();
    renderizarFondos();
}

renderizarTodo();

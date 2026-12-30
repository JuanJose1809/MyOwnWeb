const el = (id) => document.getElementById(id);

const RUTA = '/api/finanzas';

const TIPOS = {
    CUENTA: 'Cuenta',
    AHORRO: 'Ahorro',
    GASTOS: 'Gastos',
    INVERSIONES: 'Inversiones',
};

const AJUSTES = {
    SUMAR: { boton: '+ Sumar', titulo: 'Sumar a la deuda de', etiqueta: 'Cuánto más te debe', guardar: 'Sumar' },
    RESTAR: { boton: '− Restar', titulo: 'Restar a la deuda de', etiqueta: 'Cuánto te abonó', guardar: 'Restar' },
};

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

const formatoMoneda = new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
});

const CLAVE_MONTOS_OCULTOS = 'finanzas-montos-ocultos';

/** Se recuerda en este navegador: si quedaron ocultos, al volver a entrar siguen ocultos. */
let montosOcultos = localStorage.getItem(CLAVE_MONTOS_OCULTOS) === '1';

/** Todo monto que se muestre en la página pasa por aquí, para que el botón los oculte todos. */
function plata(valor) {
    if (montosOcultos) {
        return '$\u00a0••••••'; // siempre igual de largo, para no dar pistas de la cantidad
    }
    return formatoMoneda.format(valor || 0);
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

/** Los saldos y las cuentas de cada deuda ya vienen calculados del servidor. */
let estado = { calculoActual: 0, calculoTotal: 0, fondos: [], deudas: [] };

async function recargar() {
    estado = await Almacen.pedir(RUTA);
    renderizarTodo();
}

function cambiar(metodo, ruta, cuerpo) {
    return Almacen.cambiar(metodo, `${RUTA}${ruta}`, cuerpo, recargar);
}

/**
 * Guarda lo de una ventana emergente y la cierra. Si falla la deja abierta, con
 * lo escrito, y mientras espera no deja enviarlo dos veces.
 */
async function guardarVentana(formulario, ruta, cuerpo) {
    const boton = formulario.querySelector('[type="submit"]');
    boton.disabled = true;
    const guardado = await cambiar('POST', ruta, cuerpo);
    boton.disabled = false;
    if (guardado || Almacen.esDemo()) {
        cerrarModales();
    }
    return guardado;
}

// --- ventanas emergentes -------------------------------------------------

function abrirModal(idModal) {
    el('fondo-modal').hidden = false;
    el(idModal).hidden = false;
}

function cerrarModales() {
    el('fondo-modal').hidden = true;
    ['modal-fondo', 'modal-movimiento', 'modal-deuda', 'modal-ajuste', 'modal-importar'].forEach((id) => {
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
    const actual = el('calculo-actual');
    actual.textContent = plata(estado.calculoActual);
    actual.classList.toggle('negativa', !montosOcultos && estado.calculoActual < 0);

    const total = el('calculo-total');
    total.textContent = plata(estado.calculoTotal);
    total.classList.toggle('negativa', !montosOcultos && estado.calculoTotal < 0);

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
                suma += fondo.saldo;
                const linea = document.createElement('div');
                linea.className = 'desglose-linea';
                const nombre = document.createElement('span');
                nombre.textContent = fondo.nombre;
                const valor = document.createElement('span');
                valor.textContent = plata(fondo.saldo);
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

function botonAjuste(persona, operacion) {
    const { boton: texto, titulo } = AJUSTES[operacion];
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'boton-ajuste';
    boton.textContent = texto;
    boton.setAttribute('aria-label', `${titulo} ${persona.nombre}`);
    boton.addEventListener('click', () => abrirModalAjuste(persona, operacion));
    return boton;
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

    estado.deudas.forEach((deuda) => {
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
            `${deuda.participantes} participantes`,
            `${plata(deuda.porPersona)} c/u`,
            `por cobrar ${plata(deuda.porCobrar)}`,
        ];
        if (deuda.meIncluyo) {
            partes.push(`tu parte ${plata(deuda.miParte)}`);
        }
        resumen.textContent = partes.join(' · ');
        cabecera.appendChild(resumen);

        const eliminar = document.createElement('button');
        eliminar.type = 'button';
        eliminar.className = 'boton-eliminar';
        eliminar.textContent = '✕';
        eliminar.title = 'Eliminar deuda';
        eliminar.addEventListener('click', () => {
            eliminar.disabled = true;
            cambiar('DELETE', `/deudas/${deuda.id}`);
        });
        cabecera.appendChild(eliminar);

        caja.appendChild(cabecera);

        const personas = document.createElement('div');
        personas.className = 'deuda-personas';

        deuda.personas.forEach((persona) => {
            const fila = document.createElement('div');
            fila.className = persona.pagado ? 'persona pagado' : 'persona';

            const marca = document.createElement('label');
            marca.className = 'persona-marca';
            fila.appendChild(marca);

            const check = document.createElement('input');
            check.type = 'checkbox';
            check.checked = persona.pagado;
            check.addEventListener('change', () => {
                cambiar(check.checked ? 'PUT' : 'DELETE', `/personas/${persona.id}/pagado`);
            });
            marca.appendChild(check);

            const nombre = document.createElement('span');
            nombre.className = 'persona-nombre';
            nombre.textContent = persona.nombre;
            marca.appendChild(nombre);

            if (!persona.pagado) {
                fila.appendChild(botonAjuste(persona, 'SUMAR'));
                fila.appendChild(botonAjuste(persona, 'RESTAR'));
            }

            if (persona.debe !== deuda.porPersona) {
                const inicial = document.createElement('span');
                inicial.className = 'persona-inicial';
                inicial.textContent = `inicial ${plata(deuda.porPersona)}`;
                fila.appendChild(inicial);
            }

            const valor = document.createElement('span');
            valor.className = 'persona-monto';
            valor.textContent = plata(persona.debe);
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
            valor.textContent = plata(deuda.miParte);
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
        etiqueta.className = `etiqueta-tipo tipo-${fondo.tipo.toLowerCase()}`;
        etiqueta.textContent = TIPOS[fondo.tipo];
        cabecera.appendChild(etiqueta);

        const saldo = document.createElement('span');
        saldo.className = 'fondo-saldo';
        saldo.textContent = plata(fondo.saldo);
        cabecera.appendChild(saldo);

        const agregar = document.createElement('button');
        agregar.type = 'button';
        agregar.className = 'boton-accion';
        agregar.textContent = 'Movimiento';
        agregar.addEventListener('click', () => abrirModalMovimiento(fondo));
        cabecera.appendChild(agregar);

        const importar = document.createElement('button');
        importar.type = 'button';
        importar.className = 'boton-accion';
        importar.textContent = 'Importar';
        importar.addEventListener('click', () => abrirModalImportar(fondo)); // está en importar.js
        cabecera.appendChild(importar);

        const eliminar = document.createElement('button');
        eliminar.type = 'button';
        eliminar.className = 'boton-eliminar';
        eliminar.textContent = '✕';
        eliminar.title = 'Eliminar fondo';
        eliminar.addEventListener('click', () => {
            eliminar.disabled = true;
            cambiar('DELETE', `/fondos/${fondo.id}`);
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

            porMes[mes].forEach((movimiento) => {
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
                monto.className = `movimiento-monto ${movimiento.direccion.toLowerCase()}`;
                monto.textContent = `${movimiento.direccion === 'ENTRA' ? '+' : '−'} ${plata(movimiento.monto)}`;
                fila.appendChild(monto);

                const eliminarMov = document.createElement('button');
                eliminarMov.type = 'button';
                eliminarMov.className = 'boton-eliminar';
                eliminarMov.textContent = '✕';
                eliminarMov.title = 'Eliminar movimiento';
                eliminarMov.addEventListener('click', () => {
                    eliminarMov.disabled = true;
                    cambiar('DELETE', `/movimientos/${movimiento.id}`);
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
let ajusteEnCurso = null;

function abrirModalFondo(tipo) {
    tipoEnCreacion = tipo;
    el('titulo-modal-fondo').textContent = `Crear fondo de ${TIPOS[tipo].toLowerCase()}`;
    el('etiqueta-monto').textContent = tipo === 'GASTOS' ? 'Gastos acumulados' : 'Cantidad';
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
    el('movimiento-direccion').value = 'ENTRA';
    el('error-movimiento').hidden = true;
    abrirModal('modal-movimiento');
    el('movimiento-concepto').focus();
}

function abrirModalAjuste(persona, operacion) {
    const textos = AJUSTES[operacion];
    ajusteEnCurso = { persona, operacion };
    el('titulo-modal-ajuste').textContent = `${textos.titulo} ${persona.nombre}`;
    el('ajuste-debe').textContent = `Hoy te debe ${plata(persona.debe)}.`;
    el('etiqueta-ajuste').textContent = textos.etiqueta;
    el('guardar-ajuste').textContent = textos.guardar;
    el('ajuste-monto').value = '';
    el('error-ajuste').hidden = true;
    abrirModal('modal-ajuste');
    el('ajuste-monto').focus();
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

el('form-fondo').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    const nombre = el('fondo-nombre').value.trim();
    const monto = Number(el('fondo-monto').value);
    if (!nombre || Number.isNaN(monto)) {
        el('error-fondo').textContent = 'Escribe un nombre y una cantidad.';
        el('error-fondo').hidden = false;
        return;
    }
    if (await guardarVentana(el('form-fondo'), '/fondos', { tipo: tipoEnCreacion, nombre, cantidad: monto })) {
        mostrarPanel('movimientos');
    }
});

el('form-movimiento').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    const fecha = el('movimiento-fecha').value;
    const concepto = el('movimiento-concepto').value.trim();
    const monto = Number(el('movimiento-monto').value);
    if (!fecha || !concepto || !(monto > 0)) {
        el('error-movimiento').textContent = 'Completa fecha, concepto y un monto mayor a cero.';
        el('error-movimiento').hidden = false;
        return;
    }
    await guardarVentana(el('form-movimiento'), `/fondos/${fondoDelMovimiento.id}/movimientos`, {
        fecha, concepto, monto, direccion: el('movimiento-direccion').value,
    });
});

el('form-ajuste').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    const { persona, operacion } = ajusteEnCurso;
    const monto = Number(el('ajuste-monto').value);
    if (!(monto > 0)) {
        el('error-ajuste').textContent = 'Escribe un monto mayor a cero.';
        el('error-ajuste').hidden = false;
        return;
    }
    await guardarVentana(el('form-ajuste'), `/personas/${persona.id}/ajustes`, { operacion, monto });
});

el('form-deuda').addEventListener('submit', async (evento) => {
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
    const cuerpo = {
        fecha, montoTotal, meIncluyo: el('deuda-me-incluyo').checked, personas: personasNuevaDeuda,
    };
    if (await guardarVentana(el('form-deuda'), '/deudas', cuerpo)) {
        mostrarPanel('situacion');
    }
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

// --- ocultar montos ------------------------------------------------------

function renderizarBotonMontos() {
    el('boton-montos').textContent = montosOcultos ? 'Mostrar montos' : 'Ocultar montos';
    el('boton-montos').hidden = false;
}

el('boton-montos').addEventListener('click', () => {
    montosOcultos = !montosOcultos;
    localStorage.setItem(CLAVE_MONTOS_OCULTOS, montosOcultos ? '1' : '0');
    renderizarBotonMontos();
    renderizarTodo();
});

renderizarBotonMontos();

Almacen.cargar(recargar);

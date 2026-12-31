const el = (id) => document.getElementById(id);

const RUTA = '/api/finanzas';

const { TIPOS, plata } = Finanzas;

const AJUSTES = {
    SUMAR: {
        boton: '+ Sumar', titulo: 'Sumar a la deuda de', etiqueta: 'Cuánto más te debe', guardar: 'Sumar',
        nombre: 'Aumento', editar: 'Editar aumento de', signo: '+',
    },
    RESTAR: {
        boton: '− Restar', titulo: 'Restar a la deuda de', etiqueta: 'Cuánto te abonó', guardar: 'Restar',
        nombre: 'Abono', editar: 'Editar abono de', signo: '−',
    },
};

const NOMBRES_MES = [
    'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
    'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];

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
async function guardarVentana(formulario, ruta, cuerpo, metodo = 'POST') {
    const boton = formulario.querySelector('[type="submit"]');
    boton.disabled = true;
    const guardado = await cambiar(metodo, ruta, cuerpo);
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
    actual.classList.toggle('negativa', !Finanzas.montosOcultos() && estado.calculoActual < 0);

    const total = el('calculo-total');
    total.textContent = plata(estado.calculoTotal);
    total.classList.toggle('negativa', !Finanzas.montosOcultos() && estado.calculoTotal < 0);

    Finanzas.renderizarResumen(el('desglose'), estado.fondos);
    renderizarDeudas();
}

function botonAjuste(deuda, persona, operacion) {
    const { boton: texto, titulo } = AJUSTES[operacion];
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'boton-ajuste';
    boton.textContent = texto;
    boton.setAttribute('aria-label', `${titulo} ${persona.nombre}`);
    boton.addEventListener('click', () => abrirModalAjuste(deuda, persona, operacion));
    return boton;
}

/** Los aumentos y abonos de una persona, cada uno con su botón de editar y de eliminar. */
function listaAjustes(persona) {
    const lista = document.createElement('ul');
    lista.className = 'ajustes';
    persona.ajustes.forEach((ajuste) => {
        const { signo } = AJUSTES[ajuste.operacion];
        const fila = document.createElement('li');
        fila.className = 'ajuste';

        const fecha = document.createElement('span');
        fecha.className = 'movimiento-fecha';
        fecha.textContent = formatearFecha(ajuste.fecha);

        const concepto = document.createElement('span');
        concepto.className = 'movimiento-concepto';
        concepto.textContent = ajuste.concepto;

        const monto = document.createElement('span');
        monto.className = 'persona-monto';
        monto.textContent = `${signo} ${plata(ajuste.monto)}`;

        const editar = document.createElement('button');
        editar.type = 'button';
        editar.className = 'boton-ajuste';
        editar.textContent = 'Editar';
        editar.setAttribute('aria-label', `Editar ${ajuste.concepto}`);
        editar.addEventListener('click', () => abrirModalEditarAjuste(persona, ajuste));

        const eliminar = document.createElement('button');
        eliminar.type = 'button';
        eliminar.className = 'boton-eliminar';
        eliminar.textContent = '✕';
        eliminar.title = `Eliminar ${ajuste.concepto}`;
        eliminar.addEventListener('click', () => {
            eliminar.disabled = true;
            cambiar('DELETE', `/ajustes/${ajuste.id}`);
        });

        fila.append(fecha, concepto, monto, editar, eliminar);
        lista.appendChild(fila);
    });
    return lista;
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
        if (deuda.fechaPago) {
            partes.push(`pago estimado ${formatearFecha(deuda.fechaPago)}`);
        }
        resumen.textContent = partes.join(' · ');
        cabecera.appendChild(resumen);

        const editar = document.createElement('button');
        editar.type = 'button';
        editar.className = 'boton-ajuste';
        editar.textContent = 'Editar deuda';
        editar.addEventListener('click', () => abrirModalDeuda(deuda));
        cabecera.appendChild(editar);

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
                fila.appendChild(botonAjuste(deuda, persona, 'SUMAR'));
                fila.appendChild(botonAjuste(deuda, persona, 'RESTAR'));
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
            if (persona.ajustes.length > 0) {
                personas.appendChild(listaAjustes(persona));
            }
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
let deudaEnEdicion = null;
/** Lo que hará la ventana de sumar y restar al guardar: { ruta, metodo, operacion }. */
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

function abrirModalAjuste(deuda, persona, operacion) {
    ajusteEnCurso = { ruta: `/personas/${persona.id}/ajustes`, metodo: 'POST', operacion };
    prepararModalAjuste(persona, operacion, AJUSTES[operacion].titulo, AJUSTES[operacion].guardar);
    el('ajuste-fecha').value = fechaIsoDeHoy();
    el('ajuste-concepto').value = '';
    el('ajuste-monto').value = '';
    el('ajuste-fecha-pago').value = deuda.fechaPago || '';
    el('campo-ajuste-fecha-pago').hidden = false;
    el('ajuste-monto').focus();
}

/** La fecha estimada de pago es de la deuda, no de cada movimiento: se cambia en "Editar deuda". */
function abrirModalEditarAjuste(persona, ajuste) {
    ajusteEnCurso = { ruta: `/ajustes/${ajuste.id}`, metodo: 'PUT', operacion: ajuste.operacion };
    prepararModalAjuste(persona, ajuste.operacion, AJUSTES[ajuste.operacion].editar, 'Guardar');
    el('ajuste-fecha').value = ajuste.fecha;
    el('ajuste-concepto').value = ajuste.concepto;
    el('ajuste-monto').value = ajuste.monto;
    el('ajuste-fecha-pago').value = '';
    el('campo-ajuste-fecha-pago').hidden = true;
    el('ajuste-concepto').focus();
}

function prepararModalAjuste(persona, operacion, titulo, guardar) {
    const textos = AJUSTES[operacion];
    el('titulo-modal-ajuste').textContent = `${titulo} ${persona.nombre}`;
    el('ajuste-debe').textContent = `Hoy te debe ${plata(persona.debe)}.`;
    el('etiqueta-ajuste').textContent = textos.etiqueta;
    el('ajuste-concepto').placeholder = textos.nombre;
    el('guardar-ajuste').textContent = guardar;
    el('error-ajuste').hidden = true;
    abrirModal('modal-ajuste');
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

/** Sin deuda crea una; con deuda la edita: cambia los nombres, pero no agrega ni quita personas. */
function abrirModalDeuda(deuda = null) {
    deudaEnEdicion = deuda;
    personasNuevaDeuda = [];
    el('titulo-modal-deuda').textContent = deuda ? 'Editar deuda' : 'Nueva deuda a cobrar';
    el('guardar-deuda').textContent = deuda ? 'Guardar' : 'Crear';
    el('deuda-fecha').value = deuda ? deuda.fecha : fechaIsoDeHoy();
    el('deuda-fecha-pago').value = (deuda && deuda.fechaPago) || '';
    el('deuda-monto').value = deuda ? deuda.montoTotal : '';
    el('deuda-persona').value = '';
    el('deuda-me-incluyo').checked = Boolean(deuda && deuda.meIncluyo);
    el('error-deuda').hidden = true;
    el('fila-agregar-persona').hidden = Boolean(deuda);
    renderizarPersonasNuevas();
    el('nombres-deuda').replaceChildren(...(deuda ? deuda.personas : []).map((persona) => {
        const campo = document.createElement('input');
        campo.type = 'text';
        campo.required = true;
        campo.value = persona.nombre;
        campo.dataset.persona = persona.id;
        campo.setAttribute('aria-label', `Nombre de ${persona.nombre}`);
        return campo;
    }));
    abrirModal('modal-deuda');
    el('deuda-monto').focus();
}

document.querySelectorAll('.tarjeta-crear[data-tipo]').forEach((tarjeta) => {
    tarjeta.addEventListener('click', () => abrirModalFondo(tarjeta.dataset.tipo));
});

el('crear-deuda').addEventListener('click', () => abrirModalDeuda());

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
    const { ruta, metodo, operacion } = ajusteEnCurso;
    const fecha = el('ajuste-fecha').value;
    const monto = Number(el('ajuste-monto').value);
    if (!fecha || !(monto > 0)) {
        el('error-ajuste').textContent = 'Completa la fecha y un monto mayor a cero.';
        el('error-ajuste').hidden = false;
        return;
    }
    await guardarVentana(el('form-ajuste'), ruta, {
        operacion, monto, fecha, concepto: el('ajuste-concepto').value.trim(),
        fechaPago: el('ajuste-fecha-pago').value || null,
    }, metodo);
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
    if (!deudaEnEdicion && personasNuevaDeuda.length === 0) {
        el('error-deuda').textContent = 'Agrega al menos una persona a cobrar.';
        el('error-deuda').hidden = false;
        return;
    }
    const cuerpo = {
        fecha,
        montoTotal,
        meIncluyo: el('deuda-me-incluyo').checked,
        fechaPago: el('deuda-fecha-pago').value || null,
        personas: personasNuevaDeuda,
    };
    if (deudaEnEdicion) {
        cuerpo.personas = [...el('nombres-deuda').children]
            .map((campo) => ({ id: Number(campo.dataset.persona), nombre: campo.value }));
        await guardarVentana(el('form-deuda'), `/deudas/${deudaEnEdicion.id}`, cuerpo, 'PUT');
        return;
    }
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
    el('boton-montos').textContent = Finanzas.montosOcultos() ? 'Mostrar montos' : 'Ocultar montos';
    el('boton-montos').hidden = false;
}

el('boton-montos').addEventListener('click', () => {
    Finanzas.alternarMontos();
    renderizarBotonMontos();
    renderizarTodo();
});

renderizarBotonMontos();

Almacen.cargar(recargar);

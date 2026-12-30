const el = (id) => document.getElementById(id);

async function recargar() {
    await Pendientes.recargar();
    renderizarTodo();
}

function cambiar(metodo, ruta, cuerpo) {
    return Almacen.cambiar(metodo, `${Pendientes.RUTA_SIN_FECHA}${ruta}`, cuerpo, recargar);
}

function botonMarcar(item) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'item-marcar';
    boton.textContent = '✓';
    boton.title = item.borrado ? 'Quitar el borrado' : 'Marcar como hecho (borrado)';
    boton.addEventListener('click', () => {
        boton.disabled = true;
        cambiar(item.borrado ? 'DELETE' : 'PUT', `/${item.id}/borrado`);
    });
    return boton;
}

function botonEliminar(item) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'item-borrar';
    boton.textContent = '✕';
    boton.title = 'Eliminar';
    boton.addEventListener('click', () => {
        boton.disabled = true;
        cambiar('DELETE', `/${item.id}`);
    });
    return boton;
}

/** Las compras llevan además el precio. */
function botonEditar(fila, item) {
    const campos = [{ nombre: 'texto', valor: item.texto, type: 'text', maxlength: 500, 'aria-label': 'Texto' }];
    if (item.precio !== null) {
        campos.push({ nombre: 'precio', valor: item.precio, type: 'number', min: 0, step: 0.01, 'aria-label': 'Precio' });
    }
    return Pendientes.botonEditar(fila, campos, (datos) => cambiar('PUT', `/${item.id}`, datos));
}

function acciones(fila, item) {
    const contenedor = document.createElement('div');
    contenedor.className = 'item-acciones';
    contenedor.appendChild(botonEditar(fila, item));
    contenedor.appendChild(botonMarcar(item));
    contenedor.appendChild(botonEliminar(item));
    return contenedor;
}

function filaTexto(item) {
    const fila = document.createElement('div');
    fila.className = item.borrado ? 'item-fila item-borrado' : 'item-fila';

    const titulo = document.createElement('span');
    titulo.className = 'item-titulo';
    titulo.textContent = item.texto;
    fila.appendChild(titulo);

    fila.appendChild(acciones(fila, item));
    return fila;
}

function botonContador(texto, titulo, inactivo, alPulsar) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.textContent = texto;
    boton.title = titulo;
    boton.disabled = inactivo;
    boton.addEventListener('click', alPulsar);
    return boton;
}

/** Título, un valor que se sube o baja y los botones de siempre. */
function filaConValor(item, valor, menos, mas) {
    const fila = filaTexto(item);
    const contador = document.createElement('div');
    contador.className = 'contador';
    const numero = document.createElement('span');
    numero.className = 'contador-numero';
    numero.textContent = valor;
    contador.append(
        botonContador('−', menos.titulo, Boolean(menos.inactivo), () => cambiar('POST', `/${item.id}/restar`)),
        numero,
        botonContador('+', mas.titulo, Boolean(mas.inactivo), () => cambiar('POST', `/${item.id}/sumar`)));
    fila.insertBefore(contador, fila.lastChild);
    return fila;
}

/** Interés: al llegar a 0 queda borrado solo; si se vuelve a subir, deja de estarlo. */
function filaContador(item) {
    return filaConValor(item, item.numero, { titulo: 'Restar uno' }, { titulo: 'Sumar uno' });
}

/** Estudio: el porcentaje de avance tacha esa misma parte del título. */
function filaAvance(item) {
    const fila = filaConValor(item, `${item.avance}%`,
        { titulo: 'Bajar 10 %', inactivo: item.avance === 0 },
        { titulo: 'Subir 10 %', inactivo: item.avance === 100 });
    // El texto va en un span en línea: el tachado sigue los renglones uno tras otro.
    const texto = document.createElement('span');
    texto.className = 'texto-avance';
    texto.style.setProperty('--avance', `${item.avance}%`);
    texto.textContent = item.texto;
    fila.querySelector('.item-titulo').replaceChildren(texto);
    return fila;
}

function renderizarLista(contenedorId, lista, crearFila) {
    const contenedor = el(contenedorId);
    contenedor.innerHTML = '';
    lista.forEach((item) => contenedor.appendChild(crearFila(item)));
}

const ALTURA_MAXIMA_UNA_COLUMNA = 260;

function renderizarCompras() {
    const contenedor = el('lista-compras');
    contenedor.classList.remove('dos-columnas');
    contenedor.style.maxHeight = '';
    contenedor.innerHTML = '';

    Pendientes.deLista('COMPRAS').forEach((item) => {
        const fila = document.createElement('div');
        fila.className = item.borrado ? 'item-fila item-borrado' : 'item-fila';

        const titulo = document.createElement('span');
        titulo.className = 'item-titulo';
        titulo.textContent = item.texto;
        fila.appendChild(titulo);

        const precio = document.createElement('span');
        precio.className = 'item-precio';
        precio.textContent = Pendientes.formatearPrecio(item.precio);
        fila.appendChild(precio);

        fila.appendChild(acciones(fila, item));
        contenedor.appendChild(fila);
    });

    if (contenedor.scrollHeight > ALTURA_MAXIMA_UNA_COLUMNA) {
        contenedor.classList.add('dos-columnas');
        contenedor.style.maxHeight = `${Math.ceil(contenedor.scrollHeight / 2)}px`;
    }
}

function renderizarTodo() {
    // Mientras se está escribiendo el título no se pisa lo escrito.
    if (document.activeElement !== el('titulo-estudio')) {
        el('titulo-estudio').textContent = Pendientes.tituloEstudio();
    }
    renderizarLista('lista-estudio', Pendientes.deLista('ESTUDIO'), filaAvance);
    renderizarLista('lista-interes', Pendientes.deLista('INTERES'), filaContador);
    renderizarLista('lista-proyectos', Pendientes.deLista('PROYECTOS'), filaTexto);
    renderizarLista('lista-cp', Pendientes.deLista('CP'), filaTexto);
    renderizarLista('lista-lp', Pendientes.deLista('LP'), filaTexto);
    renderizarCompras();
    Pendientes.refrescarHistorial();
}

el('titulo-estudio').addEventListener('blur', () => {
    const titulo = el('titulo-estudio').textContent.trim() || 'Estudio';
    el('titulo-estudio').textContent = titulo;
    if (titulo !== Pendientes.tituloEstudio()) {
        cambiar('PUT', '/titulo-estudio', { titulo });
    }
});

el('titulo-estudio').addEventListener('keydown', (evento) => {
    if (evento.key === 'Enter') {
        evento.preventDefault();
        el('titulo-estudio').blur();
    }
});

/**
 * Agrega a la lista lo escrito en los campos ({ texto: id, precio: id, ... }).
 * Los vacía enseguida, para que un doble Enter no lo agregue dos veces, y si no
 * se pudo guardar devuelve lo escrito.
 */
function manejarFormulario(formId, lista, campos, obligatorios) {
    el(formId).addEventListener('submit', async (evento) => {
        evento.preventDefault();
        const escrito = {};
        Object.entries(campos).forEach(([nombre, id]) => { escrito[nombre] = el(id).value.trim(); });
        if (obligatorios.some((nombre) => !escrito[nombre])) {
            return;
        }
        Object.values(campos).forEach((id) => { el(id).value = ''; });
        const guardado = await cambiar('POST', `/listas/${lista}`, {
            texto: escrito.texto,
            numero: escrito.numero ? Number(escrito.numero) : null,
            precio: escrito.precio ? Number(escrito.precio) : null,
        });
        if (!guardado && !Almacen.esDemo()) {
            Object.entries(campos).forEach(([nombre, id]) => { el(id).value = el(id).value || escrito[nombre]; });
        }
    });
}

manejarFormulario('form-estudio', 'ESTUDIO', { texto: 'nuevo-estudio' }, ['texto']);
manejarFormulario('form-cp', 'CP', { texto: 'nuevo-cp' }, ['texto']);
manejarFormulario('form-lp', 'LP', { texto: 'nuevo-lp' }, ['texto']);
manejarFormulario('form-interes', 'INTERES',
    { texto: 'nuevo-interes', numero: 'nuevo-interes-numero' }, ['texto']);
manejarFormulario('form-proyectos', 'PROYECTOS', { texto: 'nuevo-proyecto' }, ['texto']);
manejarFormulario('form-compras', 'COMPRAS',
    { texto: 'nuevo-compra-nombre', precio: 'nuevo-compra-precio' }, ['texto', 'precio']);

Pendientes.montarHistorial();
Almacen.cargar(recargar);

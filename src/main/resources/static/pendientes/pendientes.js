const el = (id) => document.getElementById(id);

const estado = Pendientes.cargarSinFecha();

function restaurar() {
    Object.assign(estado, Pendientes.cargarSinFecha());
    renderizarTodo();
}

function guardar() {
    if (Almacen.rechazarEnDemo(restaurar)) {
        return;
    }
    Pendientes.guardarSinFecha(estado);
}

function botonMarcar(item) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'item-marcar';
    boton.textContent = '✓';
    boton.title = item.borrado ? 'Quitar el borrado' : 'Marcar como hecho (borrado)';
    boton.addEventListener('click', () => {
        item.borrado = !item.borrado;
        guardar();
        renderizarTodo();
    });
    return boton;
}

function botonEliminar(lista, item) {
    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'item-borrar';
    boton.textContent = '✕';
    boton.title = 'Eliminar';
    boton.addEventListener('click', () => {
        const indice = lista.indexOf(item);
        if (indice >= 0) {
            lista.splice(indice, 1);
            guardar();
            renderizarTodo();
        }
    });
    return boton;
}

function acciones(lista, item) {
    const contenedor = document.createElement('div');
    contenedor.className = 'item-acciones';
    contenedor.appendChild(botonMarcar(item));
    contenedor.appendChild(botonEliminar(lista, item));
    return contenedor;
}

function filaTexto(lista, item) {
    const fila = document.createElement('div');
    fila.className = item.borrado ? 'item-fila item-borrado' : 'item-fila';

    const titulo = document.createElement('span');
    titulo.className = 'item-titulo';
    titulo.textContent = item.texto;
    fila.appendChild(titulo);

    fila.appendChild(acciones(lista, item));
    return fila;
}

/**
 * Filas de Interés y Proyectos: título más un número que se sube o baja.
 * Al llegar a 0 queda borrado solo; si se vuelve a subir, deja de estarlo.
 */
function filaContador(lista, item) {
    const fila = document.createElement('div');
    fila.className = item.borrado ? 'item-fila item-borrado' : 'item-fila';

    const titulo = document.createElement('span');
    titulo.className = 'item-titulo';
    titulo.textContent = item.texto;
    fila.appendChild(titulo);

    const contador = document.createElement('div');
    contador.className = 'contador';

    const menos = document.createElement('button');
    menos.type = 'button';
    menos.textContent = '−';
    menos.title = 'Restar uno';
    menos.addEventListener('click', () => {
        item.numero = Math.max(0, item.numero - 1);
        if (item.numero === 0) {
            item.borrado = true;
        }
        guardar();
        renderizarTodo();
    });
    contador.appendChild(menos);

    const numero = document.createElement('span');
    numero.className = 'contador-numero';
    numero.textContent = item.numero;
    contador.appendChild(numero);

    const mas = document.createElement('button');
    mas.type = 'button';
    mas.textContent = '+';
    mas.title = 'Sumar uno';
    mas.addEventListener('click', () => {
        item.numero += 1;
        if (item.numero > 0) {
            item.borrado = false;
        }
        guardar();
        renderizarTodo();
    });
    contador.appendChild(mas);

    fila.appendChild(contador);
    fila.appendChild(acciones(lista, item));
    return fila;
}

function renderizarLista(contenedorId, lista, crearFila) {
    const contenedor = el(contenedorId);
    contenedor.innerHTML = '';
    lista.forEach((item) => contenedor.appendChild(crearFila(lista, item)));
}

const ALTURA_MAXIMA_UNA_COLUMNA = 260;

function renderizarCompras() {
    const contenedor = el('lista-compras');
    contenedor.classList.remove('dos-columnas');
    contenedor.style.maxHeight = '';
    contenedor.innerHTML = '';

    estado.compras.forEach((item) => {
        const fila = document.createElement('div');
        fila.className = item.borrado ? 'item-fila item-borrado' : 'item-fila';

        const titulo = document.createElement('span');
        titulo.className = 'item-titulo';
        titulo.textContent = item.nombre;
        fila.appendChild(titulo);

        const precio = document.createElement('span');
        precio.className = 'item-precio';
        precio.textContent = `$${item.precio}`;
        fila.appendChild(precio);

        fila.appendChild(acciones(estado.compras, item));
        contenedor.appendChild(fila);
    });

    if (contenedor.scrollHeight > ALTURA_MAXIMA_UNA_COLUMNA) {
        contenedor.classList.add('dos-columnas');
        contenedor.style.maxHeight = `${Math.ceil(contenedor.scrollHeight / 2)}px`;
    }
}

function renderizarTodo() {
    el('titulo-estudio').textContent = estado.tituloEstudio;
    renderizarLista('lista-estudio', estado.estudio, filaTexto);
    renderizarLista('lista-interes', estado.interes, filaContador);
    renderizarLista('lista-proyectos', estado.proyectos, filaContador);
    renderizarLista('lista-cp', estado.cp, filaTexto);
    renderizarLista('lista-lp', estado.lp, filaTexto);
    renderizarCompras();
    Pendientes.refrescarHistorial();
}

el('titulo-estudio').addEventListener('blur', () => {
    const titulo = el('titulo-estudio').textContent.trim() || 'Estudio';
    if (titulo === estado.tituloEstudio) {
        el('titulo-estudio').textContent = titulo;
        return;
    }
    estado.tituloEstudio = titulo;
    guardar();
    Pendientes.refrescarHistorial();
});

el('titulo-estudio').addEventListener('keydown', (evento) => {
    if (evento.key === 'Enter') {
        evento.preventDefault();
        el('titulo-estudio').blur();
    }
});

function nuevoItem(texto) {
    return {
        id: Pendientes.generarId(),
        texto,
        borrado: false,
        mes: Pendientes.mesActual(),
    };
}

function manejarFormularioTexto(formId, inputId, lista) {
    el(formId).addEventListener('submit', (evento) => {
        evento.preventDefault();
        const campo = el(inputId);
        const valor = campo.value.trim();
        if (!valor) {
            return;
        }
        lista.push(nuevoItem(valor));
        campo.value = '';
        guardar();
        renderizarTodo();
    });
}

function manejarFormularioContador(formId, inputTextoId, inputNumeroId, lista) {
    el(formId).addEventListener('submit', (evento) => {
        evento.preventDefault();
        const campoTexto = el(inputTextoId);
        const campoNumero = el(inputNumeroId);
        const valor = campoTexto.value.trim();
        if (!valor) {
            return;
        }
        const item = nuevoItem(valor);
        item.numero = Math.max(1, Number(campoNumero.value) || 1);
        lista.push(item);
        campoTexto.value = '';
        campoNumero.value = '';
        guardar();
        renderizarTodo();
    });
}

manejarFormularioTexto('form-estudio', 'nuevo-estudio', estado.estudio);
manejarFormularioTexto('form-cp', 'nuevo-cp', estado.cp);
manejarFormularioTexto('form-lp', 'nuevo-lp', estado.lp);
manejarFormularioContador('form-interes', 'nuevo-interes', 'nuevo-interes-numero', estado.interes);
manejarFormularioContador('form-proyectos', 'nuevo-proyecto', 'nuevo-proyecto-numero', estado.proyectos);

el('form-compras').addEventListener('submit', (evento) => {
    evento.preventDefault();
    const nombre = el('nuevo-compra-nombre').value.trim();
    const precio = el('nuevo-compra-precio').value;
    if (!nombre || precio === '') {
        return;
    }
    estado.compras.push({
        id: Pendientes.generarId(),
        nombre,
        precio: Number(precio),
        borrado: false,
        mes: Pendientes.mesActual(),
    });
    el('nuevo-compra-nombre').value = '';
    el('nuevo-compra-precio').value = '';
    guardar();
    renderizarTodo();
});

Pendientes.montarHistorial();
renderizarTodo();

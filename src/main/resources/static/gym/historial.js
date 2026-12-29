const el = (id) => document.getElementById(id);

function mostrarError(mensaje) {
    const elemento = el('mensaje-error');
    elemento.textContent = mensaje;
    elemento.hidden = false;
}

function limpiarError() {
    const elemento = el('mensaje-error');
    elemento.hidden = true;
    elemento.textContent = '';
}

async function peticion(url, opciones) {
    const respuesta = opciones ? await enviarConToken(url, opciones) : await fetch(url);
    if (!respuesta.ok) {
        let mensaje = 'Ocurrió un error.';
        try {
            const cuerpo = await respuesta.json();
            if (cuerpo && cuerpo.mensaje) {
                mensaje = cuerpo.mensaje;
            }
        } catch (ignorado) {
            // el cuerpo no era JSON, se deja el mensaje genérico
        }
        throw new Error(mensaje);
    }
    if (respuesta.status === 204) {
        return null;
    }
    return respuesta.json();
}

async function cargarHistorial() {
    limpiarError();
    const contenedor = el('historial');
    contenedor.innerHTML = '';
    let entrenamientos;
    try {
        entrenamientos = await peticion('/api/gym/historial');
    } catch (error) {
        mostrarError(error.message);
        return;
    }
    if (entrenamientos.length === 0) {
        contenedor.innerHTML = '<p>No hay entrenamientos registrados todavía.</p>';
        return;
    }
    entrenamientos.forEach((entrenamiento) => {
        contenedor.appendChild(crearBloqueEntrenamiento(entrenamiento));
    });
}

function crearBloqueEntrenamiento(entrenamiento) {
    const bloque = document.createElement('section');

    const titulo = document.createElement('h2');
    titulo.textContent = entrenamiento.fecha;
    bloque.appendChild(titulo);

    const lista = document.createElement('ul');
    entrenamiento.series.forEach((serie) => {
        lista.appendChild(crearFilaSerie(serie));
    });
    bloque.appendChild(lista);
    return bloque;
}

function crearFilaSerie(serie) {
    const fila = document.createElement('li');
    fila.className = 'serie-fila';

    const texto = document.createElement('span');
    texto.textContent = `${serie.ejercicioNombre}: ${serie.peso} lb`;
    fila.appendChild(texto);

    const acciones = document.createElement('span');

    const botonEditar = document.createElement('button');
    botonEditar.type = 'button';
    botonEditar.textContent = 'Editar';
    botonEditar.addEventListener('click', () => mostrarEdicion(fila, serie));
    acciones.appendChild(botonEditar);

    const botonBorrar = document.createElement('button');
    botonBorrar.type = 'button';
    botonBorrar.textContent = 'Borrar';
    botonBorrar.addEventListener('click', () => mostrarConfirmacionBorrado(fila, serie));
    acciones.appendChild(botonBorrar);

    fila.appendChild(acciones);
    return fila;
}

function mostrarEdicion(fila, serie) {
    fila.innerHTML = '';

    const input = document.createElement('input');
    input.type = 'number';
    input.min = '0';
    input.step = '0.5';
    input.value = serie.peso;
    fila.appendChild(input);

    const guardar = document.createElement('button');
    guardar.type = 'button';
    guardar.textContent = 'Guardar';
    guardar.addEventListener('click', async () => {
        limpiarError();
        try {
            await peticion(`/api/gym/series/${serie.id}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ ejercicioId: null, peso: Number(input.value) }),
            });
            await cargarHistorial();
        } catch (error) {
            mostrarError(error.message);
        }
    });
    fila.appendChild(guardar);

    const cancelar = document.createElement('button');
    cancelar.type = 'button';
    cancelar.textContent = 'Cancelar';
    cancelar.addEventListener('click', () => cargarHistorial());
    fila.appendChild(cancelar);
}

function mostrarConfirmacionBorrado(fila, serie) {
    fila.innerHTML = '';

    const aviso = document.createElement('span');
    aviso.className = 'confirmar-borrado';

    const texto = document.createElement('span');
    texto.textContent = '¿Borrar esta serie?';
    aviso.appendChild(texto);

    const si = document.createElement('button');
    si.type = 'button';
    si.textContent = 'Sí, borrar';
    si.addEventListener('click', async () => {
        limpiarError();
        try {
            await peticion(`/api/gym/series/${serie.id}`, { method: 'DELETE' });
            await cargarHistorial();
        } catch (error) {
            mostrarError(error.message);
        }
    });
    aviso.appendChild(si);

    const no = document.createElement('button');
    no.type = 'button';
    no.textContent = 'Cancelar';
    no.addEventListener('click', () => cargarHistorial());
    aviso.appendChild(no);

    fila.appendChild(aviso);
}

cargarHistorial();

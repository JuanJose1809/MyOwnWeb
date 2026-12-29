const estado = {
    grupoMuscularId: null,
    ejercicioId: null,
    entrenamientoId: null,
    fechaEntrenamiento: null,
};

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

function hoyIso() {
    const ahora = new Date();
    const mes = String(ahora.getMonth() + 1).padStart(2, '0');
    const dia = String(ahora.getDate()).padStart(2, '0');
    return `${ahora.getFullYear()}-${mes}-${dia}`;
}

function resaltarBoton(contenedorId, textoElegido) {
    document.querySelectorAll(`#${contenedorId} button`).forEach((boton) => {
        boton.classList.toggle('elegido', boton.textContent === textoElegido);
    });
}

async function cargarGruposMusculares() {
    const grupos = await peticion('/api/gym/grupos-musculares');
    const contenedor = el('grupos-musculares');
    contenedor.innerHTML = '';
    grupos.forEach((grupo) => {
        const boton = document.createElement('button');
        boton.type = 'button';
        boton.textContent = grupo.nombre;
        boton.addEventListener('click', () => elegirGrupoMuscular(grupo));
        contenedor.appendChild(boton);
    });
}

async function elegirGrupoMuscular(grupo) {
    limpiarError();
    estado.grupoMuscularId = grupo.id;
    estado.ejercicioId = null;
    el('seccion-serie').hidden = true;
    resaltarBoton('grupos-musculares', grupo.nombre);
    try {
        await Promise.all([cargarEjercicios(grupo.id), cargarUltimoEntrenamiento(grupo.id)]);
        el('seccion-ejercicio').hidden = false;
    } catch (error) {
        mostrarError(error.message);
    }
}

async function cargarEjercicios(grupoMuscularId) {
    const ejercicios = await peticion(`/api/gym/ejercicios?grupoMuscularId=${grupoMuscularId}`);
    const contenedor = el('ejercicios');
    contenedor.innerHTML = '';
    ejercicios.forEach((ejercicio) => {
        const boton = document.createElement('button');
        boton.type = 'button';
        boton.textContent = ejercicio.nombre;
        boton.addEventListener('click', () => elegirEjercicio(ejercicio));
        contenedor.appendChild(boton);
    });
}

function elegirEjercicio(ejercicio) {
    estado.ejercicioId = ejercicio.id;
    resaltarBoton('ejercicios', ejercicio.nombre);
    el('ejercicio-elegido').textContent = ejercicio.nombre;
    el('seccion-serie').hidden = false;
}

async function cargarUltimoEntrenamiento(grupoMuscularId) {
    const seccion = el('seccion-ultimo-entrenamiento');
    const vacio = el('ultimo-entrenamiento-vacio');
    const lista = el('ultimo-entrenamiento-lista');
    const respuesta = await fetch(`/api/gym/grupos-musculares/${grupoMuscularId}/ultimo-entrenamiento`);
    seccion.hidden = false;
    lista.innerHTML = '';
    if (respuesta.status === 204) {
        vacio.hidden = false;
        return;
    }
    vacio.hidden = true;
    const ultimo = await respuesta.json();
    const fecha = document.createElement('li');
    fecha.innerHTML = `<em>${ultimo.fecha}</em>`;
    lista.appendChild(fecha);
    ultimo.series.forEach((serie) => {
        const item = document.createElement('li');
        item.textContent = `${serie.ejercicio}: ${serie.peso} lb`;
        lista.appendChild(item);
    });
}

async function asegurarEntrenamiento() {
    const fecha = el('fecha').value || hoyIso();
    if (estado.entrenamientoId && estado.fechaEntrenamiento === fecha) {
        return estado.entrenamientoId;
    }
    const entrenamiento = await peticion('/api/gym/entrenamientos', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ fecha }),
    });
    estado.entrenamientoId = entrenamiento.id;
    estado.fechaEntrenamiento = fecha;
    return estado.entrenamientoId;
}

function agregarSerieALaLista(serie) {
    const lista = el('series-registradas');
    const item = document.createElement('li');
    item.textContent = `${serie.ejercicioNombre}: ${serie.peso} lb`;
    lista.appendChild(item);
}

el('form-nuevo-ejercicio').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    limpiarError();
    const campoNombre = el('nombre-nuevo-ejercicio');
    const nombre = campoNombre.value.trim();
    if (!nombre || !estado.grupoMuscularId) {
        return;
    }
    try {
        const ejercicio = await peticion('/api/gym/ejercicios', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ nombre, grupoMuscularId: estado.grupoMuscularId }),
        });
        campoNombre.value = '';
        await cargarEjercicios(estado.grupoMuscularId);
        elegirEjercicio(ejercicio);
    } catch (error) {
        mostrarError(error.message);
    }
});

el('form-serie').addEventListener('submit', async (evento) => {
    evento.preventDefault();
    limpiarError();
    const campoPeso = el('peso');
    const peso = campoPeso.value;
    if (!estado.ejercicioId || peso === '') {
        return;
    }
    try {
        const entrenamientoId = await asegurarEntrenamiento();
        const serie = await peticion(`/api/gym/entrenamientos/${entrenamientoId}/series`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ejercicioId: estado.ejercicioId, peso: Number(peso) }),
        });
        agregarSerieALaLista(serie);
        campoPeso.value = '';
    } catch (error) {
        mostrarError(error.message);
    }
});

el('fecha').value = hoyIso();
el('fecha').max = hoyIso();
el('fecha').addEventListener('change', () => {
    estado.entrenamientoId = null;
    estado.fechaEntrenamiento = null;
});

cargarGruposMusculares().catch((error) => mostrarError(error.message));

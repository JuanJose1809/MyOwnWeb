# Visión de la página

Página personal para registrar gym, hábitos, pendientes y finanzas. También es el portafolio de JuanJo. Se usa sobre todo en el PC al final del día; durante el día se registra por WhatsApp.

## Usuarios
- Uso principal: una persona. Máximo pensado: unas 5.
- Cada persona entra con su cuenta y ve solo sus datos. Cada registro guarda de qué usuario es.
- Un reclutador ve el portafolio y una demo con datos inventados. Nunca datos reales.

## Módulos, en orden de construcción

### 1. Gym
- Se elige el grupo muscular (por ejemplo pierna, pecho, espalda), el ejercicio y se anota el peso de cada serie, en libras.
- El ejercicio se escoge de una lista o se crea uno nuevo.
- Al registrar se muestra lo hecho la última vez que se entrenó ese grupo muscular.
- Todo queda en el historial y se puede corregir o borrar.
- No se lleva conteo de asistencias en este módulo.

### 2. Login, demo y publicación
- Parte pública: portafolio y demo. Parte privada: todo lo demás.

### 3. WhatsApp
- Bot de menú: se responde con números y el bot pregunta el siguiente dato. Sin IA.
- El bot solo responde; no escribe primero.
- Solo acepta números registrados.

### 4. Hábitos
- Vista por mes: una fila por hábito, una columna por día, total y meta del mes.
- También hábitos semanales y mensuales, y notas del mes.

### 5. Pendientes
Un solo apartado con dos vistas: calendario (con fecha) y listas (sin fecha).

Listas:
- Compras y pagos programados, con precio estimado
- Proyectos
- Estudios: principales (con prioridad) y temas cortos (se completan con 3 videos)
- Corto plazo
- Largo plazo

Reglas:
- Al completar algo se tacha con una animación y no desaparece. Guarda el mes y el año.
- Lo no completado pasa al mes siguiente.
- Hay un historial de lo realizado por mes.
- Un botón permite modificar o eliminar.
- Algunos pendientes tienen avance parcial, por ejemplo 1 de 2.

### 6. Finanzas
- Dinero disponible, deudas y compras.
- A una deuda se le puede restar o sumar.

## Por decidir
- Repeticiones por serie en gym
- Significado de cada marca en la cuadrícula de hábitos
- Si completar una compra crea el gasto en finanzas

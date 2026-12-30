# Visión de la página

Página personal para registrar gym, hábitos, pendientes y finanzas. También es el portafolio de JuanJo. Se usa sobre todo en el PC al final del día; durante el día se registra por Telegram.

## Usuarios
- Uso principal: una persona. Máximo pensado: unas 5.
- Cada persona entra con su cuenta y ve solo sus datos. Cada registro guarda de qué usuario es.
- Un reclutador ve el portafolio y una demo con datos inventados. Nunca datos reales.

## Apartados generales
- Inicio: lo de hoy. Hábitos por marcar, próximos pagos y pendientes cercanos. Se construye a medida que existan los módulos.
- Portafolio: parte pública, toda de JuanJo, con su perfil, proyectos y contacto. Datos en `docs/PERFIL.md`.
- Respaldo: el usuario descarga todos sus datos.

## Módulos, en orden de construcción

### 1. Gym
- Se elige el grupo muscular (por ejemplo pierna, pecho, espalda), el ejercicio y se anota el peso de cada serie, en libras.
- El ejercicio se escoge de una lista o se crea uno nuevo.
- Al registrar se muestra lo hecho la última vez que se entrenó ese grupo muscular.
- Todo queda en el historial y se puede corregir o borrar.
- No se lleva conteo de asistencias en este módulo.

### 2. Login, portafolio, demo y publicación
- Parte pública: portafolio y demo. Parte privada: todo lo demás.
- Al iniciar sesión, cada usuario ve solo sus datos.
- Base de datos de producción en Neon y aplicación en Render. En desarrollo, PostgreSQL local en Docker.

### 3. Bot de Telegram (antes, WhatsApp)
- Cubre gym, pendientes, hábitos y finanzas.
- Bot de menú: se responde con números y el bot pregunta el siguiente dato. Sin IA, para no pagar.
- Ejemplo: hola → 1. Gym → 2. Pecho → muestra la última vez → 1. Press banca → "135 135 140" → guardado.
- En gym, todas las series de un ejercicio se envían en un solo mensaje, para gastar menos mensajes.
- El bot solo responde; no escribe primero.
- Solo acepta personas registradas.

### 4. Hábitos
- Basado en el habit tracker de papel de JuanJo.
- Vista por mes: una fila por hábito, una columna por día, total y meta del mes.
- Cada casilla tiene tres estados y se cambian con clic: vacío (sin registrar), ✓ (cumplido) y ✗ (no cumplido). Solo los ✓ suman al total.
- También hábitos semanales y mensuales, y notas del mes.

### 5. Pendientes
Basado en el cuaderno de JuanJo. Un solo apartado con dos vistas: calendario (con fecha) y listas (sin fecha).

Listas:
- Compras y pagos programados, con precio estimado
- Proyectos
- Estudios: principales en orden de prioridad (semestre, libro pendiente, chino) y temas cortos (se completan con 3 videos)
- Corto plazo
- Largo plazo

Reglas:
- Al completar algo se tacha con una animación y no desaparece. Guarda el mes y el año en que se completó.
- Lo no completado pasa al mes siguiente.
- Hay un historial de lo realizado por mes.
- Un botón permite modificar o eliminar. En compras y pagos se puede ajustar el valor.
- Algunos pendientes tienen avance parcial, por ejemplo 1 de 2.

### 6. Finanzas
- Dinero disponible, deudas y compras.
- A una deuda se le puede restar o sumar.
- Tres apartados: Situación actual (el principal, con el resumen), Movimientos (el del medio, con los fondos y su historial) y Crear (el secundario).
- Cuatro tipos de fondo, cada uno se crea en una ventana emergente pidiendo nombre y cantidad: Cuenta, Ahorro, Gastos (la cantidad son los gastos acumulados, por ejemplo una tarjeta de crédito) e Inversiones.
- Un movimiento lleva fecha, concepto, monto y si el dinero entra o sale; actualiza el saldo del fondo y queda guardado agrupado por mes.
- Situación actual muestra dos cifras: Cálculo actual (fondos menos gastos) y Cálculo total (lo anterior más lo que está por cobrar).
- Deudas a cobrar: se crean con fecha, cantidad y los nombres de las personas. Hay una opción para incluirse uno mismo en el reparto: si se incluye, la cuenta se divide entre todos pero solo se cobra la parte de los demás; la propia queda como gasto de uno. Se manejan desde Situación actual.

## Por decidir
- Si completar una compra crea el gasto en finanzas

# Especificación: finanzas

## Estado
Funciona y guarda en PostgreSQL, por usuario. Las reglas y las cuentas viven en `FinanzasService`; la página solo las muestra.

## Objetivo
Que JuanJo arme a mano su vida financiera: dónde está repartido el dinero, cuánto debe y cuánto le deben, con el detalle de los movimientos de cada fondo.

## Datos
- Fondo: tipo, nombre, cantidad con la que se creó y sus movimientos. Hay cuatro tipos: Cuenta, Ahorro, Gastos e Inversiones.
- Movimiento: fecha, concepto, monto y si el dinero entra o sale.
- Deuda a cobrar: fecha, cantidad total, si JuanJo se incluye en el reparto, y las personas a las que se les cobra.
- Persona de una deuda: nombre y si ya pagó.

Relaciones: un Fondo tiene muchos Movimientos. Una Deuda tiene muchas Personas. El saldo de un fondo sale de la cantidad inicial más lo que entró menos lo que salió.

## Reglas decididas por JuanJo
1. Hay tres apartados: Situación actual (el principal), Movimientos (el del medio) y Crear (el secundario).
2. Situación actual es el resumen: refleja toda la información y es donde se validan cosas a futuro, como las deudas a cobrar.
3. Movimientos muestra las cuentas creadas, cómo está repartido el dinero y las deudas acumuladas.
4. En cada fondo se pueden hacer movimientos, que quedan guardados y separados por meses.
5. Crear sirve para dar de alta los fondos, y existe para que los otros dos apartados se vean mejor.
6. Cada fondo se crea en una ventana emergente que pide su información.
7. Hay cuatro tipos de fondo: Cuenta, Ahorro, Gastos e Inversiones.
8. Crear un fondo de cuenta pide el nombre de la cuenta y la cantidad de dinero que tiene.
9. Crear un fondo de gastos pide el nombre (por ejemplo una tarjeta de crédito) y la cantidad de gastos acumulados.
10. Crear un fondo de inversiones pide el nombre y la cantidad.
11. Crear una deuda a cobrar pide fecha, cantidad y a quiénes se les va a cobrar, por nombre.
12. Las deudas a cobrar solo se ven en Situación actual, en un apartado de manejar deudas.
13. Un movimiento lleva fecha, concepto, monto y si el dinero entra o sale, y actualiza el saldo del fondo.
14. Al crear una deuda hay una opción para incluirse uno mismo en el reparto.
15. Si JuanJo se incluye, la cuenta se divide entre todos los participantes, él incluido, pero solo se cobra la parte de los demás. Su propia parte queda como gasto suyo.
16. Situación actual muestra dos cifras: Cálculo actual y Cálculo total.
17. Un botón oculta los montos, para mostrar la pantalla sin revelar el dinero, y los vuelve a mostrar.
18. Se pueden importar los movimientos desde un extracto del banco, revisándolos antes de guardarlos. Falta programarlo: ver "Importar extractos".

## Propuesto por Claude, falta tu aprobación
- Cálculo actual = Cuenta + Ahorro + Inversiones − Gastos acumulados. Las deudas por cobrar quedan fuera.
- Cálculo total = Cálculo actual + lo que falta por cobrar de las deudas.
- Los fondos de Gastos restan del disponible, porque son plata que se debe.
- Dentro de un fondo de Gastos, un movimiento que entra aumenta lo acumulado y uno que sale lo abona.
- Se puede marcar quién ya pagó su parte de una deuda; al marcarlo, deja de contar en lo que falta por cobrar.
- Marcar a alguien como pagado **no** mueve plata a ningún fondo: solo lo saca de lo que falta por cobrar.
- La parte propia de una deuda compartida **no** se resta de ningún fondo de gastos: solo se muestra como información.
- Situación actual incluye un resumen por tipo, con cada fondo y su total.
- Los fondos y las deudas se pueden eliminar; la X aparece al pasar el cursor por encima.
- Ocultar montos tapa todas las cifras de Finanzas con `$ ••••••`, siempre del mismo largo, y quita el rojo de los totales negativos. Los nombres, los conceptos, las fechas y si algo entró o salió se siguen viendo.
- La elección se recuerda en el navegador: si quedaron ocultos, siguen ocultos al volver a entrar.
- Ocultar es solo visual: protege de quien mira la pantalla, no de quien use la sesión abierta. Lo que se escribe en una ventana para crear algo sí se ve.

## Importar extractos (propuesta, falta tu aprobación)
Pasos:
1. En un fondo se pulsa "Importar" y se elige el archivo del banco.
2. El servidor lo lee y devuelve la lista. En este paso no guarda nada.
3. Se revisa: cada movimiento muestra fecha, concepto, monto y si entra o sale, con una casilla para incluirlo. El concepto se puede corregir.
4. Las filas que no se pudieron leer se muestran aparte con su número de línea. Nunca se omiten en silencio.
5. Antes de guardar se ve el saldo actual y cómo quedaría.
6. Al guardar entran todos los marcados o ninguno.

Repetidos:
- Se compara contra los movimientos del mismo fondo: igual fecha, monto y dirección es "Repetido" y sale desmarcado. El concepto no cuenta, porque el banco lo escribe distinto a como se anota a mano.
- Se comparan por cantidad: si el archivo trae dos pasajes iguales el mismo día y el fondo ya tiene uno, uno sale repetido y el otro nuevo.
- Igual monto y dirección con uno o dos días de diferencia es "Parecido": sale marcado y con aviso, porque el banco puede registrar la compra después.
- JuanJo siempre puede marcar o desmarcar. La página avisa, no decide.

Privacidad y límites:
- El archivo se lee en memoria y no se guarda. Tampoco se copian a la base ni a los registros el número de cuenta ni otras columnas.
- Máximo 1 MB y 1.000 movimientos por archivo. Primero CSV; PDF no, porque leerlo mal cambia cifras sin que se note.
- En un fondo de Gastos se invierte: una compra con la tarjeta aumenta lo acumulado y un pago lo abona.
- Los ejemplos y los tests usan solo datos inventados.
- No necesita cambiar las tablas.

Por decidir:
- El saldo inicial de un fondo ya incluye lo que pasó antes de crearlo. Importar movimientos anteriores los contaría dos veces. Propuesta: al importar se escribe el saldo que muestra el banco y la página ajusta la cantidad inicial para que cuadre.
- De qué banco es el archivo y qué columnas trae.

## Preguntas abiertas
- Cuando alguien paga su parte, ¿esa plata debería entrar a algún fondo? ¿A cuál, o habría que elegirlo en el momento?
- Tu parte de una deuda compartida, ¿debería sumarse automáticamente a algún fondo de Gastos? Dijiste "se deja el gasto acumulado", pero no quedó claro en cuál.
- ¿Se puede editar un fondo ya creado, cambiarle el nombre o corregirle la cantidad inicial?
- ¿Las deudas que ya se cobraron completas deberían desaparecer de Situación actual o quedar en algún historial?
- Sigue pendiente lo que ya está en VISION.md: si completar una compra de Pendientes crea el gasto en Finanzas.

## Endpoints
Todos usan el usuario de la sesión.
- `GET /api/finanzas`: Cálculo actual, Cálculo total, los fondos con su saldo y sus movimientos, y las deudas con sus cuentas ya hechas.
- `POST /api/finanzas/fondos`: `{ tipo, nombre, cantidad }`, con tipo `CUENTA`, `AHORRO`, `GASTOS` o `INVERSIONES`.
- `DELETE /api/finanzas/fondos/{id}`: elimina el fondo y sus movimientos.
- `POST /api/finanzas/fondos/{id}/movimientos`: `{ fecha, concepto, monto, direccion }`, con dirección `ENTRA` o `SALE`.
- `DELETE /api/finanzas/movimientos/{id}`.
- `POST /api/finanzas/deudas`: `{ fecha, montoTotal, meIncluyo, personas }`, con los nombres de a quienes se les cobra.
- `DELETE /api/finanzas/deudas/{id}`.
- `PUT /api/finanzas/personas/{id}/pagado` marca que pagó y `DELETE` en la misma ruta lo desmarca.

## Errores
- No existe o es de otra cuenta → 404, por ejemplo "Fondo no encontrado."
- Falta el nombre, la cantidad, la fecha o las personas, o un texto pasa de 500 caracteres (límite técnico) → 400 con el motivo.
- Monto de un movimiento o de una deuda en 0 o negativo → 400. La cantidad de un fondo sí puede ser negativa, por ejemplo una cuenta sobregirada.

## Casos de prueba
1. Dados fondos de 1.200.000 en cuenta, 800.000 en ahorro y 2.000.000 en inversiones, más 450.000 de gastos acumulados, cuando se mira Situación actual, entonces el Cálculo actual muestra 3.550.000.
2. Dado un fondo de cuenta con 1.200.000, cuando se registra un movimiento de entrada de 500.000 y otro de salida de 200.000, entonces el saldo queda en 1.500.000 y los movimientos aparecen agrupados por su mes.
3. Dada una deuda de 120.000 con tres personas e incluyéndose JuanJo, cuando se mira la deuda, entonces cada parte es de 30.000, lo que falta por cobrar es 90.000 y la parte de JuanJo de 30.000 se muestra aparte como gasto suyo.
4. Dada esa deuda, cuando se marca que una persona pagó, entonces falta por cobrar 60.000 y ningún fondo cambia.
5. Dado un fondo de Ana, cuando Beto intenta verlo, moverlo o eliminarlo, entonces recibe 404 y nada cambia.
6. Dados fondos y deudas con montos, cuando se pulsa "Ocultar montos", entonces no queda ninguna cifra de dinero visible en Situación actual ni en Movimientos; al recargar siguen ocultas y al pulsar "Mostrar montos" vuelven.

# Especificación: finanzas

## Estado
Funciona y guarda en PostgreSQL, por usuario. Las reglas y las cuentas viven en `FinanzasService`; la página solo las muestra.

## Objetivo
Que JuanJo arme a mano su vida financiera: dónde está repartido el dinero, cuánto debe y cuánto le deben, con el detalle de los movimientos de cada fondo.

## Datos
- Fondo: tipo, nombre, cantidad con la que se creó y sus movimientos. Hay cuatro tipos: Cuenta, Ahorro, Gastos e Inversiones.
- Movimiento: fecha, concepto, monto y si el dinero entra o sale.
- Deuda a cobrar: fecha, fecha estimada de pago, cantidad total, si JuanJo se incluye en el reparto, y las personas a las que se les cobra.
- Persona de una deuda: nombre, si ya pagó y sus aumentos y abonos.
- Aumento o abono: fecha, concepto y monto.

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
18. Se pueden importar los movimientos desde un extracto del banco, revisándolos antes de guardarlos. Ver "Importar extractos".
19. A una deuda se le puede sumar o restar (también está en `docs/VISION.md`).
20. Cada aumento o abono lleva un concepto y queda guardado.
21. Una deuda puede llevar la fecha estimada de pago.
22. Las deudas, los aumentos y los abonos se pueden editar.

## Propuesto por Claude, falta tu aprobación
- Cálculo actual = Cuenta + Ahorro + Inversiones − Gastos acumulados. Las deudas por cobrar quedan fuera.
- Cálculo total = Cálculo actual + lo que falta por cobrar de las deudas.
- Los fondos de Gastos restan del disponible, porque son plata que se debe.
- Dentro de un fondo de Gastos, un movimiento que entra aumenta lo acumulado y uno que sale lo abona.
- Se puede marcar quién ya pagó su parte de una deuda; al marcarlo, deja de contar en lo que falta por cobrar.
- Marcar a alguien como pagado **no** mueve plata a ningún fondo: solo lo saca de lo que falta por cobrar.
- Sumar y restar se hace por persona: sumar es que debe más y restar es que abonó una parte. Cambia lo que falta por cobrar y el Cálculo total, y **no** mueve plata a ningún fondo. La cantidad total de la deuda y la parte del reparto quedan como se crearon; si la persona ya no debe esa parte, se muestra al lado como "inicial".
- No se puede restar más de lo que la persona debe. Si al restar queda en cero (o en menos de un peso, que la página no muestra), se marca como pagada.
- A quien ya pagó no se le suma ni se le resta; primero se le quita la marca.
- El concepto es opcional: sin él se llama "Aumento" o "Abono". La fecha del movimiento empieza en hoy y se puede cambiar.
- La fecha estimada de pago es una por deuda, no por persona. Es opcional, solo informa y también se puede cambiar al sumar o restar.
- De un aumento o abono se editan la fecha, el concepto y el monto, y se puede eliminar. No se cambia de aumento a abono.
- De una deuda se editan las dos fechas, la cantidad total, los nombres y si JuanJo se incluye. No se agregan ni se quitan personas. Cambiar la cantidad cambia la parte de cada uno; sus aumentos y abonos quedan igual.
- Ningún cambio puede dejar a alguien debiendo menos de cero. Si quien estaba saldado vuelve a deber, se le quita la marca de pagado; si la marca se puso a mano, se queda.
- Lo sumado y restado antes de guardar cada movimiento quedó como uno solo, "Ajuste anterior", con la fecha de la actualización.
- Con los montos ocultos, la ventana de editar sí muestra la cantidad que se va a cambiar.
- La parte propia de una deuda compartida **no** se resta de ningún fondo de gastos: solo se muestra como información.
- Situación actual incluye un resumen por tipo, con cada fondo y su total.
- Los fondos y las deudas se pueden eliminar; la X aparece al pasar el cursor por encima.
- Ocultar montos tapa todas las cifras de Finanzas con `$ ••••••`, siempre del mismo largo, y quita el rojo de los totales negativos. También tapa el resumen por tipo de Inicio. Los nombres, los conceptos, las fechas y si algo entró o salió se siguen viendo.
- La elección se recuerda en el navegador: si quedaron ocultos, siguen ocultos al volver a entrar.
- Ocultar es solo visual: protege de quien mira la pantalla, no de quien use la sesión abierta. Lo que se escribe en una ventana para crear algo sí se ve.

## Importar extractos (programado, falta que apruebes los detalles)
Pasos:
1. En un fondo se pulsa "Importar" y se elige un archivo CSV.
2. Se dice qué columna es la fecha, cuál la descripción y cuál el valor, y si los valores sin signo menos entran o salen. La página propone las columnas cuando reconoce sus títulos.
3. Se revisa: cada movimiento muestra fecha, descripción, monto, si entra o sale y su estado, con una casilla para incluirlo. Se pueden corregir la descripción y el tipo.
4. Las líneas que no se pudieron leer se listan aparte con su número y el motivo. Nunca se omiten en silencio.
5. Se escribe el saldo que muestra hoy el banco. Antes de guardar, la página dice cuánto cambiaría la cantidad inicial.
6. Al guardar entran todos los marcados o ninguno.

Repetidos:
- Se compara contra los movimientos del mismo fondo: igual fecha, monto y dirección es "Repetido" y sale desmarcado. La descripción no cuenta, porque el banco la escribe distinto a como se anota a mano.
- Cada movimiento del fondo empareja con uno solo del archivo: si el archivo trae dos pasajes iguales el mismo día y el fondo tiene uno, uno sale repetido y el otro nuevo.
- Igual monto y dirección con uno o dos días de diferencia es "Parecido": sale marcado y con aviso, porque el banco puede registrar la compra después.
- La página avisa, no decide: siempre se puede marcar o desmarcar.

Saldo:
- La cantidad con que se creó el fondo ya podía incluir movimientos anteriores, y sumarlos los contaría dos veces. Por eso, al guardar, la cantidad inicial se ajusta para que el saldo del fondo sea el del banco.

Lectura:
- Fechas con el año primero o el día primero, nunca el mes primero. Si la fecha no trae el año, la línea no se importa.
- Valores con punto o coma para los miles y los decimales: `1.234,56`, `1,234.56`, `-50.000`, `(50.000)`. Si no es claro cuánto es, la línea no se importa.
- Máximo 1 MB y 1.000 movimientos por archivo.

Privacidad:
- El archivo se lee en memoria y no se guarda. A la base solo llegan fecha, descripción, monto y tipo de los movimientos marcados.
- Los ejemplos y los tests usan solo datos inventados.

Bancolombia (consultado el 29 de diciembre de 2026):
- La Sucursal Virtual Personas descarga los extractos en XLS o en PDF, desde Documentos > Extractos. No menciona CSV: https://www.bancolombia.com/centro-de-ayuda/preguntas-frecuentes/descargar-extractos-bancolombia-sucursal-virtual
- Mientras tanto, el XLS se abre en LibreOffice o Excel y se guarda como CSV.
- El banco no publica qué columnas trae el XLS ni cómo escribe las fechas. Según un tercero, en el PDF las fechas van sin año: https://extractpro.app/co/blog/convertir-extracto-bancolombia-excel

Por decidir, cuando se conozcan los títulos de las columnas y la forma de la fecha en el XLS:
- Si se lee el XLS directamente, sin convertirlo.
- De dónde se toma el año si las fechas no lo traen.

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
- `POST /api/finanzas/importacion/columnas`: `{ contenido }`, el texto del CSV. Devuelve sus columnas con un ejemplo. No guarda nada.
- `POST /api/finanzas/fondos/{id}/importacion/revision`: `{ contenido, columnas: { fecha, concepto, valor, positivoEntra } }`, con la posición de cada columna desde 0. Devuelve los movimientos con su estado y las líneas que no se leyeron. No guarda nada.
- `POST /api/finanzas/fondos/{id}/importacion`: `{ movimientos, saldoBanco }`. Guarda los movimientos y ajusta la cantidad inicial.
- `POST /api/finanzas/deudas`: `{ fecha, montoTotal, meIncluyo, fechaPago, personas }`, con los nombres de a quienes se les cobra.
- `PUT /api/finanzas/deudas/{id}`: `{ fecha, montoTotal, meIncluyo, fechaPago, personas: [{ id, nombre }] }`.
- `DELETE /api/finanzas/deudas/{id}`.
- `PUT /api/finanzas/personas/{id}/pagado` marca que pagó y `DELETE` en la misma ruta lo desmarca.
- `POST /api/finanzas/personas/{id}/ajustes`: `{ operacion, monto, fecha, concepto, fechaPago }`, con operación `SUMAR` o `RESTAR`. `fechaPago` queda en la deuda, y `null` la quita. Devuelve la deuda; en cada persona, `debe` es su parte con los ajustes.
- `PUT /api/finanzas/ajustes/{id}`: `{ monto, fecha, concepto }`, y `DELETE` en la misma ruta lo elimina. Los dos devuelven la deuda.

## Errores
- No existe o es de otra cuenta → 404, por ejemplo "Fondo no encontrado."
- Falta el nombre, la cantidad, la fecha o las personas, o un texto pasa de 500 caracteres (límite técnico) → 400 con el motivo.
- Restar más de lo que debe la persona, o ajustar a quien ya pagó → 400.
- Monto de un movimiento, de un ajuste o de una deuda en 0 o negativo → 400. La cantidad de un fondo sí puede ser negativa, por ejemplo una cuenta sobregirada.

## Casos de prueba
1. Dados fondos de 1.200.000 en cuenta, 800.000 en ahorro y 2.000.000 en inversiones, más 450.000 de gastos acumulados, cuando se mira Situación actual, entonces el Cálculo actual muestra 3.550.000.
2. Dado un fondo de cuenta con 1.200.000, cuando se registra un movimiento de entrada de 500.000 y otro de salida de 200.000, entonces el saldo queda en 1.500.000 y los movimientos aparecen agrupados por su mes.
3. Dada una deuda de 120.000 con tres personas e incluyéndose JuanJo, cuando se mira la deuda, entonces cada parte es de 30.000, lo que falta por cobrar es 90.000 y la parte de JuanJo de 30.000 se muestra aparte como gasto suyo.
4. Dada esa deuda, cuando se marca que una persona pagó, entonces falta por cobrar 60.000 y ningún fondo cambia.
5. Dado un fondo de Ana, cuando Beto intenta verlo, moverlo o eliminarlo, entonces recibe 404 y nada cambia.
6. Dados fondos y deudas con montos, cuando se pulsa "Ocultar montos", entonces no queda ninguna cifra de dinero visible en Situación actual ni en Movimientos; al recargar siguen ocultas y al pulsar "Mostrar montos" vuelven.
7. Dado un fondo con un pasaje de 3.000 el 1 de diciembre, cuando se revisa un extracto con dos pasajes de 3.000 ese día, entonces uno sale repetido y el otro nuevo, y todavía no se guarda nada.
8. Dado un fondo de 700.000 con una salida de 100.000, cuando se importan una entrada de 500.000 anterior y una salida de 3.000 y se escribe 597.000 como saldo del banco, entonces el saldo queda en 597.000.
9. Dado un extracto con líneas de fecha o valor ilegibles, cuando se revisa, entonces cada una aparece con su número y el motivo.
10. Dado un movimiento inválido entre varios, cuando se guarda, entonces no entra ninguno.
11. Dado un fondo de Ana, cuando Beto intenta importar en él, entonces recibe 404. La cuenta demo recibe 403.
12. Dada una deuda de 120.000 con tres personas e incluyéndose JuanJo, cuando a una se le restan 10.000 y a otra se le suman 5.000, entonces deben 20.000 y 35.000, falta por cobrar 85.000 y ningún fondo cambia.
13. Dada una persona que debe 30.000, cuando se le restan 30.000, entonces queda pagada; si se intenta restar 30.001, se rechaza y nada cambia.
14. Dada una persona que debe 30.000, cuando se le suma 20.000 con concepto "Mercado" y se le restan 10.000, entonces los dos quedan en la lista; al editar el abono a 15.000 debe 35.000, y al eliminarlo debe 50.000.
15. Dada una persona saldada con un abono, cuando el abono se edita a un monto menor o se elimina, entonces vuelve a deber y deja de estar pagada.
16. Dada una deuda, cuando se editan sus fechas, su cantidad y un nombre, entonces se recalcula lo que falta por cobrar; si la cantidad dejara a alguien debiendo menos de cero, se rechaza y nada cambia.
17. Dada una deuda con un total ya sumado o restado antes de la V17, cuando se actualiza la base, entonces cada persona debe lo mismo.

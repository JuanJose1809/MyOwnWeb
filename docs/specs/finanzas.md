# Especificación: finanzas

## Estado
Hoy es una maqueta: todo se guarda en el navegador (localStorage), no en la base de datos ni por usuario. Por eso no hay endpoints todavía. Las reglas de abajo son las que ya funcionan en la maqueta.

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

## Preguntas abiertas
- Cuando alguien paga su parte, ¿esa plata debería entrar a algún fondo? ¿A cuál, o habría que elegirlo en el momento?
- Tu parte de una deuda compartida, ¿debería sumarse automáticamente a algún fondo de Gastos? Dijiste "se deja el gasto acumulado", pero no quedó claro en cuál.
- ¿Se puede editar un fondo ya creado, cambiarle el nombre o corregirle la cantidad inicial?
- ¿Las deudas que ya se cobraron completas deberían desaparecer de Situación actual o quedar en algún historial?
- Sigue pendiente lo que ya está en VISION.md: si completar una compra de Pendientes crea el gasto en Finanzas.
- ¿Los datos deben pasar a la base de datos y quedar por usuario? Hoy viven en el navegador: si limpias la caché se pierden, no se ven desde el celular, y alguien que entre con la cuenta demo en el mismo navegador vería tus datos reales.

## Endpoints
Ninguno todavía: la maqueta guarda en el navegador. Cuando pase al servidor hay que definirlos, siguiendo la regla de CLAUDE.md de que toda consulta filtra por el usuario de la sesión y nunca se acepta el id del usuario desde el navegador.

## Errores
Sin backend no hay respuestas de error. En la maqueta, la ventana de crear avisa dentro de ella misma si falta el nombre, la cantidad o las personas a cobrar.

## Casos de prueba
1. Dados fondos de 1.200.000 en cuenta, 800.000 en ahorro y 2.000.000 en inversiones, más 450.000 de gastos acumulados, cuando se mira Situación actual, entonces el Cálculo actual muestra 3.550.000.
2. Dado un fondo de cuenta con 1.200.000, cuando se registra un movimiento de entrada de 500.000 y otro de salida de 200.000, entonces el saldo queda en 1.500.000 y los movimientos aparecen agrupados por su mes.
3. Dada una deuda de 120.000 con tres personas e incluyéndose JuanJo, cuando se mira la deuda, entonces cada parte es de 30.000, lo que falta por cobrar es 90.000 y la parte de JuanJo de 30.000 se muestra aparte como gasto suyo.

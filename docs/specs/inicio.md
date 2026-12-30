# Especificación: inicio

## Estado
Funciona. Solo lee lo que ya guardan Hábitos, Pendientes y Finanzas: no tiene tablas propias. Las reglas viven en `InicioService`; la página solo las muestra.

## Objetivo
Que JuanJo vea en una sola pantalla lo de hoy, sin entrar a cada módulo: qué hábitos le faltan por marcar, qué pendientes están cerca, qué pagos tiene por hacer y qué hay en corto plazo.

## Datos
Ninguno nuevo. Marcar o tachar desde Inicio usa los mismos endpoints de cada módulo, así que se ve igual en los dos lados.

## Reglas decididas por JuanJo
1. Inicio muestra lo de hoy: hábitos por marcar, próximos pagos y pendientes cercanos (`VISION.md`).
2. Cada cuenta ve solo lo suyo. La demo ve datos inventados y no puede cambiar nada (`login.md`, reglas 2 y 14).
3. Al iniciar sesión se abre Inicio (`login.md`, regla 18).
4. "Hoy" es el día en Colombia, sin importar dónde corra el servidor.
11. Debajo de Próximos pagos sale un cuadro con los Pendientes CP. (Pedida el 30 de diciembre de 2026.)
13. Inicio muestra también el "Resumen por tipo" de Finanzas: Cuenta, Ahorro, Gastos e Inversiones, cada uno con sus fondos y su total. (Pedida el 30 de diciembre de 2026.)

## Propuesto por Claude, falta tu aprobación
5. **Cercano** es de hoy a 7 días, los dos incluidos. El orden es el del calendario: por fecha y, en cada día, por urgencia.
6. Un pendiente con fecha pasada que no se ha tachado sale arriba, como **Atrasado**. No se le cambia la fecha. (En `pendientes.md` sigue abierta la pregunta de qué hacer con ellos; aquí solo se avisa.)
7. **Hábitos por marcar** son los diarios que tienen vacía la casilla de hoy. Un ✗ cuenta como marcado. Los semanales y mensuales no salen, porque falta decidir qué semana le toca a cada casilla.
8. **Próximos pagos** son las líneas de Compras y Deudas sin tachar, en el orden en que se agregaron, con la suma de sus precios. No llevan fecha, porque esa lista no la pide.
9. Un hábito se marca desde Inicio con el mismo círculo de Hábitos (vacío, ✓, ✗), y un pendiente o un pago se tacha con el mismo ✓. Lo marcado se queda a la vista hasta volver a abrir la página, para poder corregir un clic equivocado.
10. Si el mes todavía no tiene hoja de hábitos, Inicio la abre igual que la página de Hábitos, copiando el mes anterior. En la demo solo se ve.
12. En ese cuadro salen los que no están tachados, en el orden en que se agregaron, y se tachan igual que un pago (regla 9).
14. El resumen va arriba, a todo el ancho, y solo se mira: para cambiar algo se entra a Finanzas.
15. Si los montos están ocultos en Finanzas, en el resumen también (`finanzas.md`, regla 17). Los precios de Próximos pagos se siguen viendo.

## Preguntas abiertas
- ¿Compras y Deudas debería pedir una fecha, para que los próximos pagos salgan por orden de vencimiento?

## Endpoint
- `GET /api/inicio`: usa el usuario de la sesión. Devuelve `hoy`; `habitos` (`mes`, `casilla`, `guardada`, `totalDiarios` y `porMarcar`); `atrasados` y `cercanos` (`id`, `fecha`, `concepto`, `urgencia`); `pagos` (`total` y `lista`, con `id`, `texto` y `precio`); `cortoPlazo` (`id` y `texto`); y `fondos` (`tipo`, `nombre` y `saldo`). No cambia nada.

## Errores
- Sin sesión → 401, y la página manda al login.

## Casos de prueba
1. Dado que hoy es 29 de diciembre, cuando hay pendientes para el 29 de diciembre, el 5 de enero y el 6 de enero, entonces salen los dos primeros y el tercero no.
2. Dado un pendiente de ayer sin tachar y otro de ayer tachado, cuando se abre Inicio, entonces solo el primero sale como atrasado.
3. Dados tres hábitos diarios, uno en ✓ hoy, otro en ✗ hoy y otro vacío, cuando se abre Inicio, entonces solo sale el vacío. Un ✓ de ayer no cuenta para hoy.
4. Dado un hábito semanal sin marcar, cuando se abre Inicio, entonces no sale.
5. Dadas compras de 85.000 y 140.000 sin tachar y otra tachada, cuando se abre Inicio, entonces salen dos y el total es 225.000.
6. Dado que en UTC ya es 1 de enero pero en Colombia es 31 de diciembre, cuando se abre Inicio, entonces hoy es 31 de diciembre.
7. Dado un mes sin hoja de hábitos, cuando se abre Inicio, entonces se ven los hábitos del mes anterior y leer no crea la hoja.
8. Dados datos de Ana, cuando Beto abre Inicio, entonces no ve ninguno.
9. Dada la demo, cuando se abre Inicio, entonces hay algo en cada cuadro y cualquier cambio se rechaza.
10. Dados dos pendientes en CP, uno tachado, y otro en LP, cuando se abre Inicio, entonces en Pendientes CP solo sale el de CP sin tachar.
11. Dada una cuenta de 1.000.000 con una salida de 200.000, cuando se abre Inicio, entonces el resumen la muestra con 800.000.
12. Dados los montos ocultos en Finanzas, cuando se abre Inicio, entonces el resumen no muestra ninguna cifra; al mostrarlos en Finanzas, vuelven.

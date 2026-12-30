# Especificación: pendientes

## Estado
Funciona y guarda en PostgreSQL, por usuario. Las reglas viven en `PendienteService` y `CalendarioService`; la página solo las muestra.

## Objetivo
JuanJo lleva sus pendientes en un solo apartado con dos vistas: una con fecha (calendario) y otra sin fecha (listas). Reemplaza el cuaderno de papel.

## Datos
- Pendiente sin fecha: texto, si está borrado y el mes en que se registró. Vive en una de cinco listas: Estudio (título editable), Interés, Proyectos, Pendientes CP y Pendientes LP.
- Contador: los de Interés además llevan un número que sube y baja.
- Avance: los de Estudio además llevan un porcentaje de 0 a 100.
- Compra: nombre, precio aproximado, si está borrado y el mes. Van en la lista Compras y Deudas.
- El mes solo se guarda al borrar (tachar). Lo que sigue pendiente no queda atado a ningún mes y por eso siempre aparece en el actual (regla 15).
- Pendiente con fecha: fecha, concepto, urgencia del 1 al 10 y si está borrado.

Relaciones: cada pendiente pertenece a una lista y a un mes. Los pendientes con fecha pertenecen a un día del calendario.

## Reglas decididas por JuanJo
1. Un solo apartado con dos vistas: con fecha (calendario) y sin fecha (listas).
2. En la vista sin fecha hay un cuadro Estudio arriba a la izquierda, con el título editable. Los ejemplos iniciales son Semestre 5, Hábitos Atómicos y Claude Code.
3. Proyectos va a la derecha del todo, después de Pendientes LP. Interés va debajo de Estudio. (Cambiada el 30 de diciembre de 2026: antes Proyectos iba entre Estudio y Pendientes CP.)
4. Pendientes CP y Pendientes LP van entre Estudio y Proyectos, en fila, uno al lado del otro, y solo llevan títulos.
5. Compras y Deudas va debajo de Pendientes CP, Pendientes LP y Proyectos, ocupando el ancho de los tres. Cada línea lleva nombre y precio aproximado.
6. Si Compras y Deudas no cabe a lo alto, se abre una segunda columna. Es la única lista que usa columnas.
7. Los cuadros crecen y se achican según lo que tengan dentro, sin tapar el menú y dejando margen.
8. El texto de un pendiente se ve completo. Si no cabe, el cuadro se agranda; no se corta ni se abrevia. (Reemplaza una regla anterior que decía que un título no podía ocupar dos renglones.)
9. Solo Interés lleva título más un número. El número se sube y se baja de a uno, y cada ítem se puede eliminar.
10. Cuando el número llega a 0, el pendiente queda borrado automáticamente.
11. Borrar es distinto de eliminar: borrar solo tacha el pendiente y lo deja a la vista; eliminar lo quita del todo.
12. La opción de borrado va junto a la X de eliminar.
13. En la vista sin fecha, los botones de cada pendiente (menos, más, borrar, modificar y eliminar) solo aparecen cuando el cursor está encima de su recuadro. El número de Interés siempre se ve. En pantallas táctiles, sin cursor, los botones quedan a la vista.
14. La opción de agregar de cada cuadro solo aparece cuando el cursor está encima de ese cuadro.
15. Cada mes, lo que no quedó borrado pasa al mes siguiente.
16. Hay un historial de lo realizado en meses anteriores, con lo que quedó en estado borrado.
17. El historial está disponible siempre que estés en Pendientes, detrás de un botón arriba a la derecha. Al darle clic se abre como ventana.
18. El historial tiene tres filtros (Los dos, Calendario, Sin fecha) y un selector de mes. Las dos fuentes se muestran separadas por columnas, y la de calendario lleva la fecha.
19. En la vista sin fecha, los títulos de los cuadros van al doble de tamaño y centrados.
20. El texto de todos los pendientes va 1,5 veces más grande, menos el de Interés, que va un 20 % más pequeño que los demás.
21. En el calendario, al hacer clic en un día se abre una ventana con todas las tareas de ese día.
22. Dentro de esa ventana también se pueden agregar tareas.
23. Las tareas del día se ordenan de arriba a abajo según la urgencia.
24. Agregar un pendiente con fecha pide fecha, concepto y urgencia del 1 al 10.
25. Se pueden eliminar pendientes desde la ventana del día.
26. Hay botones para moverse a los meses siguientes y anteriores.
27. Un pendiente ya creado se puede modificar con un botón (de `VISION.md`): el texto en todos, el precio en Compras y Deudas, y el concepto y la urgencia en los que llevan fecha. Modificarlo no cambia si está tachado.
28. Los de Estudio llevan un porcentaje de avance, y se tacha ese mismo porcentaje del título.
29. Los precios de Compras y Deudas llevan coma para los millones y punto para los miles: $4,000.000 y $320.000.
30. Con el menú plegado, su botón (☰) se oculta y solo aparece con el cursor encima, para no tapar el título. Vale en todas las páginas. En pantallas táctiles queda a la vista.

## Propuesto por Claude, falta tu aprobación
- El paso de mes de la regla 15 se aplica **solo a los pendientes sin fecha**. A uno con fecha no se le cambia la fecha que tú pusiste.
- El historial muestra también el mes actual, no solo los meses anteriores, con el selector puesto por defecto en el mes de hoy. Así ves lo que llevas hecho sin esperar al cambio de mes.
- Compras y Deudas usa como máximo dos columnas, nunca tres.
- Cuando dos tareas del mismo día tienen la misma urgencia, va primero la que se agregó primero.
- Cada día del calendario muestra un puntito por tarea: azul si está pendiente, gris si ya está borrada.
- Al crear un ítem de Interés se pide el número inicial; si no se escribe, empieza en 1.
- El porcentaje de Estudio empieza en 0 % y cambia de 10 en 10. Al llegar a 100 % el título queda tachado entero, pero no pasa al historial hasta marcarlo con el ✓.
- Si un contador que llegó a 0 vuelve a subir, deja de estar borrado.
- Compras y Deudas sigue las mismas reglas de borrado y paso de mes que las demás listas.

## Preguntas abiertas
- Un pendiente con fecha que ya pasó y nunca se borró, ¿qué debe hacer? ¿Se queda en su día, se mueve, o avisa de algún modo?
- ¿Quieres poder cambiar también la fecha de un pendiente del calendario? Hoy hay que eliminarlo y crearlo en el otro día.
- ¿Los títulos de Interés, Proyectos, Pendientes CP y Pendientes LP también deberían ser editables, como el de Estudio?

## Endpoints
Todos usan el usuario de la sesión.

Sin fecha, en `/api/pendientes/sin-fecha`. `{lista}` es `ESTUDIO`, `INTERES`, `PROYECTOS`, `CP`, `LP` o `COMPRAS`.
- `GET /`: título de Estudio y todos los pendientes, también los borrados.
- `PUT /titulo-estudio`: `{ titulo }`. Vacío vuelve a "Estudio".
- `POST /listas/{lista}`: `{ texto, numero, precio }`. El número solo cuenta en Interés, y el precio solo en Compras.
- `PUT /{id}`: `{ texto, precio }`. Lo modifica; el precio solo cuenta en Compras.
- `PUT /{id}/borrado` lo tacha y `DELETE /{id}/borrado` le quita el tachado.
- `POST /{id}/sumar` y `POST /{id}/restar`: de a uno en Interés y de 10 en 10 (entre 0 y 100) en Estudio.
- `DELETE /{id}`: lo elimina del todo.

Con fecha, en `/api/pendientes/con-fecha`.
- `GET /?desde=&hasta=`: por fecha y, en cada día, por urgencia. Los dos límites son opcionales.
- `POST /`: `{ fecha, concepto, urgencia }`.
- `PUT /{id}`: `{ concepto, urgencia }`.
- `PUT /{id}/borrado`, `DELETE /{id}/borrado` y `DELETE /{id}`: igual que arriba.

## Errores
- No existe o es de otra cuenta → 404 "Pendiente no encontrado."
- Texto o concepto vacío, o de más de 500 caracteres (límite técnico) → 400 con el motivo.
- Compra sin precio o con precio negativo → 400.
- Urgencia fuera de 1 a 10 → 400 "La urgencia va del 1 al 10."
- Sumar o restar en una lista sin número → 400.

## Casos de prueba
1. Dado un ítem de Interés con el número en 1, cuando se le resta uno, entonces queda en 0 y aparece tachado sin desaparecer.
2. Dado un pendiente con un texto largo, cuando se agrega a Pendientes LP, entonces el texto se ve completo y el cuadro crece; no se corta.
3. Dadas tres tareas el mismo día con urgencias 3, 8 y 10, cuando se abre la ventana de ese día, entonces aparecen en el orden 10, 8, 3.
4. Dado un pendiente tachado en diciembre, cuando llega febrero, entonces el historial lo sigue mostrando en diciembre; uno sin tachar aparece en febrero.
5. Dado un pendiente de Ana, cuando Beto intenta verlo, tacharlo o eliminarlo, entonces recibe 404 y nada cambia.

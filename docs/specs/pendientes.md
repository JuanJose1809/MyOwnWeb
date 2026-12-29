# Especificación: pendientes

## Estado
Hoy es una maqueta: todo se guarda en el navegador (localStorage), no en la base de datos ni por usuario. Por eso no hay endpoints todavía. Las reglas de abajo son las que ya funcionan en la maqueta.

## Objetivo
JuanJo lleva sus pendientes en un solo apartado con dos vistas: una con fecha (calendario) y otra sin fecha (listas). Reemplaza el cuaderno de papel.

## Datos
- Pendiente sin fecha: texto, si está borrado y el mes en que se registró. Vive en una de cinco listas: Estudio (título editable), Interés, Proyectos, Pendientes CP y Pendientes LP.
- Contador: los de Interés y Proyectos además llevan un número que sube y baja.
- Compra: nombre, precio aproximado, si está borrado y el mes. Van en la lista Compras y Deudas.
- Pendiente con fecha: fecha, concepto, urgencia del 1 al 10 y si está borrado.

Relaciones: cada pendiente pertenece a una lista y a un mes. Los pendientes con fecha pertenecen a un día del calendario.

## Reglas decididas por JuanJo
1. Un solo apartado con dos vistas: con fecha (calendario) y sin fecha (listas).
2. En la vista sin fecha hay un cuadro Estudio arriba a la izquierda, con el título editable. Los ejemplos iniciales son Semestre 5, Hábitos Atómicos y Claude Code.
3. Proyectos va entre Estudio y Pendientes CP. Interés va debajo de Estudio.
4. Pendientes CP y Pendientes LP van a la derecha, en fila, uno al lado del otro, y solo llevan títulos.
5. Compras y Deudas va fija al pie, ocupando el ancho. Cada línea lleva nombre y precio aproximado.
6. Si Compras y Deudas no cabe a lo alto, se abre una segunda columna. Es la única lista que usa columnas.
7. Los cuadros crecen y se achican según lo que tengan dentro, sin tapar el menú y dejando margen.
8. El texto de un pendiente se ve completo. Si no cabe, el cuadro se agranda; no se corta ni se abrevia. (Reemplaza una regla anterior que decía que un título no podía ocupar dos renglones.)
9. Interés y Proyectos llevan título más un número. El número se sube y se baja de a uno, y cada ítem se puede eliminar.
10. Cuando el número llega a 0, el pendiente queda borrado automáticamente.
11. Borrar es distinto de eliminar: borrar solo tacha el pendiente y lo deja a la vista; eliminar lo quita del todo.
12. La opción de borrado va junto a la X de eliminar.
13. La X de eliminar solo aparece cuando el cursor está encima del recuadro de ese pendiente.
14. La opción de agregar de cada cuadro solo aparece cuando el cursor está encima de ese cuadro.
15. Cada mes, lo que no quedó borrado pasa al mes siguiente.
16. Hay un historial de lo realizado en meses anteriores, con lo que quedó en estado borrado.
17. El historial está disponible siempre que estés en Pendientes, detrás de un botón arriba a la derecha. Al darle clic se abre como ventana.
18. El historial tiene tres filtros (Los dos, Calendario, Sin fecha) y un selector de mes. Las dos fuentes se muestran separadas por columnas, y la de calendario lleva la fecha.
19. En la vista sin fecha, los títulos de los cuadros van al doble de tamaño y centrados.
20. El texto de todos los pendientes va 1,5 veces más grande.
21. En el calendario, al hacer clic en un día se abre una ventana con todas las tareas de ese día.
22. Dentro de esa ventana también se pueden agregar tareas.
23. Las tareas del día se ordenan de arriba a abajo según la urgencia.
24. Agregar un pendiente con fecha pide fecha, concepto y urgencia del 1 al 10.
25. Se pueden eliminar pendientes desde la ventana del día.
26. Hay botones para moverse a los meses siguientes y anteriores.

## Propuesto por Claude, falta tu aprobación
- El paso de mes de la regla 15 se aplica **solo a los pendientes sin fecha**. A uno con fecha no se le cambia la fecha que tú pusiste.
- El historial muestra también el mes actual, no solo los meses anteriores, con el selector puesto por defecto en el mes de hoy. Así ves lo que llevas hecho sin esperar al cambio de mes.
- Compras y Deudas usa como máximo dos columnas, nunca tres.
- Cuando dos tareas del mismo día tienen la misma urgencia, va primero la que se agregó primero.
- Cada día del calendario muestra un puntito por tarea: azul si está pendiente, gris si ya está borrada.
- Al crear un ítem de Interés o Proyectos se pide el número inicial; si no se escribe, empieza en 1.
- Si un contador que llegó a 0 vuelve a subir, deja de estar borrado.
- Compras y Deudas sigue las mismas reglas de borrado y paso de mes que las demás listas.

## Preguntas abiertas
- Un pendiente con fecha que ya pasó y nunca se borró, ¿qué debe hacer? ¿Se queda en su día, se mueve, o avisa de algún modo?
- ¿Los datos deben pasar a la base de datos y quedar por usuario? Hoy viven en el navegador: si limpias la caché se pierden, no se ven desde el celular, y alguien que entre con la cuenta demo en el mismo navegador vería tus datos reales.
- ¿Se puede editar un pendiente ya creado (cambiarle el texto, la urgencia o el precio), o solo borrarlo y eliminarlo?
- ¿Los títulos de Interés, Proyectos, Pendientes CP y Pendientes LP también deberían ser editables, como el de Estudio?

## Endpoints
Ninguno todavía: la maqueta guarda en el navegador. Cuando pase al servidor hay que definirlos, siguiendo la regla de CLAUDE.md de que toda consulta filtra por el usuario de la sesión y nunca se acepta el id del usuario desde el navegador.

## Errores
Sin backend no hay respuestas de error. En la maqueta, un formulario con el campo vacío simplemente no agrega nada.

## Casos de prueba
1. Dado un ítem de Interés con el número en 1, cuando se le resta uno, entonces queda en 0 y aparece tachado sin desaparecer.
2. Dado un pendiente con un texto largo, cuando se agrega a Pendientes LP, entonces el texto se ve completo y el cuadro crece; no se corta.
3. Dadas tres tareas el mismo día con urgencias 3, 8 y 10, cuando se abre la ventana de ese día, entonces aparecen en el orden 10, 8, 3.

# Especificación: hábitos

## Estado
Hoy es una maqueta: todo se guarda en el navegador (localStorage), no en la base de datos ni por usuario. Por eso no hay endpoints todavía. Las reglas de abajo son las que ya funcionan en la maqueta.

## Objetivo
Pasar a la web el habit tracker de papel de JuanJo: una hoja por mes, con una fila por hábito y una columna por día, más los hábitos semanales, los mensuales y las notas del mes.

## Datos
- Hoja del mes: identificada por mes y año. Agrupa los hábitos diarios, los semanales, los mensuales y las notas.
- Hábito diario: nombre, meta del mes y una marca por cada día.
- Hábito semanal: nombre y una marca por semana.
- Hábito mensual: nombre y una marca para todo el mes.
- Marca: uno de tres estados, vacío, cumplido o no cumplido.
- Notas: texto libre del mes.

Relaciones: cada hábito pertenece a una hoja del mes. Cada marca pertenece a un hábito y a un día, semana o mes.

## Reglas decididas por JuanJo
1. El formato sigue el habit tracker de papel: secciones DAILY, WEEKLY, MONTHLY y NOTES.
2. La cuadrícula diaria tiene una fila por hábito y una columna por cada día del mes.
3. Cada casilla tiene tres estados y se cambian con clic, en este orden: vacío, luego cumplido (✓), luego no cumplido (✗), y vuelve a vacío.
4. Vacío significa sin registrar, ✓ significa cumplido y ✗ significa no cumplido.
5. Solo los ✓ suman al total. Los ✗ no suman.
6. A la derecha de cada hábito se ven dos cosas: la suma que calcula el sistema y la meta del mes que escribe JuanJo.
7. La meta se ve como texto normal. Solo parece un campo para escribir cuando el cursor está encima o se está editando.
8. La meta se tiene que ver completa, sin cortarse.
9. Están las secciones WEEKLY y MONTHLY, listas para rellenar pero vacías al empezar.
10. Hay una sección de notas del mes.
11. La opción de agregar un hábito solo aparece cuando el cursor está encima de esa sección.
12. Se puede pasar al mes anterior y al siguiente.

## Propuesto por Claude, falta tu aprobación
- Al abrir un mes que todavía no existe, se copian los nombres y las metas de los hábitos del mes anterior más reciente, con todas las casillas en blanco. Así no hay que reescribir los mismos hábitos cada mes.
- WEEKLY tiene 5 casillas por hábito (una por semana) y MONTHLY tiene 1.
- La columna de Sum / Meta queda fija a la derecha: si el mes no cabe a lo ancho y hay que desplazar los días, el total sigue a la vista.
- El día de hoy se resalta en la cuadrícula.
- El nombre de un hábito se puede editar escribiendo encima.
- La X para eliminar un hábito solo aparece cuando el cursor está encima de esa fila, igual que en Pendientes.

## Preguntas abiertas
- ¿Los hábitos deben copiarse al mes siguiente, como lo propuse, o cada mes debe arrancar en blanco como una hoja nueva de papel?
- ¿Cuántas casillas quieres en WEEKLY? Puse 5 por la hoja de papel, pero un mes puede tener 4 o 6 semanas según cómo caigan los días.
- ¿Los ✗ deberían servir para algo más, por ejemplo marcar una racha rota o contarse aparte? Hoy solo se ven.
- ¿Las notas son de cada mes por separado, como están ahora, o deberían acumularse?
- ¿Los hábitos semanales y mensuales también llevan meta, como los diarios?
- ¿Los datos deben pasar a la base de datos y quedar por usuario? Hoy viven en el navegador: si limpias la caché se pierden, no se ven desde el celular, y alguien que entre con la cuenta demo en el mismo navegador vería tus datos reales.

## Endpoints
Ninguno todavía: la maqueta guarda en el navegador. Cuando pase al servidor hay que definirlos, siguiendo la regla de CLAUDE.md de que toda consulta filtra por el usuario de la sesión y nunca se acepta el id del usuario desde el navegador.

## Errores
Sin backend no hay respuestas de error. En la maqueta, agregar un hábito sin nombre simplemente no hace nada.

## Casos de prueba
1. Dada una casilla vacía, cuando se le hace clic tres veces, entonces pasa por ✓, luego ✗, y vuelve a vacío.
2. Dado un hábito con cuatro días en ✓ y dos en ✗, cuando se mira su fila, entonces la suma muestra 4 y la meta muestra el número que escribió JuanJo.
3. Dado un hábito con marcas en diciembre, cuando se pasa a enero y se vuelve a diciembre, entonces diciembre conserva sus marcas y enero las tiene en blanco.

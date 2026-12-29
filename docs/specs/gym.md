# Especificación: gym

## Objetivo
JuanJo registra sus entrenamientos de gimnasio (grupo muscular, ejercicio y peso por serie) para llevar su propio historial y ver su progreso. Más adelante lo podrán usar hasta unas 4 personas más, cada una con su cuenta.

## Datos
- Grupo muscular: catálogo fijo (pierna, pecho, espalda, hombro, brazo, etc.). Id y nombre.
- Ejercicio: nombre (guardado tal como se escribió) y el grupo muscular al que pertenece. Pertenece a un usuario: cada usuario tiene su propia lista, no se comparte entre usuarios. Al crear la cuenta se siembra una lista inicial de ejercicios comunes por grupo muscular. Se puede crear uno nuevo o marcar como inactivo (no se borra físicamente).
- Entrenamiento: una sesión de un usuario en una fecha (hoy o pasada). Agrupa una o más series. Solo puede existir un entrenamiento por usuario y fecha.
- Serie: pertenece a un entrenamiento y a un ejercicio. Guarda el peso en libras (0 o más) y el número de orden de esa serie dentro de su ejercicio en ese entrenamiento (1.ª, 2.ª, 3.ª...), asignado por el sistema.

Relaciones: un Grupo muscular tiene muchos Ejercicios. Un Usuario tiene muchos Ejercicios y muchos Entrenamientos. Un Entrenamiento tiene muchas Series. Un Ejercicio aparece en muchas Series.

## Reglas decididas
1. El peso va en libras y es 0 o más.
2. Cada serie guarda su propio peso.
3. Un ejercicio pertenece a un grupo muscular y a un usuario; la lista de ejercicios no se comparte entre usuarios.
4. Se puede crear un ejercicio que no esté en la lista.
5. Al registrar se muestra la última vez que se entrenó ese grupo muscular.
6. Un registro se puede corregir y borrar.
7. Cada usuario ve solo sus registros.
8. No se guardan repeticiones, solo el peso de cada serie.
9. Se puede registrar un entrenamiento con fecha pasada. No se puede registrar con fecha futura.
10. Al crear un ejercicio se guarda el nombre tal como se escribió; para detectar duplicados se compara una versión normalizada (minúsculas, sin espacios de más) contra los ejercicios de ese mismo usuario. Si ya existe uno igual tras normalizar, no se crea uno nuevo: se usa el existente.
11. Al borrar un ejercicio, deja de aparecer en la lista para elegir, pero las series que ya lo usaron siguen viéndose igual en el historial (borrado lógico, nunca en cascada).
12. Mientras no exista el módulo de Login, se usa un único usuario sembrado en la base de datos; todo registro de gym queda ligado a su id desde ya.
13. Si al borrar una serie el entrenamiento se queda sin ninguna otra, el entrenamiento también se borra (no queda una fecha vacía en el historial).
14. Al crear la cuenta de un usuario, se le siembra una lista inicial de ejercicios comunes para cada grupo muscular, igual para todos.
15. Solo puede existir un entrenamiento por usuario y fecha; si ya existe uno para esa fecha, las series nuevas se agregan a ese mismo entrenamiento en vez de crear otro.
16. Cada serie guarda un número de orden dentro de su ejercicio y entrenamiento (1.ª, 2.ª, 3.ª serie de ese ejercicio ese día), asignado automáticamente.

## Endpoints
- `GET /api/gym/grupos-musculares` — lista el catálogo de grupos musculares.
- `GET /api/gym/ejercicios?grupoMuscularId=` — lista los ejercicios activos del usuario actual (de ese grupo si se pasa el filtro).
- `POST /api/gym/ejercicios` — crea un ejercicio `{ nombre, grupoMuscularId }` para el usuario actual. Si ya existe uno igual normalizado (en su propia lista), devuelve el existente.
- `DELETE /api/gym/ejercicios/{id}` — borrado lógico del ejercicio.
- `GET /api/gym/grupos-musculares/{id}/ultimo-entrenamiento` — último entrenamiento del usuario en ese grupo (o vacío si nunca se entrenó).
- `POST /api/gym/entrenamientos` — da el entrenamiento del usuario para esa fecha `{ fecha? }` (si no se envía fecha, es hoy): si ya existe uno para esa fecha lo devuelve, si no lo crea. Rechaza fecha futura.
- `POST /api/gym/entrenamientos/{id}/series` — agrega una serie `{ ejercicioId, peso }`.
- `PUT /api/gym/series/{id}` — corrige una serie `{ ejercicioId?, peso? }`.
- `DELETE /api/gym/series/{id}` — borra una serie.
- `GET /api/gym/historial?desde=&hasta=` — lista entrenamientos y series del usuario, para ver/corregir/borrar.

## Errores
- Peso negativo o no numérico → 400 "El peso debe ser 0 o mayor."
- Nombre de ejercicio vacío → 400 "El nombre del ejercicio es obligatorio."
- Grupo muscular inexistente al crear un ejercicio → 404 "Grupo muscular no encontrado."
- Fecha futura al crear un entrenamiento → 400 "No se puede registrar un entrenamiento en el futuro."
- Serie o entrenamiento de otro usuario (id que no es del usuario actual) → 404 "No encontrado" (no se revela que existe y es de otro usuario).
- Ejercicio inexistente o inactivo al crear una serie → 404 "Ejercicio no encontrado."

## Casos de prueba
1. Dado que nunca se ha entrenado "pierna", cuando JuanJo registra una serie de sentadilla a 90 lb, entonces la serie se guarda y "último entrenamiento de pierna" aparece vacío la primera vez y con ese dato la próxima.
2. Dado que ya existe el ejercicio "press banca", cuando se intenta crear "Press Banca  " (con mayúsculas y espacio extra), entonces no se crea un ejercicio nuevo y se usa el existente.
3. Dado un ejercicio con series ya registradas, cuando se borra ese ejercicio, entonces deja de aparecer en la lista para elegir pero las series ya registradas siguen viéndose igual en el historial.

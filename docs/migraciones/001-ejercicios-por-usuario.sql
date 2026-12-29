-- HISTORIA: ya no se corre. Desde que se usa Flyway, este cambio está incluido en
-- src/main/resources/db/migration/V1__esquema_inicial.sql. Solo haría falta en una
-- base vieja que nunca lo recibió, antes de adoptarla.
--
-- Reglas 3, 7 y 10 de docs/specs/gym.md: cada ejercicio pasa a ser de un usuario.
--
-- Se corre UNA vez en cada base que ya tenga ejercicios, con la aplicación
-- cerrada y un respaldo hecho, ANTES de abrir la versión nueva o correr sus tests:
--
--   docker compose exec -T db pg_dump -U dev web_personal > ../respaldo-antes-001.sql
--   docker compose exec -T db psql -U dev web_personal -v cuenta=TU_USUARIO \
--     < docs/migraciones/001-ejercicios-por-usuario.sql
--
-- Hace falta porque ddl-auto=update no puede agregar una columna obligatoria a
-- una tabla con filas, ni quita la restricción vieja de nombre único global.
--
-- Qué hace con cada ejercicio:
--   * Con series: queda para quien lo usó. Si lo usaron varias cuentas, la primera
--     conserva el original y las demás reciben una copia a la que apuntan sus series.
--   * Sin series: queda para la cuenta indicada en -v cuenta=...
-- Todo va en una transacción: si algo falla, no cambia nada. Repetirlo no hace daño.

\set ON_ERROR_STOP on
\if :{?cuenta}
\else
  \warn 'Falta indicar tu cuenta: -v cuenta=TU_USUARIO'
  \quit
\endif

BEGIN;

SELECT set_config('migracion.cuenta', :'cuenta', true);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM usuarios
                   WHERE nombre_usuario = current_setting('migracion.cuenta') AND NOT es_demo) THEN
        RAISE EXCEPTION 'No existe la cuenta "%" o es la demo. No se cambió nada.',
            current_setting('migracion.cuenta');
    END IF;
END $$;

ALTER TABLE ejercicios ADD COLUMN IF NOT EXISTS usuario_id bigint;

-- La restricción vieja tiene un nombre generado, así que se busca por su columna.
DO $$
DECLARE
    vieja text;
BEGIN
    FOR vieja IN
        SELECT c.conname
        FROM pg_constraint c
        JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
        WHERE c.conrelid = 'ejercicios'::regclass AND c.contype = 'u'
          AND cardinality(c.conkey) = 1 AND a.attname = 'nombre_normalizado'
    LOOP
        EXECUTE format('ALTER TABLE ejercicios DROP CONSTRAINT %I', vieja);
    END LOOP;
END $$;

-- 1. El original queda para la primera cuenta que lo usó, o para la indicada.
UPDATE ejercicios e
SET usuario_id = COALESCE(
        (SELECT min(en.usuario_id)
         FROM series s JOIN entrenamientos en ON en.id = s.entrenamiento_id
         WHERE s.ejercicio_id = e.id),
        (SELECT id FROM usuarios WHERE nombre_usuario = current_setting('migracion.cuenta')))
WHERE usuario_id IS NULL;

-- 2. Una copia para cada otra cuenta que también lo usó.
INSERT INTO ejercicios (nombre, nombre_normalizado, grupo_muscular_id, activo, usuario_id)
SELECT DISTINCT e.nombre, e.nombre_normalizado, e.grupo_muscular_id, e.activo, en.usuario_id
FROM series s
JOIN entrenamientos en ON en.id = s.entrenamiento_id
JOIN ejercicios e ON e.id = s.ejercicio_id
WHERE en.usuario_id <> e.usuario_id
  AND NOT EXISTS (SELECT 1 FROM ejercicios propio
                  WHERE propio.usuario_id = en.usuario_id
                    AND propio.nombre_normalizado = e.nombre_normalizado);

-- 3. Las series de esas cuentas apuntan a su propia copia.
UPDATE series s
SET ejercicio_id = propio.id
FROM entrenamientos en, ejercicios e, ejercicios propio
WHERE en.id = s.entrenamiento_id
  AND e.id = s.ejercicio_id
  AND en.usuario_id <> e.usuario_id
  AND propio.usuario_id = en.usuario_id
  AND propio.nombre_normalizado = e.nombre_normalizado;

ALTER TABLE ejercicios ALTER COLUMN usuario_id SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'ejercicios'::regclass AND conname = 'uk_ejercicio_usuario_nombre') THEN
        ALTER TABLE ejercicios
            ADD CONSTRAINT uk_ejercicio_usuario_nombre UNIQUE (usuario_id, nombre_normalizado);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'ejercicios'::regclass AND contype = 'f'
                     AND confrelid = 'usuarios'::regclass) THEN
        ALTER TABLE ejercicios
            ADD CONSTRAINT fk_ejercicio_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id);
    END IF;
END $$;

COMMIT;

SELECT u.nombre_usuario AS cuenta, count(*) AS ejercicios
FROM ejercicios e JOIN usuarios u ON u.id = e.usuario_id
GROUP BY u.nombre_usuario ORDER BY 1;

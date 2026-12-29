-- HISTORIA: ya no se corre. Desde que se usa Flyway, este cambio está incluido en
-- src/main/resources/db/migration/V1__esquema_inicial.sql. Solo haría falta en una
-- base vieja que nunca lo recibió, antes de adoptarla.
--
-- Reglas 15 y 16 de docs/specs/gym.md: un entrenamiento por usuario y fecha, y
-- número de orden en cada serie.
--
-- Se corre UNA vez en cada base que ya tenga series, después de la 001, con la
-- aplicación cerrada y un respaldo hecho, ANTES de abrir la versión nueva o
-- correr sus tests:
--
--   docker compose exec -T db pg_dump -U dev web_personal > ../respaldo-antes-002.sql
--   docker compose exec -T db psql -U dev web_personal \
--     < docs/migraciones/002-series-y-entrenamientos.sql
--
-- Hace falta porque ddl-auto=update no puede agregar una columna obligatoria a
-- una tabla con filas, ni crear la restricción única si ya hay fechas repetidas.
--
-- Qué hace:
--   * Si un usuario tiene varios entrenamientos en la misma fecha, pasa todas sus
--     series al primero y borra los que quedan vacíos. No borra ninguna serie.
--   * Numera las series de cada ejercicio en el orden en que se registraron.
-- Todo va en una transacción: si algo falla, no cambia nada. Repetirlo no hace daño.

\set ON_ERROR_STOP on

BEGIN;

LOCK TABLE entrenamientos, series IN ACCESS EXCLUSIVE MODE;

\echo 'Fechas repetidas que se van a unir:'
SELECT u.nombre_usuario AS cuenta, e.fecha, count(*) AS entrenamientos
FROM entrenamientos e JOIN usuarios u ON u.id = e.usuario_id
GROUP BY u.nombre_usuario, e.fecha HAVING count(*) > 1
ORDER BY 1, 2;

CREATE TEMP TABLE conteo_antes ON COMMIT DROP AS SELECT count(*) AS series FROM series;

CREATE TEMP TABLE repetidos ON COMMIT DROP AS
SELECT id, conservar
FROM (SELECT id, min(id) OVER (PARTITION BY usuario_id, fecha) AS conservar FROM entrenamientos) t
WHERE id <> conservar;

UPDATE series s SET entrenamiento_id = r.conservar FROM repetidos r WHERE s.entrenamiento_id = r.id;
DELETE FROM entrenamientos e USING repetidos r WHERE e.id = r.id;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'entrenamientos'::regclass AND conname = 'uk_entrenamiento_usuario_fecha') THEN
        ALTER TABLE entrenamientos
            ADD CONSTRAINT uk_entrenamiento_usuario_fecha UNIQUE (usuario_id, fecha);
    END IF;
END $$;

ALTER TABLE series ADD COLUMN IF NOT EXISTS orden integer;

-- Las que ya tenían número lo conservan como criterio; las demás van por orden de registro.
UPDATE series s SET orden = n.orden
FROM (SELECT id, row_number() OVER (PARTITION BY entrenamiento_id, ejercicio_id
                                    ORDER BY orden NULLS LAST, id) AS orden
      FROM series) n
WHERE n.id = s.id AND s.orden IS DISTINCT FROM n.orden;

ALTER TABLE series ALTER COLUMN orden SET NOT NULL;

DO $$
BEGIN
    IF (SELECT count(*) FROM series) <> (SELECT series FROM conteo_antes) THEN
        RAISE EXCEPTION 'Cambió la cantidad de series. No se guardó nada.';
    END IF;
END $$;

COMMIT;

SELECT u.nombre_usuario AS cuenta, count(DISTINCT e.id) AS entrenamientos, count(s.id) AS series
FROM entrenamientos e
JOIN usuarios u ON u.id = e.usuario_id
LEFT JOIN series s ON s.entrenamiento_id = e.id
GROUP BY u.nombre_usuario ORDER BY 1;

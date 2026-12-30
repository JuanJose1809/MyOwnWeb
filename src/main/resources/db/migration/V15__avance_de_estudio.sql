-- Porcentaje de avance de los pendientes de Estudio (docs/specs/pendientes.md,
-- regla 28). Las demás listas no lo usan. Los que ya existen empiezan en 0.
ALTER TABLE pendientes
    ADD COLUMN avance integer CONSTRAINT ck_pendiente_avance CHECK (avance BETWEEN 0 AND 100);

UPDATE pendientes SET avance = 0 WHERE lista = 'ESTUDIO';

-- Lo que se le ha sumado o restado a cada persona de una deuda, aparte de su
-- parte del reparto (docs/specs/finanzas.md, regla 19). Las que ya existen
-- empiezan en 0 y siguen debiendo lo mismo.
ALTER TABLE deudas_personas
    ADD COLUMN ajuste numeric(14, 2) NOT NULL DEFAULT 0;

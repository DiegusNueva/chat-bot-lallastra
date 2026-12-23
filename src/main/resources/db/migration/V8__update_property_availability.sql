ALTER TABLE apartamento
    ADD COLUMN disponible BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE apartamento
SET disponible = FALSE
WHERE id = 2;

ALTER TABLE apartamento
    ALTER COLUMN disponible DROP DEFAULT;

UPDATE habitacion
SET disponible = FALSE
WHERE id = 105;

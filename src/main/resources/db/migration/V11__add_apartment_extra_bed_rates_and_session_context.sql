ALTER TABLE precio_apartamento
    ADD COLUMN cama_supletoria NUMERIC(10, 2) NOT NULL DEFAULT 0
        CHECK (cama_supletoria >= 0);

-- The existing catalog only supplied one apartment occupancy supplement. Reuse that
-- published amount as the initial explicit extra-bed amount for each season.
UPDATE precio_apartamento
SET cama_supletoria = CASE apartamento_id
    WHEN 2 THEN 20.00
    WHEN 3 THEN 20.00
    WHEN 4 THEN 25.00
    ELSE 0.00
END;

ALTER TABLE conversation_session
    ADD COLUMN extra_bed BOOLEAN NOT NULL DEFAULT FALSE;

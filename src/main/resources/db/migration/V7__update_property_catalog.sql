CREATE TABLE temporada_catalogo (
    nombre VARCHAR(8) PRIMARY KEY CHECK (nombre IN ('ALTA', 'MEDIA', 'BAJA', 'ESPECIAL')),
    inicio_mes SMALLINT,
    inicio_dia SMALLINT,
    fin_mes SMALLINT,
    fin_dia SMALLINT,
    CHECK (
        (inicio_mes IS NULL AND inicio_dia IS NULL AND fin_mes IS NULL AND fin_dia IS NULL)
        OR (
            inicio_mes IS NOT NULL
            AND inicio_dia IS NOT NULL
            AND fin_mes IS NOT NULL
            AND fin_dia IS NOT NULL
            AND inicio_mes BETWEEN 1 AND 12
            AND fin_mes BETWEEN 1 AND 12
            AND inicio_dia BETWEEN 1 AND 31
            AND fin_dia BETWEEN 1 AND 31
        )
    )
);

INSERT INTO temporada_catalogo (nombre, inicio_mes, inicio_dia, fin_mes, fin_dia) VALUES
    ('ALTA', NULL, NULL, NULL, NULL),
    ('MEDIA', NULL, NULL, NULL, NULL),
    ('BAJA', NULL, NULL, NULL, NULL),
    ('ESPECIAL', 7, 15, 8, 31);

ALTER TABLE habitacion ADD COLUMN nombre VARCHAR(80);

UPDATE habitacion
SET nombre = CASE id
    WHEN 101 THEN 'Azul'
    WHEN 102 THEN 'Roja'
    WHEN 103 THEN 'Verde'
    WHEN 104 THEN 'Amarilla'
    WHEN 105 THEN 'Rosa'
    WHEN 106 THEN 'Hidro'
    WHEN 107 THEN 'Ducha'
END,
tipo = 'Doble';

ALTER TABLE habitacion ALTER COLUMN nombre SET NOT NULL;

UPDATE alojamiento
SET nombre = CASE id
    WHEN 2 THEN 'Golpeceri'
    WHEN 3 THEN 'La Aldea'
    WHEN 4 THEN 'El Corral'
    ELSE nombre
END,
descripcion = CASE id
    WHEN 2 THEN CONCAT('Apartamento La Llastra 1 de La Llastra de Gara', CHR(241), 'a')
    WHEN 3 THEN CONCAT('Apartamento La Llastra 2 de La Llastra de Gara', CHR(241), 'a')
    WHEN 4 THEN CONCAT('Apartamento La Llastra 3 de La Llastra de Gara', CHR(241), 'a')
    ELSE descripcion
END
WHERE id IN (2, 3, 4);

ALTER TABLE precio_habitacion
    DROP CONSTRAINT IF EXISTS precio_habitacion_temporada_check;

ALTER TABLE precio_habitacion
    ADD CONSTRAINT precio_habitacion_temporada_fk
        FOREIGN KEY (temporada) REFERENCES temporada_catalogo (nombre);

ALTER TABLE precio_apartamento
    DROP CONSTRAINT IF EXISTS precio_apartamento_temporada_check;

ALTER TABLE precio_apartamento
    ADD CONSTRAINT precio_apartamento_temporada_fk
        FOREIGN KEY (temporada) REFERENCES temporada_catalogo (nombre);

UPDATE precio_habitacion AS price
SET precio_base = rates.precio_base
FROM (VALUES
    (101, 'ALTA', 90.00),  (101, 'MEDIA', 80.00),  (101, 'BAJA', 66.00),
    (102, 'ALTA', 90.00),  (102, 'MEDIA', 80.00),  (102, 'BAJA', 66.00),
    (103, 'ALTA', 90.00),  (103, 'MEDIA', 80.00),  (103, 'BAJA', 66.00),
    (104, 'ALTA', 90.00),  (104, 'MEDIA', 80.00),  (104, 'BAJA', 66.00),
    (105, 'ALTA', 85.00),  (105, 'MEDIA', 80.00),  (105, 'BAJA', 66.00),
    (106, 'ALTA', 90.00),  (106, 'MEDIA', 80.00),  (106, 'BAJA', 66.00),
    (107, 'ALTA', 134.00), (107, 'MEDIA', 124.00), (107, 'BAJA', 110.00)
) AS rates(habitacion_id, temporada, precio_base)
WHERE price.habitacion_id = rates.habitacion_id
  AND price.temporada = rates.temporada;

INSERT INTO precio_habitacion (habitacion_id, temporada, precio_base, cama_supletoria)
VALUES
    (101, 'ESPECIAL', 95.00, 25.00),
    (102, 'ESPECIAL', 95.00, 25.00),
    (103, 'ESPECIAL', 95.00, 0.00),
    (104, 'ESPECIAL', 95.00, 25.00),
    (105, 'ESPECIAL', 90.00, 0.00),
    (106, 'ESPECIAL', 95.00, 25.00),
    (107, 'ESPECIAL', 134.00, 25.00);

UPDATE precio_apartamento AS price
SET precio_noche = rates.precio_noche
FROM (VALUES
    (2, 'ALTA', 240.00), (2, 'MEDIA', 200.00), (2, 'BAJA', 180.00),
    (3, 'ALTA', 110.00), (3, 'MEDIA', 90.00),  (3, 'BAJA', 80.00),
    (4, 'ALTA', 110.00), (4, 'MEDIA', 90.00),  (4, 'BAJA', 80.00)
) AS rates(apartamento_id, temporada, precio_noche)
WHERE price.apartamento_id = rates.apartamento_id
  AND price.temporada = rates.temporada;

INSERT INTO precio_apartamento (apartamento_id, temporada, precio_noche)
VALUES
    (2, 'ESPECIAL', 240.00),
    (3, 'ESPECIAL', 130.00),
    (4, 'ESPECIAL', 130.00);

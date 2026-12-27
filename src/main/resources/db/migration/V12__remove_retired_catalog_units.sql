DELETE FROM configuracion_habitacion
WHERE habitacion_id IN (
    SELECT id
    FROM habitacion
    WHERE LOWER(nombre) = 'rosa'
);

DELETE FROM politica_canal_habitacion
WHERE habitacion_id IN (
    SELECT id
    FROM habitacion
    WHERE LOWER(nombre) = 'rosa'
);

DELETE FROM precio_habitacion
WHERE habitacion_id IN (
    SELECT id
    FROM habitacion
    WHERE LOWER(nombre) = 'rosa'
);

DELETE FROM habitacion
WHERE LOWER(nombre) = 'rosa';

DELETE FROM politica_canal_apartamento
WHERE apartamento_id IN (
    SELECT apartamento.id
    FROM apartamento
    JOIN alojamiento ON alojamiento.id = apartamento.id
    WHERE LOWER(alojamiento.nombre) = 'golpeceri'
);

DELETE FROM precio_apartamento
WHERE apartamento_id IN (
    SELECT apartamento.id
    FROM apartamento
    JOIN alojamiento ON alojamiento.id = apartamento.id
    WHERE LOWER(alojamiento.nombre) = 'golpeceri'
);

DELETE FROM apartamento
WHERE id IN (
    SELECT id
    FROM alojamiento
    WHERE LOWER(nombre) = 'golpeceri'
);

DELETE FROM alojamiento
WHERE LOWER(nombre) = 'golpeceri';

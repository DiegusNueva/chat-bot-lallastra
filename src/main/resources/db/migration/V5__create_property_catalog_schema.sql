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

CREATE TABLE alojamiento (
    id INTEGER PRIMARY KEY,
    tipo VARCHAR(32) NOT NULL CHECK (tipo IN ('HOTEL_RURAL', 'APARTAMENTOS')),
    nombre VARCHAR(160) NOT NULL,
    descripcion TEXT NOT NULL
);

CREATE TABLE hotel (
    id INTEGER PRIMARY KEY REFERENCES alojamiento (id) ON DELETE CASCADE
);

CREATE TABLE habitacion (
    id INTEGER PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL,
    disponible BOOLEAN NOT NULL,
    tipo VARCHAR(80) NOT NULL,
    hotel_id INTEGER NOT NULL REFERENCES hotel (id) ON DELETE CASCADE,
    permite_cama_supletoria BOOLEAN NOT NULL
);

CREATE TABLE precio_habitacion (
    habitacion_id INTEGER NOT NULL REFERENCES habitacion (id) ON DELETE CASCADE,
    temporada VARCHAR(8) NOT NULL REFERENCES temporada_catalogo (nombre),
    precio_base NUMERIC(10, 2) NOT NULL CHECK (precio_base >= 0),
    cama_supletoria NUMERIC(10, 2) NOT NULL CHECK (cama_supletoria >= 0),
    PRIMARY KEY (habitacion_id, temporada)
);

CREATE TABLE apartamento (
    id INTEGER PRIMARY KEY REFERENCES alojamiento (id) ON DELETE CASCADE,
    capacidad INTEGER NOT NULL CHECK (capacidad > 0),
    incremento_cuatro_personas NUMERIC(10, 2) NOT NULL CHECK (incremento_cuatro_personas >= 0),
    permite_cama_supletoria BOOLEAN NOT NULL
);

CREATE TABLE precio_apartamento (
    apartamento_id INTEGER NOT NULL REFERENCES apartamento (id) ON DELETE CASCADE,
    temporada VARCHAR(8) NOT NULL REFERENCES temporada_catalogo (nombre),
    precio_noche NUMERIC(10, 2) NOT NULL CHECK (precio_noche >= 0),
    PRIMARY KEY (apartamento_id, temporada)
);

CREATE INDEX habitacion_hotel_idx ON habitacion (hotel_id);
CREATE INDEX precio_habitacion_season_idx ON precio_habitacion (temporada);
CREATE INDEX precio_apartamento_season_idx ON precio_apartamento (temporada);

CREATE TABLE configuracion_habitacion (
    id BIGSERIAL PRIMARY KEY,
    habitacion_id INTEGER NOT NULL REFERENCES habitacion (id) ON DELETE CASCADE,
    contexto VARCHAR(20) NOT NULL CHECK (contexto IN ('CATALOG', 'MISTER_PLAN')),
    modalidad VARCHAR(20) NOT NULL CHECK (modalidad IN ('INDIVIDUAL', 'DOBLE', 'TRIPLE')),
    numero_camas SMALLINT CHECK (numero_camas IS NULL OR numero_camas > 0),
    ancho_cama_cm SMALLINT CHECK (ancho_cama_cm IS NULL OR ancho_cama_cm > 0),
    capacidad SMALLINT NOT NULL CHECK (capacidad > 0),
    cama_supletoria BOOLEAN NOT NULL DEFAULT FALSE,
    orden SMALLINT NOT NULL CHECK (orden > 0),
    UNIQUE (
        habitacion_id, contexto, modalidad, numero_camas, ancho_cama_cm,
        capacidad, cama_supletoria
    )
);

CREATE TABLE politica_canal_habitacion (
    habitacion_id INTEGER NOT NULL REFERENCES habitacion (id) ON DELETE CASCADE,
    canal VARCHAR(20) NOT NULL CHECK (canal IN ('BOOKING', 'MISTER_PLAN', 'DIRECT')),
    reservable BOOLEAN NOT NULL,
    motivo VARCHAR(255),
    PRIMARY KEY (habitacion_id, canal)
);

CREATE TABLE politica_canal_apartamento (
    apartamento_id INTEGER NOT NULL REFERENCES apartamento (id) ON DELETE CASCADE,
    canal VARCHAR(20) NOT NULL CHECK (canal IN ('BOOKING', 'MISTER_PLAN', 'DIRECT')),
    reservable BOOLEAN NOT NULL,
    motivo VARCHAR(255),
    PRIMARY KEY (apartamento_id, canal)
);

INSERT INTO configuracion_habitacion (
    habitacion_id, contexto, modalidad, numero_camas, ancho_cama_cm,
    capacidad, cama_supletoria, orden
) VALUES
    (101, 'CATALOG', 'DOBLE', 1, 150, 2, FALSE, 1),
    (101, 'CATALOG', 'INDIVIDUAL', 1, NULL, 1, FALSE, 2),
    (103, 'CATALOG', 'DOBLE', 2, 90, 2, FALSE, 1),
    (103, 'CATALOG', 'INDIVIDUAL', 1, NULL, 1, FALSE, 2),
    (104, 'CATALOG', 'DOBLE', 1, 150, 2, FALSE, 1),
    (102, 'CATALOG', 'DOBLE', 1, 150, 2, FALSE, 1),
    (107, 'CATALOG', 'DOBLE', 2, 120, 2, FALSE, 1),
    (107, 'MISTER_PLAN', 'TRIPLE', 2, 120, 3, TRUE, 2);

INSERT INTO politica_canal_habitacion (habitacion_id, canal, reservable, motivo) VALUES
    (101, 'BOOKING', TRUE, NULL),
    (103, 'BOOKING', TRUE, NULL),
    (104, 'BOOKING', TRUE, NULL),
    (102, 'BOOKING', TRUE, NULL),
    (107, 'BOOKING', TRUE, NULL),
    (107, 'MISTER_PLAN', TRUE, NULL),
    (106, 'BOOKING', FALSE, 'Hidro solo admite reserva por contacto directo'),
    (106, 'MISTER_PLAN', FALSE, 'Hidro no tiene canal de reserva de proveedor'),
    (106, 'DIRECT', TRUE, 'Reserva únicamente por contacto directo'),
    (105, 'BOOKING', FALSE, 'Rosa no es reservable'),
    (105, 'MISTER_PLAN', FALSE, 'Rosa no es reservable'),
    (105, 'DIRECT', FALSE, 'Rosa no es reservable');

INSERT INTO politica_canal_apartamento (apartamento_id, canal, reservable, motivo) VALUES
    (2, 'BOOKING', FALSE, 'Golpeceri no es reservable'),
    (2, 'MISTER_PLAN', FALSE, 'Golpeceri no es reservable'),
    (2, 'DIRECT', FALSE, 'Golpeceri no es reservable');

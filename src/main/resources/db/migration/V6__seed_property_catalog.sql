INSERT INTO temporada_catalogo (nombre, inicio_mes, inicio_dia, fin_mes, fin_dia) VALUES
    ('ALTA', NULL, NULL, NULL, NULL),
    ('MEDIA', NULL, NULL, NULL, NULL),
    ('BAJA', NULL, NULL, NULL, NULL),
    ('ESPECIAL', 7, 15, 8, 31);

INSERT INTO alojamiento (id, tipo, nombre, descripcion) VALUES
    (1, 'HOTEL_RURAL', 'Hotel Rural La Llastra', 'Alojamiento rural de La Llastra'),
    (2, 'APARTAMENTOS', 'Golpeceri', 'Apartamento La Llastra 1 de La Llastra de Garaña'),
    (3, 'APARTAMENTOS', 'La Aldea', 'Apartamento La Llastra 2 de La Llastra de Garaña'),
    (4, 'APARTAMENTOS', 'El Corral', 'Apartamento La Llastra 3 de La Llastra de Garaña');

INSERT INTO hotel (id) VALUES (1);

INSERT INTO apartamento (id, capacidad, incremento_cuatro_personas, permite_cama_supletoria) VALUES
    (2, 4, 20.00, true),
    (3, 4, 20.00, true),
    (4, 6, 25.00, true);

INSERT INTO habitacion (id, nombre, disponible, tipo, hotel_id, permite_cama_supletoria) VALUES
    (101, 'Azul', true, 'Doble', 1, true),
    (102, 'Roja', true, 'Doble', 1, true),
    (103, 'Verde', true, 'Doble', 1, false),
    (104, 'Amarilla', true, 'Doble', 1, true),
    (105, 'Rosa', true, 'Doble', 1, false),
    (106, 'Hidro', true, 'Doble', 1, true),
    (107, 'Ducha', true, 'Doble', 1, true);

INSERT INTO precio_habitacion (habitacion_id, temporada, precio_base, cama_supletoria)
SELECT id, temporada, base_price, extra_bed
FROM (VALUES
    (101, 'ALTA', 90.00, 25.00),  (101, 'MEDIA', 80.00, 20.00),  (101, 'BAJA', 66.00, 15.00),  (101, 'ESPECIAL', 95.00, 25.00),
    (102, 'ALTA', 90.00, 25.00),  (102, 'MEDIA', 80.00, 20.00),  (102, 'BAJA', 66.00, 15.00),  (102, 'ESPECIAL', 95.00, 25.00),
    (103, 'ALTA', 90.00, 0.00),   (103, 'MEDIA', 80.00, 0.00),  (103, 'BAJA', 66.00, 0.00),   (103, 'ESPECIAL', 95.00, 0.00),
    (104, 'ALTA', 90.00, 25.00),  (104, 'MEDIA', 80.00, 20.00), (104, 'BAJA', 66.00, 15.00),  (104, 'ESPECIAL', 95.00, 25.00),
    (105, 'ALTA', 85.00, 0.00),   (105, 'MEDIA', 80.00, 0.00),  (105, 'BAJA', 66.00, 0.00),   (105, 'ESPECIAL', 90.00, 0.00),
    (106, 'ALTA', 90.00, 25.00),  (106, 'MEDIA', 80.00, 20.00), (106, 'BAJA', 66.00, 15.00),  (106, 'ESPECIAL', 95.00, 25.00),
    (107, 'ALTA', 134.00, 25.00), (107, 'MEDIA', 124.00, 20.00), (107, 'BAJA', 110.00, 15.00), (107, 'ESPECIAL', 134.00, 25.00)
) AS rates(id, temporada, base_price, extra_bed);

INSERT INTO precio_apartamento (apartamento_id, temporada, precio_noche)
SELECT id, temporada, nightly_price
FROM (VALUES
    (2, 'ALTA', 240.00), (2, 'MEDIA', 200.00), (2, 'BAJA', 180.00), (2, 'ESPECIAL', 240.00),
    (3, 'ALTA', 110.00), (3, 'MEDIA', 90.00),  (3, 'BAJA', 80.00),  (3, 'ESPECIAL', 130.00),
    (4, 'ALTA', 110.00), (4, 'MEDIA', 90.00),  (4, 'BAJA', 80.00),  (4, 'ESPECIAL', 130.00)
) AS rates(id, temporada, nightly_price);

INSERT INTO alojamiento (id, tipo, nombre, descripcion) VALUES
    (1, 'HOTEL_RURAL', 'Hotel Rural La Llastra', 'Alojamiento rural de La Llastra'),
    (2, 'APARTAMENTOS', 'Apartamento La Llastra 1', 'Apartamento de La Llastra de Garaña'),
    (3, 'APARTAMENTOS', 'Apartamento La Llastra 2', 'Apartamento de La Llastra de Garaña'),
    (4, 'APARTAMENTOS', 'Apartamento La Llastra 3', 'Apartamento de La Llastra de Garaña');

INSERT INTO hotel (id) VALUES (1);

INSERT INTO apartamento (id, disponible, capacidad, incremento_cuatro_personas, permite_cama_supletoria) VALUES
    (2, false, 4, 20.00, true),
    (3, true, 4, 20.00, true),
    (4, true, 6, 25.00, true);

INSERT INTO habitacion (id, disponible, tipo, hotel_id, permite_cama_supletoria) VALUES
    (101, true, 'Doble', 1, true),
    (102, true, 'Doble', 1, true),
    (103, true, 'Doble', 1, false),
    (104, true, 'Doble superior', 1, true),
    (105, false, 'Individual', 1, false),
    (106, true, 'Familiar', 1, true),
    (107, true, 'Familiar', 1, true);

INSERT INTO precio_habitacion (habitacion_id, temporada, precio_base, cama_supletoria)
SELECT id, temporada, base_price, extra_bed
FROM (VALUES
    (101, 'ALTA', 110.00, 25.00), (101, 'MEDIA', 95.00, 20.00), (101, 'BAJA', 80.00, 15.00),
    (102, 'ALTA', 110.00, 25.00), (102, 'MEDIA', 95.00, 20.00), (102, 'BAJA', 80.00, 15.00),
    (103, 'ALTA', 105.00, 0.00),  (103, 'MEDIA', 90.00, 0.00),  (103, 'BAJA', 75.00, 0.00),
    (104, 'ALTA', 130.00, 25.00), (104, 'MEDIA', 110.00, 20.00), (104, 'BAJA', 90.00, 15.00),
    (105, 'ALTA', 75.00, 0.00),   (105, 'MEDIA', 65.00, 0.00),   (105, 'BAJA', 55.00, 0.00),
    (106, 'ALTA', 150.00, 25.00), (106, 'MEDIA', 130.00, 20.00), (106, 'BAJA', 110.00, 15.00),
    (107, 'ALTA', 150.00, 25.00), (107, 'MEDIA', 130.00, 20.00), (107, 'BAJA', 110.00, 15.00)
) AS rates(id, temporada, base_price, extra_bed);

INSERT INTO precio_apartamento (apartamento_id, temporada, precio_noche)
SELECT id, temporada, nightly_price
FROM (VALUES
    (2, 'ALTA', 180.00), (2, 'MEDIA', 150.00), (2, 'BAJA', 120.00),
    (3, 'ALTA', 190.00), (3, 'MEDIA', 160.00), (3, 'BAJA', 130.00),
    (4, 'ALTA', 230.00), (4, 'MEDIA', 195.00), (4, 'BAJA', 160.00)
) AS rates(id, temporada, nightly_price);

CREATE TABLE guest_information_version (
    id BIGSERIAL PRIMARY KEY,
    version VARCHAR(32) NOT NULL UNIQUE,
    status VARCHAR(16) NOT NULL CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),
    published_at TIMESTAMPTZ,
    CHECK (status <> 'PUBLISHED' OR published_at IS NOT NULL)
);

CREATE UNIQUE INDEX guest_information_one_published_version_idx
    ON guest_information_version (status)
    WHERE status = 'PUBLISHED';

CREATE TABLE accommodation_fact (
    id BIGSERIAL PRIMARY KEY,
    information_version_id BIGINT NOT NULL
        REFERENCES guest_information_version (id) ON DELETE CASCADE,
    fact_key VARCHAR(80) NOT NULL,
    category VARCHAR(20) NOT NULL
        CHECK (category IN ('POLICY', 'SCHEDULE', 'SERVICE', 'TRANSPORT', 'ATTRACTION')),
    accommodation_scope VARCHAR(20) NOT NULL
        CHECK (accommodation_scope IN ('HOTEL', 'APARTMENTS', 'BOTH')),
    title_es VARCHAR(160) NOT NULL,
    title_en VARCHAR(160) NOT NULL,
    content_es TEXT NOT NULL,
    content_en TEXT NOT NULL,
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    UNIQUE (information_version_id, fact_key)
);

CREATE INDEX accommodation_fact_lookup_idx
    ON accommodation_fact (information_version_id, accommodation_scope, category, sort_order);

CREATE TABLE nearby_recommendation (
    id BIGSERIAL PRIMARY KEY,
    information_version_id BIGINT NOT NULL
        REFERENCES guest_information_version (id) ON DELETE CASCADE,
    recommendation_key VARCHAR(80) NOT NULL,
    accommodation_scope VARCHAR(20) NOT NULL
        CHECK (accommodation_scope IN ('HOTEL', 'APARTMENTS')),
    kind VARCHAR(20) NOT NULL
        CHECK (kind IN ('RESTAURANT', 'BEACH', 'ATTRACTION')),
    name VARCHAR(160) NOT NULL,
    description_es TEXT NOT NULL,
    description_en TEXT NOT NULL,
    walking_minutes SMALLINT CHECK (walking_minutes IS NULL OR walking_minutes >= 0),
    recommendation_label VARCHAR(32)
        CHECK (recommendation_label IS NULL
            OR recommendation_label IN ('HOTEL_RECOMMENDATION', 'SPECIAL_RECOMMENDATION')),
    location_context VARCHAR(160),
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    UNIQUE (information_version_id, recommendation_key)
);

CREATE INDEX nearby_recommendation_lookup_idx
    ON nearby_recommendation (information_version_id, accommodation_scope, kind, sort_order);

INSERT INTO guest_information_version (version, status, published_at)
VALUES ('2.0.0', 'PUBLISHED', CURRENT_TIMESTAMP);

INSERT INTO accommodation_fact (
    information_version_id, fact_key, category, accommodation_scope,
    title_es, title_en, content_es, content_en, sort_order
)
SELECT version_id, fact_key, category, accommodation_scope,
       title_es, title_en, content_es, content_en, sort_order
FROM (
    SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0') AS version_id,
        'minimum_stay_high_season' AS fact_key,
        'POLICY' AS category,
        'BOTH' AS accommodation_scope,
        'Estancia mínima en temporada alta' AS title_es,
        'Minimum stay in high season' AS title_en,
        'La estancia mínima en temporada alta es de 4 noches.' AS content_es,
        'The minimum stay in high season is 4 nights.' AS content_en,
        10 AS sort_order
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_pets', 'POLICY', 'HOTEL',
        'Mascotas en el hotel', 'Pets at the hotel',
        'En el hotel no se admiten mascotas.',
        'The hotel does not allow pets.',
        20
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_pets', 'POLICY', 'APARTMENTS',
        'Mascotas en los apartamentos', 'Pets in the apartments',
        'En los apartamentos se admite una mascota pequeña de menos de 7 kg.',
        'The apartments allow one small pet weighing less than 7 kg.',
        21
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'minimum_reservation_amount', 'POLICY', 'BOTH',
        'Importe mínimo de reserva', 'Minimum reservation amount',
        'No existe importe mínimo de reserva.',
        'There is no minimum reservation amount.',
        30
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'free_cancellation', 'POLICY', 'BOTH',
        'Cancelación', 'Cancellation',
        'La cancelación es gratuita.',
        'Cancellation is free.',
        31
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_check_in', 'SCHEDULE', 'HOTEL',
        'Entrada en el hotel', 'Hotel check-in',
        'La hora de llegada en el hotel es a las 15:00.',
        'Hotel check-in is at 15:00.',
        40
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_check_out', 'SCHEDULE', 'HOTEL',
        'Salida del hotel', 'Hotel check-out',
        'La hora de salida en el hotel es a las 12:00.',
        'Hotel check-out is at 12:00.',
        41
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_check_in', 'SCHEDULE', 'APARTMENTS',
        'Entrada en los apartamentos', 'Apartments check-in',
        'La hora de llegada en los apartamentos es a las 17:00.',
        'Apartments check-in is at 17:00.',
        42
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_check_out', 'SCHEDULE', 'APARTMENTS',
        'Salida de los apartamentos', 'Apartments check-out',
        'La hora de salida en los apartamentos es a las 12:00.',
        'Apartments check-out is at 12:00.',
        43
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_breakfast', 'SERVICE', 'HOTEL',
        'Desayuno del hotel', 'Hotel breakfast',
        'El hotel incluye desayuno casero; no es buffet.',
        'The hotel includes homemade breakfast; it is not a buffet.',
        50
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_breakfast', 'SERVICE', 'APARTMENTS',
        'Desayuno de los apartamentos', 'Apartments breakfast',
        'Los apartamentos no incluyen desayuno.',
        'The apartments do not include breakfast.',
        51
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_key_box', 'SERVICE', 'APARTMENTS',
        'Recogida de llaves en los apartamentos', 'Apartment key pickup',
        'Los apartamentos disponen de un cajetín con clave para obtener la llave.',
        'The apartments have a coded key box to collect the key.',
        52
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_late_arrival', 'SCHEDULE', 'HOTEL',
        'Llegadas al hotel después de las 20:00', 'Hotel arrivals after 20:00',
        'Si llegas al hotel después de las 20:00, debes ponerte en contacto con el establecimiento. '
            || 'La llegada tardía no está garantizada.',
        'If you arrive at the hotel after 20:00, you must contact the establishment. '
            || 'Late arrival is not guaranteed.',
        53
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'fiber_optic_internet', 'SERVICE', 'BOTH',
        'Conexión a internet', 'Internet connection',
        'Tanto el hotel como los apartamentos disponen de conexión de fibra óptica.',
        'Both the hotel and the apartments provide fiber-optic internet.',
        60
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'free_adjacent_parking', 'SERVICE', 'BOTH',
        'Aparcamiento', 'Parking',
        'El hotel y los apartamentos disponen de aparcamiento gratuito anexo.',
        'The hotel and the apartments provide free adjacent parking.',
        61
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_transport', 'TRANSPORT', 'HOTEL',
        'Transporte desde el hotel', 'Transport from the hotel',
        'En el pueblo hay taxis y transporte público, incluidos trenes de vía estrecha y buses de ALSA.',
        'The village has taxis and public transport, including narrow-gauge trains and ALSA buses.',
        70
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_bufones', 'ATTRACTION', 'APARTMENTS',
        'Los Bufones de Pría', 'Los Bufones de Pría',
        'Los Bufones de Pría están cerca de los apartamentos, en Garaña de Pría.',
        'Los Bufones de Pría are near the apartments in Garaña de Pría.',
        80
) facts;

INSERT INTO nearby_recommendation (
    information_version_id, recommendation_key, accommodation_scope, kind,
    name, description_es, description_en, walking_minutes, recommendation_label,
    location_context, sort_order
)
SELECT version_id, recommendation_key, accommodation_scope, kind,
       name, description_es, description_en, walking_minutes, recommendation_label,
       location_context, sort_order
FROM (
    SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0') AS version_id,
        'hotel_bar_la_central' AS recommendation_key,
        'HOTEL' AS accommodation_scope,
        'RESTAURANT' AS kind,
        'Bar La Central' AS name,
        'Bar cercano al hotel, aproximadamente a 8 minutos andando.' AS description_es,
        'A bar near the hotel, approximately an 8-minute walk away.' AS description_en,
        8 AS walking_minutes,
        NULL AS recommendation_label,
        NULL AS location_context,
        10 AS sort_order
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_restaurante_la_moria', 'HOTEL', 'RESTAURANT',
        'Restaurante La Moría',
        'Restaurante cercano al hotel, aproximadamente a 8 minutos andando.',
        'A restaurant near the hotel, approximately an 8-minute walk away.',
        8, NULL, NULL, 11
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_terraza_san_jorge', 'HOTEL', 'RESTAURANT',
        'Terraza del San Jorge',
        'Restaurante cercano al hotel, aproximadamente a 8 minutos andando.',
        'A restaurant near the hotel, approximately an 8-minute walk away.',
        8, NULL, NULL, 12
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_bar_la_caverna', 'HOTEL', 'RESTAURANT',
        'Bar La Caverna',
        'Bar cercano al hotel, aproximadamente a 8 minutos andando.',
        'A bar near the hotel, approximately an 8-minute walk away.',
        8, NULL, NULL, 13
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_micro_llagar_cuchareru', 'HOTEL', 'RESTAURANT',
        'Tienda Micro-Llagar El Cuchareru',
        'Restaurante cercano al hotel, aproximadamente a 8 minutos andando.',
        'A restaurant near the hotel, approximately an 8-minute walk away.',
        8, 'HOTEL_RECOMMENDATION', NULL, 14
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_restaurante_la_puente', 'APARTMENTS', 'RESTAURANT',
        'Restaurante La Puente',
        'Restaurante cercano para comer o cenar en los apartamentos.',
        'A restaurant near the apartments for lunch or dinner.',
        NULL, 'SPECIAL_RECOMMENDATION', NULL, 20
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_la_pumarada', 'APARTMENTS', 'RESTAURANT',
        'La Pumarada',
        'Restaurante cercano a los apartamentos.',
        'A restaurant near the apartments.',
        NULL, NULL, NULL, 21
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_el_resollu', 'APARTMENTS', 'RESTAURANT',
        'El Resollu',
        'Restaurante cercano a los apartamentos.',
        'A restaurant near the apartments.',
        NULL, NULL, NULL, 22
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_bar_la_central_la_pesa', 'APARTMENTS', 'RESTAURANT',
        'Bar La Central',
        'Bar La Central, en La Pesa, cerca de los apartamentos.',
        'Bar La Central in La Pesa, near the apartments.',
        NULL, NULL, 'La Pesa', 23
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'hotel_cuevas_del_mar', 'HOTEL', 'BEACH',
        'Cuevas del Mar',
        'Playa cercana al hotel.',
        'A beach near the hotel.',
        NULL, NULL, NULL, 30
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_guadamia', 'APARTMENTS', 'BEACH',
        'Playa de Guadamía',
        'Playa cercana a los apartamentos.',
        'A beach near the apartments.',
        NULL, NULL, NULL, 31
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_cuevas_del_mar', 'APARTMENTS', 'BEACH',
        'Cuevas del Mar',
        'También es una playa cercana a los apartamentos.',
        'It is also a beach near the apartments.',
        NULL, NULL, NULL, 32
    UNION ALL SELECT
        (SELECT id FROM guest_information_version WHERE version = '2.0.0'),
        'apartments_bufones_de_pria', 'APARTMENTS', 'ATTRACTION',
        'Los Bufones de Pría',
        'Atracción cercana a los apartamentos, en Garaña de Pría.',
        'An attraction near the apartments, in Garaña de Pría.',
        NULL, NULL, 'Garaña de Pría', 40
) recommendations;

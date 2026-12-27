UPDATE apartamento AS apartment
SET capacidad = 4
FROM alojamiento AS accommodation
WHERE apartment.id = accommodation.id
  AND LOWER(accommodation.nombre) = 'el corral'
  AND apartment.capacidad <> 4;

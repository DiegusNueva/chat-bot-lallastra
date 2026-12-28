INSERT INTO accommodation_fact (
    information_version_id, fact_key, category, accommodation_scope,
    title_es, title_en, content_es, content_en, sort_order
)
SELECT version_id,
       'smoking_policy',
       'POLICY',
       'BOTH',
       'Política sobre fumar',
       'Smoking policy',
       'Solo se puede fumar en la terraza exterior; no se permite fumar en las habitaciones del hotel ni dentro de los apartamentos.',
       'Smoking is only allowed on the outdoor terrace; smoking is not permitted in hotel rooms or inside the apartments.',
       32
FROM (
    SELECT id AS version_id
    FROM guest_information_version
    WHERE version = '2.0.0'
      AND status = 'PUBLISHED'
) current_version
WHERE NOT EXISTS (
    SELECT 1
    FROM accommodation_fact existing_fact
    WHERE existing_fact.information_version_id = current_version.version_id
      AND existing_fact.fact_key = 'smoking_policy'
);

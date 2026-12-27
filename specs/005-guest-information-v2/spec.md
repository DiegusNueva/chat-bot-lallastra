# Feature Specification: Guest Information v2

**Feature Branch**: `005-guest-information-v2`

**Created**: 2026-12-27

**Status**: Draft

**Input**: User description: "Añadir a La Llastra la información sobre estancias mínimas, mascotas, horarios de entrada y salida, desayuno, cancelación, acceso a apartamentos, llegadas tardías, fibra óptica, aparcamiento, transporte, restaurantes y playas; persistirla y preparar la versión v2.0.0 para publicar en main."

## User Scenarios & Testing

### User Story 1 - Consultar políticas y condiciones de estancia (Priority: P1)

Como huésped, quiero preguntar por las condiciones de reserva y estancia para saber si el alojamiento encaja con mis necesidades antes de reservar.

**Why this priority**: Las políticas sobre noches mínimas, mascotas, cancelación y horarios afectan directamente a la decisión de reserva y deben responderse sin ambigüedad.

**Independent Test**: Realizar preguntas independientes sobre cada política para el hotel y los apartamentos, y comprobar que la respuesta diferencia correctamente cada alojamiento y no inventa condiciones.

**Acceptance Scenarios**:

1. **Given** el huésped pregunta por la estancia mínima en temporada alta, **When** selecciona el hotel o los apartamentos, **Then** la respuesta indica que son 4 noches.
2. **Given** el huésped pregunta por mascotas, **When** selecciona el hotel, **Then** la respuesta indica que no se admiten mascotas.
3. **Given** el huésped pregunta por mascotas, **When** selecciona los apartamentos, **Then** la respuesta indica que se admite una mascota pequeña de menos de 7 kg.
4. **Given** el huésped pregunta por importe mínimo o cancelación, **When** consulta las condiciones, **Then** la respuesta indica que no existe importe mínimo de reserva y que la cancelación es gratuita.

---

### User Story 2 - Consultar servicios, horarios y llegada (Priority: P1)

Como huésped, quiero conocer los servicios incluidos y los horarios de entrada y salida para organizar mi llegada y mi estancia.

**Why this priority**: Esta información evita errores operativos y consultas repetidas, especialmente en llegadas fuera del horario habitual.

**Independent Test**: Preguntar por desayuno, horarios, acceso, llegada tardía, internet y aparcamiento para cada alojamiento.

**Acceptance Scenarios**:

1. **Given** el huésped pregunta por el desayuno del hotel, **When** solicita los servicios incluidos, **Then** se informa de que incluye desayuno casero y que no es buffet.
2. **Given** el huésped pregunta por el desayuno de los apartamentos, **When** solicita los servicios incluidos, **Then** se informa de que los apartamentos no incluyen desayuno.
3. **Given** el huésped pregunta por horarios del hotel, **When** consulta entrada y salida, **Then** se indican entrada a las 15:00 y salida a las 12:00.
4. **Given** el huésped pregunta por horarios de los apartamentos, **When** consulta entrada y salida, **Then** se indican entrada a las 17:00 y salida a las 12:00.
5. **Given** el huésped pregunta por una llegada al hotel después de las 20:00, **When** necesita instrucciones, **Then** se informa de que debe contactar con el establecimiento.
6. **Given** el huésped pregunta por los apartamentos, **When** consulta cómo recoger la llave, **Then** se informa de que existe un cajetín con clave para obtenerla.
7. **Given** el huésped pregunta por internet o aparcamiento, **When** consulta servicios comunes, **Then** se informa de fibra óptica y aparcamiento gratuito anexo en ambos alojamientos.

---

### User Story 3 - Consultar entorno, transporte y recomendaciones (Priority: P2)

Como huésped, quiero recibir recomendaciones cercanas de transporte, restaurantes y playas según el alojamiento elegido.

**Why this priority**: Las recomendaciones locales mejoran la utilidad del asistente y ayudan al huésped a planificar comidas y visitas.

**Independent Test**: Solicitar restaurantes, transporte y playas desde cada alojamiento y comprobar que las recomendaciones corresponden al entorno correcto.

**Acceptance Scenarios**:

1. **Given** el huésped pregunta por transporte desde el hotel, **When** consulta cómo desplazarse, **Then** se informa de taxis, transporte público, trenes de vía estrecha y buses de ALSA disponibles en el pueblo.
2. **Given** el huésped pregunta dónde cenar cerca del hotel, **When** solicita recomendaciones, **Then** se muestran Bar La Central, Restaurante La Moría, Terraza del San Jorge, Bar La Caverna y Tienda Micro-Llagar El Cuchareru, indicando esta última como recomendación del hotel y la proximidad aproximada de 8 minutos andando.
3. **Given** el huésped pregunta dónde comer o cenar cerca de los apartamentos, **When** solicita recomendaciones, **Then** se muestran Restaurante La Puente como recomendación especial, La Pumarada, El Resollu y Bar La Central de La Pesa.
4. **Given** el huésped pregunta por playas cercanas al hotel, **When** consulta actividades, **Then** se recomienda Cuevas del Mar.
5. **Given** el huésped pregunta por playas cercanas a los apartamentos, **When** consulta actividades, **Then** se recomiendan Guadamía y Cuevas del Mar.
6. **Given** el huésped pregunta por Los Bufones de Pría, **When** se aloja en los apartamentos, **Then** se informa de que están cerca de los apartamentos en Garaña de Pría.

---

### User Story 4 - Publicar la versión del asistente (Priority: P3)

Como responsable del producto, quiero publicar estas capacidades como la versión v2.0.0 para que los usuarios reciban la nueva información en el entorno principal.

**Why this priority**: La publicación controlada permite presentar una versión identificable, verificable y reproducible sin degradar las capacidades existentes.

**Independent Test**: Ejecutar las validaciones funcionales y de calidad, publicar la versión v2.0.0 en la rama principal y comprobar que las preguntas de las historias anteriores funcionan en el entorno publicado.

**Acceptance Scenarios**:

1. **Given** la funcionalidad está implementada y validada, **When** se publica v2.0.0, **Then** la rama principal contiene los cambios y la versión queda identificada con ese número.
2. **Given** la versión v2.0.0 está publicada, **When** se consulta cualquier dato existente de precios o disponibilidad, **Then** las respuestas anteriores siguen funcionando y las nuevas respuestas están fundamentadas.
3. **Given** una fuente de información no contiene un dato solicitado, **When** el huésped pregunta por él, **Then** el asistente lo reconoce y no fabrica una respuesta.

### Edge Cases

- Si el huésped no indica alojamiento al preguntar por una política que difiere entre hotel y apartamentos, el asistente debe pedir que lo especifique.
- Si pregunta por más de una mascota, por una mascota de 7 kg o más, o por una condición no definida, el asistente no debe ampliar la política de forma inventada y debe recomendar contactar con el establecimiento.
- Las horas deben conservarse en formato de 24 horas y distinguir entrada de salida.
- Una llegada al hotel después de las 20:00 no debe presentarse como garantizada; debe incluir la indicación de contactar con el establecimiento.
- Las recomendaciones de restaurantes y playas deben mantenerse asociadas al alojamiento correcto.
- Las respuestas en inglés deben conservar los mismos hechos y restricciones que las respuestas en español.
- La publicación no debe eliminar ni modificar las tarifas, temporadas, reglas de reserva ni respuestas de disponibilidad existentes.

## Requirements

### Functional Requirements

- **FR-001**: System MUST provide a grounded answer for the minimum stay in high season as 4 nights for the applicable accommodations.
- **FR-002**: System MUST distinguish the pet policy by accommodation: no pets at the hotel and one small pet under 7 kg in the apartments.
- **FR-003**: System MUST state that there is no minimum reservation amount and that cancellation is free.
- **FR-004**: System MUST provide separate check-in and check-out times for the hotel (15:00 / 12:00) and apartments (17:00 / 12:00).
- **FR-005**: System MUST state that hotel breakfast is homemade and not buffet, and that apartments do not include breakfast.
- **FR-006**: System MUST explain the apartment key pickup through a coded key box.
- **FR-007**: System MUST state that hotel arrivals after 20:00 require contacting the establishment and MUST NOT promise guaranteed late arrival service.
- **FR-008**: System MUST state that both accommodations provide fiber-optic internet and free adjacent parking.
- **FR-009**: System MUST provide the available hotel transport information: taxis, public transport, narrow-gauge trains and ALSA buses.
- **FR-010**: System MUST provide the accommodation-specific restaurant recommendations and identify the hotel and special recommendations supplied by the business.
- **FR-011**: System MUST provide the accommodation-specific nearby beach information and the proximity of Los Bufones de Pría to the apartments.
- **FR-012**: System MUST persist the supplied facts as versioned catalog information so that they remain available after application restart and can be updated without changing unrelated price or availability data.
- **FR-013**: System MUST associate each fact with the hotel, apartments, both accommodations, or a named nearby place as applicable.
- **FR-014**: System MUST answer natural-language questions about these facts through the existing versioned chat API and include the catalog source attribution.
- **FR-015**: System MUST preserve the existing price calculation, catalog, booking-policy and availability behavior while adding the new facts.
- **FR-016**: System MUST respond in the guest's requested language while preserving the exact numeric, temporal and eligibility constraints.
- **FR-017**: System MUST return a safe, honest fallback when the requested fact is absent or cannot be confirmed.
- **FR-018**: System MUST publish the completed capability as product version v2.0.0 only after automated tests, security checks and deployment validation pass.

### Key Entities

- **Accommodation Fact**: A curated statement about a service, policy, schedule or operational condition, associated with one or both accommodations, language, category, and version.
- **Nearby Recommendation**: A named restaurant, beach, transport option or attraction associated with an accommodation, with optional walking-time, recommendation label or location context.
- **Information Version**: The identifiable release of the curated guest information, including v2.0.0 and its effective publication state.

## Success Criteria

### Measurable Outcomes

- **SC-001**: At least 100% of the supplied facts in FR-001 through FR-011 are returned correctly in dedicated acceptance scenarios for both supported languages.
- **SC-002**: At least 95% of representative natural-language questions about the new facts receive a grounded catalog answer on the first request; the remaining cases receive an explicit clarification or safe fallback.
- **SC-003**: 0 responses in the acceptance suite invent a pet limit, cancellation condition, late-arrival guarantee, restaurant association, beach association or transport option not present in the curated facts.
- **SC-004**: Existing price, reservation-policy and availability regression tests remain green with no reduction in their previous passing behavior.
- **SC-005**: After publication, a new application instance and a restarted application return the same curated facts without requiring manual re-entry.
- **SC-006**: The v2.0.0 release can be identified unambiguously from the main product version and its release metadata.
- **SC-007**: 100% of successful answers for the new catalog facts include the catalog source attribution and no internal implementation details.

## Assumptions

- The supplied facts are authoritative for v2.0.0 and may be shown to guests without additional legal or operational qualification.
- “Cancelación gratuita” is treated as a guest-facing policy without inventing a deadline or penalty exception that was not supplied.
- “Estancia mínima en temporada alta” applies to both the hotel and apartments unless the business later provides an accommodation-specific exception.
- Times are local property times and are displayed as 24-hour values.
- No exact distance is invented for restaurants, beaches or transport where the user supplied only an approximate walking time or no distance.
- The existing guest session, language selection, source-attribution and safe-fallback behavior remains the surrounding product contract.
- The release is promoted to the main branch only after the existing CI and deployment gates pass; changes to unrelated infrastructure are out of scope.

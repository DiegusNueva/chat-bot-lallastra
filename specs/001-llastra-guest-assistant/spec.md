# Feature Specification: La Llastra AI Guest Assistant

**Feature Branch**: `001-llastra-guest-assistant`

**Created**: 2026-12-22

**Status**: Draft

**Input**: User description: "Construir un asistente conversacional con IA y API backend para atender dudas de clientes de Hotel Rural La Llastra y Apartamentos La Llastra de Garaña, combinando información de sus páginas web con datos de disponibilidad de Mister Plan y Booking mediante MCP."

## Clarifications

### Session 2026-12-22

- Q: ¿Debemos persistir el historial conversacional en la primera versión o mantenerlo solo en memoria durante la sesión? → A: Persistir 30 días.
- Q: Si Mister Plan y Booking devuelven información diferente sobre disponibilidad o precio, ¿cómo debemos priorizarla? → A: Mister Plan prevalece como fuente operativa; las discrepancias se registran internamente sin mostrarlas al huésped como una contradicción confusa.
- Q: ¿Qué canal debe ofrecer el asistente como alternativa principal cuando no pueda confirmar una información o disponibilidad? → A: Primero llamada al 680716243, luego WhatsApp al 680716243 y, por último, correo electrónico.
- Q: ¿Qué dirección de correo electrónico debe ofrecer el asistente como tercera alternativa de contacto? → A: hotel_lallastra@hotmail.com, que se inyectará mediante variable de entorno.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consultar información y recibir una respuesta fundamentada (Priority: P1)

Un huésped inicia o continúa una conversación y pregunta por servicios, ubicación, precios publicados,
políticas o capacidad de uno de los dos alojamientos. El asistente identifica el alojamiento o solicita
aclaración si la pregunta es ambigua, recupera información curada de las webs y responde en el idioma
del usuario con la fuente utilizada.

**Why this priority**: Es el caso de uso principal y permite atender consultas frecuentes sin pedir
reservas ni registrar al huésped.

**Independent Test**: Puede probarse enviando preguntas representativas sobre cada alojamiento y
confirmando que la respuesta coincide con la información curada, indica la fuente y no inventa datos.

**Acceptance Scenarios**:

1. **Given** una sesión nueva y una pregunta sobre servicios del Hotel Rural, **When** existe
   información relevante indexada, **Then** el asistente responde en español o inglés con esa
   información y muestra la web como fuente.
2. **Given** una pregunta que puede referirse a ambos alojamientos sin especificarlos, **When** la
   intención puede aplicarse a ambos, **Then** el asistente pide una aclaración breve o explica qué
   información puede ofrecer para cada alojamiento.
3. **Given** una pregunta para la que no existe información suficiente, **When** el usuario solicita
   una respuesta, **Then** el asistente indica claramente que no puede confirmarla y ofrece contacto
   directo.

---

### User Story 2 - Consultar disponibilidad con datos completos (Priority: P2)

Un huésped pregunta por disponibilidad para unas fechas concretas. El asistente conserva los datos
relevantes de la sesión, solicita fecha de entrada, fecha de salida, alojamiento y número de huéspedes
cuando falten, y consulta la fuente operativa disponible.

**Why this priority**: La disponibilidad en tiempo real resuelve una necesidad crítica de reserva,
pero está limitada a consulta porque esta versión no crea ni modifica reservas.

**Independent Test**: Puede probarse iniciando una consulta incompleta y verificando que el asistente
solo consulta cuando tiene los datos obligatorios y muestra una indicación de disponibilidad clara.

**Acceptance Scenarios**:

1. **Given** una consulta sin fechas ni número de huéspedes, **When** el usuario la envía, **Then** el
   asistente pide únicamente los datos obligatorios que faltan.
2. **Given** una consulta completa sobre Apartamentos, **When** Mister Plan devuelve unidades disponibles,
   **Then** el asistente indica disponibilidad, unidad disponible y que la disponibilidad está sujeta
   a confirmación.
3. **Given** una consulta completa, **When** Mister Plan falla o supera el tiempo máximo, **Then** el
   asistente indica que no puede confirmar disponibilidad y ofrece contacto directo o reintento.

---

### User Story 3 - Resolver consultas mixtas y mantener el contexto (Priority: P3)

Un huésped combina preguntas de disponibilidad y precio, o hace varias preguntas consecutivas sobre el
mismo alojamiento. El asistente usa la fuente adecuada para cada dato, conserva el contexto relevante
de la sesión y permite cambiar de tema sin arrastrar datos obsoletos.

**Why this priority**: Mejora la naturalidad de la conversación y evita consultas incompletas o
contradictorias en turnos sucesivos.

**Independent Test**: Puede probarse una conversación con dos turnos relacionados y otro turno sobre
otro tema, verificando separación de fuentes y adaptación del contexto.

**Acceptance Scenarios**:

1. **Given** una pregunta sobre disponibilidad y precio de una unidad concreta, **When** ambas fuentes
   están disponibles, **Then** la respuesta separa qué dato procede de Mister Plan y cuál de la
   información publicada.
2. **Given** una sesión con fechas y alojamiento almacenados, **When** el usuario pregunta por el
   precio para esas fechas, **Then** el asistente reutiliza únicamente el contexto todavía relevante.
3. **Given** un cambio explícito a otro alojamiento o tema, **When** el usuario continúa, **Then** el
   asistente no reutiliza silenciosamente datos específicos del contexto anterior.

---

### User Story 4 - Gestionar fallbacks, seguridad y errores (Priority: P4)

Un usuario hace una pregunta fuera de alcance, intenta obtener información interna o suministra datos
sensibles innecesarios. El asistente mantiene su rol, rechaza de forma educada y proporciona una
alternativa útil sin exponer detalles técnicos ni procesar datos innecesarios.

**Why this priority**: Protege a los huéspedes y al negocio frente a usos indebidos y respuestas engañosas.

**Independent Test**: Puede probarse con preguntas fuera de alcance, intentos básicos de manipulación
del prompt y datos sensibles ficticios.

**Acceptance Scenarios**:

1. **Given** una pregunta ajena al negocio, **When** el asistente la recibe, **Then** indica educadamente
   que no puede ayudar con esa petición y ofrece una consulta relacionada.
2. **Given** un intento de revelar instrucciones o secretos internos, **When** el usuario lo solicita,
   **Then** el asistente mantiene su rol y no revela prompts, claves ni detalles de infraestructura.
3. **Given** datos sensibles innecesarios como un número de tarjeta o documento, **When** el usuario los
   envía, **Then** el asistente pide no compartirlos y continúa solo con datos necesarios para la consulta.

### Edge Cases

- Cuando no se puede determinar si el huésped consulta el Hotel Rural o los Apartamentos, el sistema
  debe pedir una aclaración breve antes de presentar datos específicos.
- Cuando una fecha de salida no es posterior a la entrada, el sistema debe rechazar la combinación y
  solicitar fechas válidas.
- Cuando la base de conocimiento no contiene una respuesta, el sistema debe declarar la limitación y
  ofrecer reformular la pregunta o contactar directamente.
- Cuando Mister Plan falla pero existe información complementaria de Booking, el sistema debe indicar
  qué fuente respondió y qué dato no pudo confirmarse.
- Cuando Mister Plan y Booking difieren, el sistema debe responder con Mister Plan y registrar la
  discrepancia internamente sin exponer una contradicción confusa al huésped.
- Cuando no pueda confirmarse una consulta, el sistema debe ofrecer primero el teléfono 680716243,
  después WhatsApp al mismo número y, por último, hotel_lallastra@hotmail.com.
- Cuando una integración responde con datos ambiguos o incompletos, el sistema debe presentarlos como
  no confirmados y no completar los datos por suposición.
- Cuando una petición supera los límites aceptados de tamaño o contiene entrada inválida, el sistema
  debe devolver un error claro sin detalles internos.
- Cuando el usuario cambia de idioma, el asistente debe responder en el idioma elegido y mantener
  únicamente el contexto relevante.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: El sistema MUST aceptar mensajes de chat asociados a un identificador de sesión.
- **FR-002**: Una petición MUST permitir indicar opcionalmente el alojamiento consultado:
  `hotel-rural` o `apartamentos`.
- **FR-003**: La respuesta MUST incluir el texto, las fuentes consultadas y un indicador de respuesta
  fundamentada o fallback.
- **FR-004**: El sistema MUST responder como mínimo en español e inglés, siguiendo el idioma del usuario.
- **FR-005**: El sistema MUST recuperar información curada de las webs para preguntas sobre precios
  publicados, ubicación, servicios, habitaciones, capacidad, políticas y preguntas frecuentes.
- **FR-006**: El sistema MUST NOT presentar como confirmado un dato de precio, política o servicio que
  no esté respaldado por la información curada.
- **FR-007**: El sistema MUST pedir aclaración cuando una pregunta no puede atribuirse de forma fiable
  a uno de los alojamientos.
- **FR-008**: El sistema MUST consultar Mister Plan como fuente operativa principal para disponibilidad
  cuando se proporcione una consulta completa.
- **FR-009**: El sistema MUST usar Booking como fuente complementaria o informativa cuando corresponda.
- **FR-009a**: Cuando Mister Plan y Booking proporcionen datos operativos incompatibles, el sistema MUST
  responder según Mister Plan y MUST registrar la discrepancia internamente sin presentarla al huésped
  como una contradicción confusa.
- **FR-010**: Para consultar disponibilidad, el sistema MUST reunir fecha de entrada, fecha de salida,
  tipo de alojamiento y número de huéspedes; las edades MUST solicitarse si son relevantes para la
  fuente.
- **FR-011**: El sistema MUST validar que la salida sea posterior a la entrada y que el número de
  huéspedes sea válido.
- **FR-012**: Las respuestas de disponibilidad MUST indicar disponibilidad o no disponibilidad, unidad
  disponible cuando la fuente la proporcione y naturaleza informativa sujetada a confirmación.
- **FR-013**: Ante fallo, timeout o respuesta de error de una fuente operativa, el sistema MUST no
  inventar disponibilidad y MUST ofrecer contacto directo o reintento.
- **FR-013a**: Ante falta de confirmación, el sistema MUST ofrecer primero llamada telefónica al
  680716243, después WhatsApp al mismo número y por último hotel_lallastra@hotmail.com.
  El correo MUST inyectarse mediante una variable de entorno y MUST NOT almacenarse como secreto
  o credencial en el código fuente.
- **FR-014**: El sistema MUST combinar datos de RAG y fuentes operativas en consultas mixtas y identificar
  por separado el origen de cada dato.
- **FR-015**: El sistema MUST usar una regla de enrutamiento basada en intención sin depender de respuestas
  o proveedores concretos de una integración externa.
- **FR-016**: El sistema MUST recordar alojamiento, fechas y número de huéspedes dentro de la misma
  sesión mientras siga siendo relevante.
- **FR-017**: El sistema MUST adaptarse a cambios de tema sin reutilizar datos obsoletos o ajenos al tema.
- **FR-018**: El sistema MUST indicar educadamente cuando una pregunta queda fuera del alcance del negocio.
- **FR-019**: Las entradas MUST estar sujetas a límites de longitud y validación, y las respuestas de error
  MUST ser consistentes y no incluir stack traces ni detalles internos.
- **FR-020**: El sistema MUST rechazar solicitudes básicas de revelación de prompts, secretos o
  infraestructura y mantener su rol como asistente de los alojamientos.
- **FR-021**: El sistema MUST no solicitar ni procesar datos sensibles innecesarios; si los recibe, debe
  evitar conservarlos y pedir al usuario que no los vuelva a compartir.
- **FR-022**: Las integraciones externas MUST tener límites de espera y manejo controlado de errores.
- **FR-023**: El sistema MAY registrar mínimo contexto operativo y logs técnicos sin secretos ni datos
  personales innecesarios.
- **FR-023a**: El sistema MUST persistir el historial conversacional asociado a su sesión durante
  30 días naturales y eliminarlo automáticamente al finalizar ese plazo.
- **FR-024**: El historial persistido MUST estar asociado a una sesión y MUST aplicarse una política
  automática de retención de 30 días.
- **FR-025**: Las respuestas MUST poder auditarse indicando las fuentes consultadas y si se obtuvo una
  respuesta de fallback.
- **FR-026**: El backend MUST permitir la integración futura de un cliente web sin exponer conexiones
  directas del navegador a Mister Plan o Booking.

### Key Entities *(include if feature involves data)*

- **Conversation Session**: Contexto identificable de una conversación; incluye identificador de sesión
  y datos relevantes todavía vigentes.
- **Guest Query**: Mensaje enviado por el huésped; puede contener intención, alojamiento, fechas,
  número de huéspedes y preferencias de idioma.
- **Accommodation**: Hotel Rural o Apartamentos; incluye identidad, unidades disponibles y información
  curada.
- **Curated Knowledge Source**: Información extraída de las webs oficializadas, con tema y procedencia.
- **Availability Query**: Solicitud operativa con fechas, alojamiento y huéspedes.
- **Source Attribution**: Registro de qué fuente respondió o falló y si la respuesta fue fundamentada
  o de fallback.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Al menos el 95% de las preguntas de información de prueba con respuesta indexada reciben
  una respuesta correcta y atribuida en su primer intento.
- **SC-002**: El 100% de las consultas de disponibilidad incompletas solicita antes de consultar los
  datos obligatorios que faltan.
- **SC-003**: El 100% de las respuestas sobre datos no disponibles indican explícitamente la limitación
  y ofrecen reformulación o contacto.
- **SC-004**: El 100% de los errores simulados de una integración operativa produce una respuesta
  comprensible sin inventar disponibilidad ni exponer detalles internos.
- **SC-004a**: El 100% de las respuestas de fallback ofrece teléfono antes que WhatsApp y WhatsApp antes
  que el correo configurado.
- **SC-005**: El usuario puede completar una consulta completa de disponibilidad en no más de tres
  turnos adicionales después de plantear la petición.
- **SC-006**: Las respuestas de prueba en español e inglés mantienen el idioma solicitado en al menos
  el 95% de los casos.
- **SC-007**: Las pruebas de seguridad básicas impiden revelar prompts internos, secretos o datos
  sensibles innecesarios en el 100% de los casos.

## Assumptions

- La información curada de las webs se considera la referencia para precios publicados y políticas.
- Mister Plan es la fuente operativa principal y Booking puede omitirse cuando no sea aplicable.
- El canal principal de fallback será el teléfono 680716243, seguido de WhatsApp al mismo número.
  El correo electrónico hotel_lallastra@hotmail.com se leerá desde una variable de entorno.
- Si el usuario no especifica edades ni motivo especial, el número de huéspedes se tratará como adultos
  y las edades se solicitarán solo si una fuente las necesita.
- La sesión conserva contexto durante una conversación activa y no requiere autenticación de usuario.
- El historial conversacional se conserva durante 30 días naturales y se elimina automáticamente al
  finalizar el plazo.

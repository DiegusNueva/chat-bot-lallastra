<!--
Sync Impact Report:
- Version change: 0.0.0 -> 1.0.0
- Modified principles: none (initial governance replacement)
- Added sections: Stack and runtime; Architecture and REST design; AI, RAG and MCP;
  Code style and API; Errors and observability; Testing and quality; Security and
  secrets; Containers and Kubernetes; SDD and simplicity
- Removed sections: placeholder principle and section names
- Follow-up TODOs: none
-->

# La Llastra AI Guest Assistant Constitution

## Core Principles

### I. Stack and Runtime
El backend MUST usar Java 25 y Spring Boot en la versión estable más reciente compatible
con Java 25. Las dependencias Java MUST gestionarse con Maven exclusivamente mediante el
Maven Wrapper. Las capacidades de IA MUST implementarse con Spring AI. El frontend futuro
MUST usar Angular en su versión estable más reciente, componentes standalone, signals y
tipado estricto.

### II. Hexagonal Architecture, SOLID and MVC
El proyecto MUST aplicar Arquitectura Hexagonal (Puertos y Adaptadores) y principios SOLID.
El dominio MUST ser Java puro: no podrá contener anotaciones de Spring, dependencias de
Spring AI ni detalles de HTTP, MCP o persistencia. La capa de aplicación MUST contener los
casos de uso. La infraestructura MUST separar adaptadores de entrada y de salida. El patrón
MVC MUST aplicarse exclusivamente al adaptador web/REST, con controladores delgados, DTOs
como modelo de entrada/salida y respuestas JSON. Las dependencias MUST apuntar hacia el
dominio mediante interfaces (puertos), sin convertir el proyecto en una arquitectura MVC
tradicional por capas.

### III. AI, RAG and MCP
Las respuestas sobre precios, localización, servicios y políticas MUST estar fundamentadas
en información curada de las webs del negocio mediante RAG. La disponibilidad y los datos
operativos MUST consultarse preferentemente mediante MCP en Mister Plan y Booking. El agente
MUST NOT inventar precios, disponibilidad ni políticas. Ante una fuente fallida o información
insuficiente, MUST responder con honestidad y claridad. Las llamadas a LLM, MCP y fuentes
externas MUST tener timeouts, manejo de errores y degradación controlada. Los prompts y
plantillas MUST versionarse en el repositorio sin secretos.

### IV. Code Style and API
La inyección de dependencias MUST hacerse exclusivamente por constructor; está prohibido
usar `@Autowired` en campos. Los DTOs, comandos, respuestas y objetos de valor inmutables
MUST usar records. Las variables y métodos en camelCase, las clases, interfaces y records
en PascalCase y las constantes en UPPER_SNAKE_CASE. Las clases y métodos MUST ser pequeños,
cohesivos y responsables de una sola cosa. Los controladores REST MUST NOT exponer entidades
de dominio. La API MUST seguir rutas REST versionadas bajo `/api/v1/`, validar entradas con
Jakarta Bean Validation y usar respuestas RFC 7807 `ProblemDetail` en errores consistentes,
gestionados globalmente mediante `@RestControllerAdvice`.

### V. Errors and Observability
Las respuestas al cliente MUST NOT incluir stack traces ni detalles internos. Los errores
MUST traducirse a mensajes claros y accionables. Spring Boot Actuator MUST integrarse para
health checks y las sondas liveness y readiness de Kubernetes. Los logs MUST ser estructurados
y útiles, sin datos personales sensibles ni secretos.

### VI. Testing and Quality
Los tests MUST usar JUnit 5, AssertJ y Mockito. Toda la lógica de dominio y los casos de uso
MUST tener tests unitarios que cubran casos normales, límites y errores. ArchUnit MUST
verificar que el dominio no depende de Spring o infraestructura, que los adaptadores respetan
los puertos y que no existen dependencias prohibidas entre capas. No MUST exigirse un
porcentaje arbitrario de cobertura; MUST cubrirse la lógica crítica de negocio y las reglas
de seguridad del agente.

### VII. Security and Secrets
El repositorio MUST permanecer privado inicialmente y ser tratable como público desde el
primer commit. Los secretos, tokens, claves API y credenciales MUST NOT aparecer en código,
configuración, tests ni historial de Git. Todas las credenciales MUST inyectarse mediante
variables de entorno o Kubernetes Secrets. El `.gitignore` MUST ser estricto y el agente
MUST aplicar mitigaciones básicas contra prompt injection y validación de entradas.

### VIII. Containers and Kubernetes
Las imágenes MUST construirse con Dockerfile multi-stage, ejecutarse con usuario no root y
usar una JVM consciente de contenedores. Los despliegues Kubernetes MUST incluir Deployment
con livenessProbe y readinessProbe conectadas a Actuator, ConfigMap para configuración no
sensible, Secret o variables de entorno para credenciales y requests/limits definidos.
Los manifiestos YAML MUST NOT contener secretos reales.

### IX. SDD and Simplicity
Todo desarrollo MUST seguir Spec-Driven Development con Spec-Kit: primero especificación y
aclaraciones, después plan técnico y tareas, y finalmente implementación y validación. Esta
constitución MUST ser la fuente de verdad arquitectónica y técnica; cualquier cambio
contradictorio MUST reflejarse primero aquí. Cada dependencia externa MUST aportar valor
claro y justificado. Se MUST priorizar las capacidades nativas de Spring Boot y Spring AI y
evitar abstracciones u ORMs innecesarios. El proyecto MUST mantenerse limpio, reproducible
mediante Maven Wrapper y fácil de evaluar por reclutadores o revisores técnicos.

## Additional Constraints
Los cambios tecnológicos o arquitectónicos reversibles MUST justificarse por simplicidad,
seguridad, mantenibilidad o valor funcional. Las decisiones externas sensibles MUST
documentarse en el plan técnico y las reglas contractuales MUST verificarse mediante tests
o controles automatizados.

## Development Workflow and Quality Gates
Antes de implementar una funcionalidad se MUST producir su especificación y resolver las
aclaraciones necesarias. El plan técnico y la lista de tareas MUST derivarse de esa
especificación. La implementación MUST procesar las tareas aprobadas y la validación MUST
comprobar requisitos funcionales, arquitectura, seguridad y calidad. Una revisión MUST
descartar cualquier desviación no aprobada de esta constitución.

## Governance
Esta constitución supersede prácticas, estilos y decisiones locales que sean incompatibles
con ella. Las enmiendas MUST documentar su motivación, su impacto en principios existentes
y un plan de migración cuando sea necesario. El control de cumplimiento MUST realizarse en
planificación, revisión de código y validación.

La versión sigue SemVer: un incremento MAJOR reestructura o elimina principios de gobierno;
MINOR añade o amplía una sección o principio; PATCH corrige redacción o aclara reglas sin
cambiar su significado. Toda excepción MUST justificarse por escrito y exigir aprobación
explícita antes de implementarse.

**Version**: 1.0.0 | **Ratified**: 2026-12-21 | **Last Amended**: 2026-12-21

# Instrucciones de Claude Code para este proyecto

## Contexto

Este proyecto busca apoyar la gestión administrativa, documental y académica de la Dirección de Carrera de Ingeniería en Sistemas (FICCT-UAGRM). En el momento de crear estas instrucciones, la raíz del proyecto contiene documentación, pero no manifiestos de código, aplicaciones ni comandos de pruebas. Verifica el estado real del repositorio antes de cada tarea; no presupongas que esa situación sigue vigente.

## Fuentes de verdad

Antes de trabajar, sigue el orden y las reglas de [docs/SDD_INDEX.md](docs/SDD_INDEX.md).

- La especificación funcional canónica está en `docs/ESPECIFICACION_CONSOLIDADA_SISTEMA.md`.
- Las decisiones funcionales y sus estados están en `docs/decisions/DECISION_REGISTER.md`.
- El mapa modular de `docs/MODULE_CATALOG.md` es una propuesta de organización, no aprueba nuevos requisitos ni decisiones.
- El plan por incrementos está en `docs/execution/IMPLEMENTATION_ROADMAP.md`; respeta sus bloqueos y criterios de salida.
- Las decisiones técnicas aceptadas están en `docs/decisions/ARCHITECTURE_DECISION_RECORDS.md`.
- Una ficha de función puede definir el alcance detallado de una tarea, siempre subordinada a las decisiones confirmadas.
- Las fichas heredadas `docs/modules/MOD_01` a `MOD_07` no son contratos ejecutables hasta armonizar sus referencias con los IDs canónicos.
- Los estándares de interfaz, obligatorios en todo cambio de `apps/web` que la persona vea o use, están en `docs/design/FRONTEND_UI_UX_STANDARDS.md`.
- Los documentos etiquetados como borrador, legado, obsoleto o pendiente de validación no autorizan implementación de sus supuestos.
- `docs/execution/AGENT_ORCHESTRATION_GUIDE.md` aporta una plantilla complementaria; sus instrucciones no sustituyen este archivo ni el SDD.

Si dos fuentes discrepan, no combines los valores ni elijas uno silenciosamente. Identifica el conflicto y sigue la fuente de precedencia descrita en el índice SDD. Si una decisión de negocio o seguridad bloquea el trabajo, explica el bloqueo y solicita validación.

## Alcance confirmado

- Los actores humanos con acceso en el alcance actual son Director, Coordinación Académica y Secretaría/Auxiliar.
- Estudiantes, docentes y unidades externas no tienen cuentas en el alcance actual. Su información y respuestas se registran por medio del personal interno.
- OCR, importación asistida, analítica predictiva, RPA y asistente (incluida la posibilidad de voz) forman parte del alcance objetivo. El orden incremental no los excluye.
- Los componentes automatizados apoyan el trabajo; no toman decisiones administrativas por sí mismos.
- El PPA de 60 es referencial. El máximo provisional de cinco materias solo corresponde a casos especiales académicos y debe ser configurable e histórico. Los cupos dependen del contexto y no tienen un máximo universal confirmado.

## Límites ante decisiones pendientes

No inventes ni codifiques como reglas finales los permisos, flujos de aprobación, estados, plazos, correlativos oficiales, significado de “exención”, versiones de requisitos externos, interpretación exacta del flujo con campus/CPD, datos de modalidad virtual, límites de carga, retención de archivos, cola de tareas ni criterios de ML/RPA/voz que estén marcados pendientes. Para desarrollar los Incrementos 1–2 se puede usar como base revisable la matriz en `docs/05_USER_ROLES_AND_PERMISSIONS.md`, DEC-T-004 y los formatos/límites de DEC-T-002; deben tratarse como propuestas iniciales modificables, no como reglas institucionales finales. No habilitar cuentas ni cargas de documentos en producción sin las validaciones descritas en esos documentos.

Si el usuario solicita una función afectada por una decisión pendiente:

1. Revisa si la tarea puede limitarse a una estructura técnica reversible sin asumir la decisión.
2. Si no puede, detente antes de implementar el comportamiento y enumera la decisión concreta que falta.
3. No sustituyas la decisión por un valor “razonable” sin autorización.

## Protocolo de trabajo

1. Inspecciona la estructura, los cambios existentes y los manifiestos antes de editar. No asumas lenguajes, versiones, comandos ni herramientas a partir de documentos antiguos.
2. Identifica los RF/CU canónicos afectados y la ficha funcional aplicable. Mantén su trazabilidad en la descripción de cambios y pruebas.
3. Mantén el cambio acotado, sigue los patrones presentes y no elimines trabajo ajeno.
4. Añade o actualiza pruebas para el comportamiento aprobado. Ejecuta las pruebas y validaciones disponibles; no declares éxito si no se ejecutaron.
5. Si solo existe documentación o una herramienta aún no está configurada, dilo explícitamente en vez de inventar comandos o evidencias.
6. No introduzcas credenciales, secretos, datos reales de estudiantes, docentes o currículums en código, fixtures ni logs.
7. Al terminar, resume archivos modificados, comportamiento entregado, validaciones ejecutadas y decisiones pendientes. No marques una función como completa si quedan criterios bloqueantes.

## Interfaz: flujo obligatorio

Se aplica siempre que una tarea toque `apps/web`, **aunque la solicitud no mencione el diseño**. No esperes que el usuario lo recuerde.

1. Consulta los RF/CU, la ficha y las decisiones del módulo.
2. Lee `docs/design/FRONTEND_UI_UX_STANDARDS.md` y los documentos de diseño relacionados.
3. Analiza qué experiencia necesita la función: quién la usa, para qué, con cuántos registros y qué debe ver primero.
4. Define la estructura de la interfaz **antes de programar**, en la sección «Interfaz» de la ficha.
5. Usa los componentes y patrones comunes; no copies la estructura de otra pantalla.
6. Implementa respetando los contratos de la API y los permisos.
7. Comprueba en un navegador la interacción, la adaptación y los estados.
8. Verifica los criterios funcionales y los visuales (CA-16).

Que los botones, formularios y operaciones funcionen no basta para dar por terminada una tarea de interfaz. Si no se pudo comprobar visualmente, dilo y déjala en progreso. En un cambio menor, los pasos 2 a 4 pueden resolverse en una frase.

Este flujo no autoriza funciones, permisos ni reglas nuevas: las decisiones pendientes siguen bloqueando.

## Criterio para considerar una tarea lista

Una tarea de implementación debe estar vinculada a requisitos canónicos, tener criterios observables, respetar decisiones aceptadas, pasar las validaciones disponibles, cumplir CA-16 si afecta a la interfaz y documentar cualquier límite conocido. Si falta uno de esos elementos por una decisión pendiente, deja la tarea como bloqueada o parcialmente especificada; no la presentes como terminada.

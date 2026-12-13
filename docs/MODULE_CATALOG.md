# Catálogo propuesto de módulos funcionales

**Estado:** propuesta de organización para validar con Dirección y Coordinación.  
**Propósito:** agrupar requisitos y casos de uso en áreas coherentes para análisis, especificación e implementación.  
**Fuente normativa:** [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md).  
**Decisiones pendientes:** [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md).

Este catálogo organiza el alcance funcional, pero no aprueba reglas pendientes ni establece por sí solo el orden de construcción. Los módulos son límites funcionales y no implican que cada uno deba convertirse en un microservicio, equipo o despliegue separado.

## 1. Mapa general

| Código | Módulo | Propósito | Requisitos y casos relacionados | Estado del alcance |
|---|---|---|---|---|
| MOD-01 | Acceso, usuarios y auditoría | Controlar el acceso del personal interno, administrar cuentas según política aprobada y conservar trazabilidad. | RF-01, RF-02, RF-03, RF-04; CU-01, CU-02, CU-03, CU-04 | Mecanismo de sesión aceptado; perfiles y administración de cuentas propuestos en DEC-F-011/DEC-T-004; transferencia de autoridad pendiente. |
| MOD-02 | Correspondencia y seguimiento | Registrar oficios recibidos/emitidos, actuaciones, respuestas, reiterativas y fechas de seguimiento. | RF-05, RF-06, RF-07, RF-08; CU-05, CU-07, CU-08 | Necesidad confirmada; campos, vocabulario y permisos por completar. |
| MOD-03 | Documentos y expedientes digitales | Conservar documentos originales, metadatos y relaciones con oficios, solicitudes y otros registros. | RF-06, RF-24; CU-06 | Abstracción de almacenamiento aceptada; hay formatos/límites iniciales propuestos en DEC-T-002. Retención y respaldos deben validarse antes de producción. |
| MOD-04 | Solicitudes y trámites estudiantiles | Registrar solicitudes recibidas por el personal, requisitos, observaciones, decisiones humanas, derivaciones y resultados externos; incluye exención de pruebas CUP/PSA como tipo de trámite provisional. | RF-09, RF-10, RF-11, RF-12, RF-13; CU-09, CU-10, CU-11, CU-12, CU-13, CU-34 | Proceso identificado; elegibilidad de exención, versiones de requisitos y pasos por tipo requieren validación. |
| MOD-05 | Casos especiales académicos y parámetros | Recibir solicitudes, registrar materias y parámetros; apoyar su revisión con una lista ordenable por PPA, sin seleccionar ni rechazar automáticamente. Los cupos no se registran (2026-12-12). | RF-14, RF-15, RF-16; CU-14, CU-15, CU-16 | Se reciben solicitudes sin umbral automático de PPA 60; orden y decisión final requieren revisión humana. |
| MOD-06 | Planificación y oferta académica | Gestionar la oferta por periodo basada en una malla y catálogos de materias/docentes; grupos, sesiones horarias, capacidad y versiones históricas. | RF-17, RF-18; CU-17, CU-18 | Se separa del plan curricular versionado (MOD-08); usar oferta previa como referencia sin sobrescribirla. Oferta virtual de Sistemas no se activa hasta resolver DEC-F-010. |
| MOD-07 | Mesas, cursos y actividades académicas | Diferenciar la programación/lista de inscripción de mesa examinadora, la solicitud individual de mesa extraordinaria y la solicitud/aprobación de curso de verano. | RF-19; CU-19 | El ejemplo de comunicado aporta campos de referencia para una lista revisable; plantilla/canal oficial, elegibilidad, permisos y flujos completos siguen pendientes (DEC-F-017). |
| MOD-08 | Planes de estudio y migraciones | Administrar versiones de mallas por carrera: materias, ubicación semestral, electivas, prerrequisitos, visualización del plan, migraciones y equivalencias aprobadas. | RF-20; CU-18, CU-20 | La fuente oficial, la lógica de electivas/prerrequisitos y el alcance de carreras requieren validación; conservar versiones anteriores. |
| MOD-09 | Directorio y cobertura docente | Mantener el directorio mínimo versionado de docentes activos como fuente de asignación; registrar asignaciones y necesidades de cobertura por interinato, suplencia o año sabático, vinculadas a periodo/materia/grupo y evidencia. | RF-17; CU-18 | El directorio activo requiere fuente institucional y permisos por validar. No inferir empleo vigente desde un CV o una oferta histórica; no sustituye RR.HH. |
| MOD-10 | Postulantes docentes y currículums | Mantener campañas con fechas, postulaciones, documentos y resultados comunicados con protección reforzada, separado del directorio de docentes activos. | RF-21; CU-21 | Carga manual de PDF por Dirección, sin integrar correo; acceso al CV completo solo Dirección como política inicial. No automatizar selección ni alta como docente activo. |
| MOD-11 | POA y seguimiento institucional | Almacenar POAs y seguimiento disponible, comparar gestiones y generar reportes sin reemplazar el cálculo contable. | RF-22; CU-22 | Alcance confirmado; formatos, campos y acceso pendientes. |
| MOD-12 | Memoria institucional | Mantener registros de titulados, trabajos/investigaciones, pasantías, trabajo dirigido, talleres, asistentes y certificados digitales. | RF-23; CU-23 | Flujo inicial de evento con formulario/QR y certificado por email; validar datos necesarios, asistencia y envío. |
| MOD-13 | OCR e importación asistida | Extraer y preparar datos de documentos e informes solicitados al CPD para revisión y validación humana; conservar el original. | RF-24, RF-25, RF-26, RF-28; CU-24, CU-25, CU-27 | No asumir integración con CPD ni con el sistema mencionado como “ANSI”; primero obtener formatos autorizados. |
| MOD-14 | Búsqueda documental y estructurada | Buscar registros y texto OCR validado según permisos; enlazar cada resultado con su fuente. | RF-27; CU-26 | Búsqueda autorizada en alcance. Asistente/voz retirados por DEC-F-025. |
| MOD-15 | Alertas operativas, predictivas y atención | Presentar alertas de reglas operativas y, si los datos/evaluación lo permiten, señales predictivas consultivas; registrar atención humana. | RF-08, RF-29, RF-30; CU-07, CU-28, CU-29 | Operativas en alcance; predictivas priorizadas para Incremento 7, sujetas a evaluación de datos, incertidumbre y límites. |
| MOD-16 | Reportes, dashboard y analítica | Producir reportes/exportaciones autorizadas, dashboard interno de indicadores agregados y análisis predictivo consultivo. | RF-30, RF-33; CU-29, CU-30 | Dashboard y analítica predictiva planificados para Incremento 7; fuentes, permisos, modelo y criterios deben verificarse. |
| MOD-17 | Automatización robótica de procesos (RPA) | Módulo retirado del alcance del sistema. | RF-31; CU-31, CU-32 | No implementar por DEC-F-025; ID conservado solo para trazabilidad histórica. |

### Notas de límites funcionales

- MOD-04 registra la gestión interna y respuestas externas; campus y CPD no son usuarios del sistema en el alcance actual. CUP (cursos y exámenes) y PSA (examen directo) son vías de ingreso a la universidad, no estados del trámite.
- MOD-05 se mantiene separado de otros trámites especiales. El límite provisional de cinco materias no se extiende a otros procesos.
- MOD-06 administra la oferta por periodo; MOD-08 conserva la malla versionada. Una materia de la malla no implica que se oferte en cada periodo.
- MOD-09 contiene el directorio de docentes activos y cobertura; MOD-10 gestiona postulantes y campañas. No inferir empleo desde postulaciones ni duplicar CV en el directorio.
- La modalidad presencial/virtual puede representarse extensiblemente, pero el flujo virtual de Sistemas queda bloqueado por DEC-F-010.
- MOD-07 no debe confundirse con MOD-12: mesas y cursos siguen un proceso académico/CPD; talleres y certificados se gestionan como eventos institucionales. Para mesas examinadoras, el sistema prepara información para un comunicado/lista, pero la inscripción ordinaria permanece en CPD y no se verifican elegibilidad ni cupos de CPD sin una fuente autorizada.
- MOD-13 puede reutilizar MOD-03 para archivos y MOD-14 para búsqueda. La extracción no convierte automáticamente sus resultados en datos oficiales.
- MOD-15 puede presentar alertas predictivas basadas en MOD-16 solo cuando sean evaluables y explicables; son consultivas y no alteran decisiones ni datos.
- El dashboard MOD-16 presenta agregados con fuente, periodo y fecha de actualización visibles, aplica autorización backend y no expone CV ni datos personales.
- MOD-17 y el asistente de MOD-14 están fuera del alcance por DEC-F-025; no planificar su implementación ni infraestructura.

## 2. Capacidades transversales

Estas capacidades pueden ser componentes compartidos por varios módulos; no tienen que convertirse en módulos de negocio separados:

| Capacidad transversal | Módulos que la usan | Decisiones/condiciones |
|---|---|---|
| Identidad y autorización | Todos los módulos con operaciones protegidas | Mecanismo de sesión aceptado; matriz fija inicial y alta/baja de cuentas propuestas en DEC-F-011/DEC-T-004, pendientes de validación operativa antes de producción. |
| Confidencialidad de postulantes | MOD-10 | Propuesta inicial de acceso al CV completo solo por Dirección; la autorización final y retención deben validarse. |
| Auditoría e historial | MOD-01–MOD-17, según sensibilidad de la operación | Definir eventos, acceso y retención; principio en RNF-06 y RNF-07. |
| Gestión de archivos y metadatos | MOD-02–MOD-05, MOD-10–MOD-13 | Interfaz/proveedor local definidos en ADR-012; formatos y límites iniciales propuestos en DEC-T-002. Retención, destino/responsable de respaldos y restauración requieren validación. |
| Catálogos y parámetros con vigencia | MOD-04–MOD-09 | Mantener origen, vigencia e historial cuando aplique; no asumir permisos de edición. |
| Alertas y notificaciones internas | MOD-02, MOD-04–MOD-07, MOD-15–MOD-16 | Definir reglas, destinatarios, canales y frecuencia; sin envío externo implícito. Alertas predictivas consultivas en Incremento 7. |
| Reportes y exportación | MOD-05, MOD-06, MOD-08, MOD-10–MOD-12, MOD-16 | Respetar autorización y protección de datos; métricas y formatos por validar. |
| Ejecución de trabajos largos | MOD-13, MOD-16 | Exponer estado/error; mecanismo durable y reintentos pendientes en DEC-T-003. |

## 3. Trazabilidad inversa por áreas mencionadas

| Área funcional identificada en entrevistas/aclaraciones | Módulo propuesto | Situación |
|---|---|---|
| Gestión y seguimiento de documentos | MOD-02 y MOD-03 | Identificada; plazo, correlativo y almacenamiento no deben asumirse. |
| Casos especiales académicos | MOD-05 | Identificado; límite de cinco provisional/configurable e historial requerido. |
| Cambios de carrera, carrera paralela, cambio de residencia y exención de pruebas CUP/PSA | MOD-04 | Significado de exención aclarado; elegibilidad y requisitos oficiales por validar. |
| POA | MOD-11 | Almacenar, comparar y reportar; no reemplazar cálculo contable. |
| Planificación semestral | MOD-06 | Identificada; pasos de aprobación pendientes. |
| Mesas examinadoras, curso de verano y mesa extraordinaria | MOD-07 | Flujos distintos descritos; hasta dos materias para mesa extraordinaria es provisional; confirmar documentos y autorizaciones. |
| Materias, grupos, cupos y materias compartidas | MOD-06 y MOD-07 | Identificados; capacidad contextual, sin máximo global de cupos. |
| Interinato, suplencia y año sabático | MOD-09 | Propuesta de registro de cobertura/ausencia con estados simples configurables, historial y respaldo; no reemplaza designaciones de RR.HH. |
| Migración de estudiantes a plan nuevo | MOD-08 | Identificada; equivalencias aprobadas deben ser fuente externa/autorizada. |
| Talleres, asistencia y certificados digitales | MOD-12 | Se describe formulario/QR con nombre, registro, celular y correo; validar minimización de datos y envío de certificados. |
| Modalidad virtual | MOD-06 | Hay conflicto: aclaración anterior la incluye, reunión indica que Sistemas no la administra actualmente y podría retirarse. Modelar extensiblemente; alcance funcional pendiente. |
| Titulados | MOD-12 | Identificados; campos y evidencias por confirmar. |
| Informes CPD, OCR e importación | MOD-13 | Informes se solicitan según necesidad; no se confirmó entrega regular en formatos tabulares/PDF. Obtener muestras autorizadas. |
| Predicción y alertas | MOD-15 y MOD-16 | Alertas operativas y predicción deben distinguirse; no hay umbrales ML aprobados. |
| Asistente, voz y automatización RPA | — | Retirados por DEC-F-025; RF-31/RF-32 y CU-31–CU-33 se conservan solo para trazabilidad histórica. |

## 4. Dependencias funcionales orientativas

Las dependencias expresan datos/capacidades que suelen necesitarse; no fijan secuencia ni tecnología.

1. MOD-01 aporta identidad, permisos y auditoría a todos los demás módulos.
2. MOD-03 aporta conservación y relaciones documentales a MOD-02, MOD-04, MOD-05, MOD-10, MOD-11, MOD-12 y MOD-13.
3. MOD-04 y MOD-05 pueden registrar procesos distintos y relacionarse con MOD-02/MOD-03; no deben compartir reglas o estados sin validación.
4. MOD-08 define la malla/estructura curricular; MOD-06 es la oferta concreta de grupos por periodo. No confundir semestre sugerido de una materia con el periodo académico en que realmente se abre.
5. MOD-09 ofrece docentes activos como referencia; MOD-10 conserva candidatos/CV y campañas. La oferta histórica no prueba por sí sola el estado laboral vigente.
6. MOD-06 depende de MOD-08, MOD-09 y del calendario oficial. Las advertencias de choque de horario/capacidad son consultivas.
7. El directorio interno de estudiantes es una mejora futura para enlazar solicitudes de MOD-04/MOD-05; definirlo después de cerrar Incremento 3 sin reescribir ahora sus registros ni formularios.
8. MOD-13 depende de acceso autorizado a archivos de MOD-03; MOD-14 solo consulta datos a través de funciones autorizadas.
9. MOD-15 puede recibir eventos de correspondencia, trámites y otras áreas; MOD-16 no debe ejecutar las acciones que recomienda.
10. MOD-15/16 dependen de datos consistentes y autorizados de módulos operativos; las predicciones se suprimen si no existe evidencia suficiente. MOD-17 y el asistente no forman parte del alcance vigente.

## 5. Preguntas que aún requieren validación

1. ¿Se confirma la exclusión de la oferta virtual de Sistemas en la primera versión, considerando el posible retiro estimado hacia 2028?
2. ¿Qué formularios y documentos oficiales autorizan la exención de CUP/PSA y la mesa extraordinaria?
3. ¿Qué datos mínimos de postulante puede consultar Secretaría/Coordinación sin acceder al CV completo?
4. ¿Los certificados de talleres se generan/entregan desde el sistema o solo se archiva el registro y certificado?
5. ¿Cuáles requisitos de trámites son obligatorios institucionales y cuáles pueden añadirse/quitarse localmente?
6. ¿Cuál es el nombre correcto del sistema transcrito como “ANSI”, y está autorizada alguna integración?
7. ¿Qué tipos de ausencia/cobertura docente deben registrar Dirección y cuáles son responsabilidad exclusiva de RR.HH.?
8. ¿Cuál es la fuente y versión oficialmente vigente de la malla de Ingeniería en Sistemas y qué otras carreras se incluyen?
9. ¿Qué semántica tienen las flechas de prerrequisitos y cómo se completan/contabilizan las materias electivas?
10. ¿Qué sistema/catálogo define los periodos 1/2 y cuándo debe permitirse sugerirlos automáticamente desde una fecha?
11. ¿Qué fuente institucional identifica docentes activos y qué datos/permisos se requieren para el directorio?
12. ¿El maestro de oferta cubre toda FICCT o solo asignaturas/grupos de alcance de la Carrera de Sistemas? ¿Qué fuente confirma cada oferta?

Las respuestas deben incorporarse primero al registro de decisiones y después reflejarse en este mapa y en las fichas detalladas.

## 6. Próximo paso recomendado

Cerrar y validar el Incremento 3 antes de iniciar la implementación del Incremento 4. Luego seguir la secuencia propuesta en [FEAT-ACAD-001](./modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md): MOD-08 malla, MOD-09 directorio docente, MOD-06 oferta por periodo y MOD-07 servicios relacionados. La ficha de correspondencia [FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md](./modules/FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md) describe un recorrido separado y no sustituye este catálogo.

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
| MOD-05 | Casos especiales académicos y parámetros | Recibir solicitudes, registrar materias/PPA, parámetros y cupos; apoyar comparación al cierre sin seleccionar ni rechazar automáticamente. | RF-14, RF-15, RF-16; CU-14, CU-15, CU-16 | Se reciben solicitudes sin umbral automático de PPA 60; orden y decisión final requieren revisión humana. |
| MOD-06 | Planificación y oferta académica | Gestionar periodos, materias ofertadas, grupos, horarios, docentes, capacidad y planificación histórica; mantener modalidad extensible. | RF-17, RF-18; CU-17, CU-18 | Planificación identificada; la oferta virtual de Sistemas está en conflicto de alcance y no se habilita hasta resolver DEC-F-010. |
| MOD-07 | Mesas, cursos y actividades académicas | Diferenciar programación de mesa examinadora, solicitud individual de mesa extraordinaria y solicitud/aprobación de curso de verano. | RF-19; CU-19 | Hay flujos iniciales descritos en DEC-F-017; formatos, pasos completos y evidencias oficiales pendientes. |
| MOD-08 | Planes de estudio y migraciones | Registrar planes, migraciones de estudiantes y equivalencias aprobadas con periodo y observaciones. | RF-20; CU-20 | Capacidad identificada; catálogos y reglas de equivalencia requieren fuente autorizada. |
| MOD-09 | Cobertura y trayectoria docente | Registrar asignaciones y necesidades de cobertura por interinato, suplencia o año sabático, vinculadas a periodo/materia/grupo y evidencia recibida. | RF-17; CU-18 | Propuesta inicial con estados simples y configurables; no toma decisiones de designación ni sustituye RR.HH. |
| MOD-10 | Postulantes docentes y currículums | Mantener convocatorias, postulaciones, documentos y resultados de designación con protección reforzada. | RF-21; CU-21 | Carga manual y acceso al CV completo solo para Dirección como política inicial; los permisos de datos mínimos se validan antes de producción. |
| MOD-11 | POA y seguimiento institucional | Almacenar POAs y seguimiento disponible, comparar gestiones y generar reportes sin reemplazar el cálculo contable. | RF-22; CU-22 | Alcance confirmado; formatos, campos y acceso pendientes. |
| MOD-12 | Memoria institucional | Mantener registros de titulados, trabajos/investigaciones, pasantías, trabajo dirigido, talleres, asistentes y certificados digitales. | RF-23; CU-23 | Flujo inicial de evento con formulario/QR y certificado por email; validar datos necesarios, asistencia y envío. |
| MOD-13 | OCR e importación asistida | Extraer y preparar datos de documentos e informes solicitados al CPD para revisión y validación humana; conservar el original. | RF-24, RF-25, RF-26, RF-28; CU-24, CU-25, CU-27 | No asumir integración con CPD ni con el sistema mencionado como “ANSI”; primero obtener formatos autorizados. |
| MOD-14 | Búsqueda y asistente de consulta | Buscar registros y texto validado; ofrecer consultas de solo lectura vinculadas a sus fuentes y permisos. | RF-27, RF-32; CU-26, CU-33 | Búsqueda estructurada identificada; asistente objetivo; búsqueda semántica y voz requieren especificación adicional. |
| MOD-15 | Alertas operativas y atención | Presentar alertas por reglas operativas y registrar su atención humana. | RF-08, RF-29; CU-07, CU-28 | Fechas de seguimiento por oficio aclaradas; otras reglas, destinatarios y canales pendientes. |
| MOD-16 | Analítica descriptiva y predictiva | Producir reportes estadísticos y análisis consultivo de demanda/cupos sin modificar decisiones ni planificación. | RF-30, RF-33; CU-29, CU-30 | Reportes en alcance; variables, datos, métodos y criterios predictivos pendientes. |
| MOD-17 | Automatización asistida (RPA) | Ejecutar procesos autorizados de consolidación o preparación de resultados con bitácora, revisión y errores visibles. | RF-31; CU-31, CU-32 | Capacidad objetivo; procesos, autonomía, permisos, herramienta e idempotencia pendientes. |

### Notas de límites funcionales

- MOD-04 registra la gestión interna y respuestas externas; campus y CPD no son usuarios del sistema en el alcance actual. CUP (cursos y exámenes) y PSA (examen directo) son vías de ingreso a la universidad, no estados del trámite.
- MOD-05 se mantiene separado de otros trámites especiales. El límite provisional de cinco materias no se extiende a otros procesos.
- MOD-06 administra oferta y planificación. La modalidad presencial/virtual debe ser extensible en los datos, pero el flujo de oferta virtual de Sistemas queda bloqueado por DEC-F-010.
- MOD-09 organiza la dimensión de asignaciones/cobertura docente; MOD-10 gestiona postulaciones y currículums. No duplicar expedientes ni exponer datos sensibles por defecto.
- MOD-07 no debe confundirse con MOD-12: mesas y cursos siguen un proceso académico/CPD; talleres y certificados se gestionan como eventos institucionales.
- MOD-13 puede reutilizar MOD-03 para archivos y MOD-14 para búsqueda. La extracción no convierte automáticamente sus resultados en datos oficiales.
- MOD-15 distingue alertas operativas de MOD-16, que contiene analítica predictiva/descriptiva. Una alerta generada por una predicción sigue siendo consultiva.
- MOD-17 es automatización supervisada; generar un borrador no equivale a aprobar, firmar o enviar una comunicación.

## 2. Capacidades transversales

Estas capacidades pueden ser componentes compartidos por varios módulos; no tienen que convertirse en módulos de negocio separados:

| Capacidad transversal | Módulos que la usan | Decisiones/condiciones |
|---|---|---|
| Identidad y autorización | Todos los módulos con operaciones protegidas | Mecanismo de sesión aceptado; matriz fija inicial y alta/baja de cuentas propuestas en DEC-F-011/DEC-T-004, pendientes de validación operativa antes de producción. |
| Confidencialidad de postulantes | MOD-10 | Propuesta inicial de acceso al CV completo solo por Dirección; la autorización final y retención deben validarse. |
| Auditoría e historial | MOD-01–MOD-17, según sensibilidad de la operación | Definir eventos, acceso y retención; principio en RNF-06 y RNF-07. |
| Gestión de archivos y metadatos | MOD-02–MOD-05, MOD-10–MOD-13 | Interfaz/proveedor local definidos en ADR-012; formatos y límites iniciales propuestos en DEC-T-002. Retención, destino/responsable de respaldos y restauración requieren validación. |
| Catálogos y parámetros con vigencia | MOD-04–MOD-09 | Mantener origen, vigencia e historial cuando aplique; no asumir permisos de edición. |
| Alertas y notificaciones internas | MOD-02, MOD-04–MOD-07, MOD-15–MOD-17 | Definir reglas, destinatarios, canales y frecuencia; sin envío externo implícito. |
| Reportes y exportación | MOD-05, MOD-06, MOD-08, MOD-10–MOD-12, MOD-16 | Respetar autorización y protección de datos; métricas y formatos por validar. |
| Ejecución de trabajos largos | MOD-13, MOD-16, MOD-17 | Exponer estado/error; mecanismo durable y reintentos pendientes en DEC-T-003. |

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
| Asistente, voz y automatización RPA | MOD-14 y MOD-17 | Parte del alcance objetivo; acciones, herramientas y límites de datos pendientes. |

## 4. Dependencias funcionales orientativas

Las dependencias expresan datos/capacidades que suelen necesitarse; no fijan secuencia ni tecnología.

1. MOD-01 aporta identidad, permisos y auditoría a todos los demás módulos.
2. MOD-03 aporta conservación y relaciones documentales a MOD-02, MOD-04, MOD-05, MOD-10, MOD-11, MOD-12 y MOD-13.
3. MOD-04 y MOD-05 pueden registrar procesos distintos y relacionarse con MOD-02/MOD-03; no deben compartir reglas o estados sin validación.
4. MOD-06 y MOD-08 son fuentes potenciales para MOD-09 y MOD-16, sujeto a calidad y disponibilidad de datos.
5. MOD-13 depende de acceso autorizado a archivos de MOD-03; MOD-14 solo consulta datos a través de funciones autorizadas.
6. MOD-15 puede recibir eventos de correspondencia, trámites y otras áreas; MOD-16 no debe ejecutar las acciones que recomienda.
7. MOD-17 se integra mediante operaciones autorizadas y auditables; no accede irrestrictamente a bases de datos.

## 5. Preguntas que aún requieren validación

1. ¿Se confirma la exclusión de la oferta virtual de Sistemas en la primera versión, considerando el posible retiro estimado hacia 2028?
2. ¿Qué formularios y documentos oficiales autorizan la exención de CUP/PSA y la mesa extraordinaria?
3. ¿Qué datos mínimos de postulante puede consultar Secretaría/Coordinación sin acceder al CV completo?
4. ¿Los certificados de talleres se generan/entregan desde el sistema o solo se archiva el registro y certificado?
5. ¿Cuáles requisitos de trámites son obligatorios institucionales y cuáles pueden añadirse/quitarse localmente?
6. ¿Cuál es el nombre correcto del sistema transcrito como “ANSI”, y está autorizada alguna integración?
7. ¿Qué tipos de ausencia/cobertura docente deben registrar Dirección y cuáles son responsabilidad exclusiva de RR.HH.?

Las respuestas deben incorporarse primero al registro de decisiones y después reflejarse en este mapa y en las fichas detalladas.

## 6. Próximo paso recomendado

Validar los límites y nombres de módulos con Dirección y Coordinación. Luego asignar responsable y prioridad, y especificar cada módulo en una ficha trazable a RF/CU. La ficha de correspondencia [FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md](./modules/FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md) es una ficha de función inicial, no un sustituto de este catálogo.

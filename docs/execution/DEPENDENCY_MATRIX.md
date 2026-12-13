# Matriz de Dependencias Funcionales

## 1. Propósito

Esta matriz orienta el orden de integración del plan de [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md). No define tecnología, despliegue ni reglas de negocio. Los módulos son áreas funcionales del [catálogo](../MODULE_CATALOG.md), no microservicios.

## 2. Dependencias entre incrementos

| Incremento / módulos | Necesita previamente | Habilita |
|---|---|---|
| Decisiones de arranque | Validación de permisos iniciales, stack/versiones, autenticación, archivos y herramientas | Esqueleto reproducible y pruebas automáticas |
| MOD-01 Acceso/auditoría | Decisiones de arranque | Autorización trazable para todo módulo y protección inicial de postulantes |
| MOD-02 Correspondencia + MOD-03 Documentos | MOD-01, decisión de almacenamiento de archivos | Oficios, expedientes y documentos enlazables; base de OCR/importación futura |
| MOD-04 Solicitudes/trámites + MOD-05 Casos especiales | MOD-01, MOD-03, catálogos y ventanas versionadas | Flujos humanos y registro de resultados externos; entrada a reportes/alertas. Un directorio interno de estudiantes para enlazar solicitudes es una mejora posterior al cierre del Incremento 3, no una dependencia del trabajo actual |
| MOD-08 Planes de estudio y migraciones | MOD-01 y fuente curricular oficial | Malla por carrera y versión, materias por semestre, electivas, prerrequisitos y visualización; alimenta MOD-06 y migraciones MOD-04/MOD-05 |
| MOD-09 Directorio y cobertura docente | MOD-01 y fuente institucional validada de docentes activos | Catálogo de docentes elegibles para asignación y registro de coberturas; no sustituye RR.HH. |
| MOD-06 Planificación y oferta académica | MOD-01, MOD-08, MOD-09 y calendario académico/periodos autorizados | Ofertas históricas por periodo con grupos, docentes, sesiones horarias y capacidad contextual; apoya MOD-04/MOD-05 después de completar Incremento 3 |
| MOD-07 Mesas/cursos | MOD-08 para seleccionar materias; MOD-06/MOD-09 como referencias disponibles para programar sesiones/docentes; calendario y autorizaciones de autoridades | Programación y borrador revisable de lista de mesa examinadora, además de procesos diferenciados de mesa extraordinaria y curso de verano. La inscripción sigue en CPD |
| MOD-10 Postulantes docentes | MOD-01, MOD-03, permiso reforzado de CV y campañas definidas | Convocatorias y postulaciones manuales con confidencialidad; conversión a MOD-09 solo tras confirmación institucional |
| MOD-11 POA + MOD-12 Memoria institucional | MOD-01, MOD-03 y definición de campos mínimos | Comparaciones, historial y reportes institucionales |
| MOD-13 OCR/importación | MOD-03, contrato de archivos, muestras autorizadas por formato | Texto y datos candidatos sujetos a revisión |
| MOD-14 Búsqueda documental/estructurada | Índices de datos autorizados; para documentos, MOD-13 validado | Búsqueda de fuentes y texto OCR validado, respetando permisos |
| MOD-15 Alertas operativas/predictivas | Fechas/estados de MOD-02, MOD-04, MOD-05, MOD-06; para señales predictivas, MOD-16 y datos/evaluación adecuados | Avisos internos explicables y registro de atención humana |
| MOD-16 Reportes, dashboard y analítica | Datos consistentes/autorizados de módulos operativos y permisos de exportación; evaluación temporal para predicción | Estadísticas descriptivas, dashboard agregado y alertas/estimaciones predictivas consultivas |
| MOD-17 RPA | Retirado del alcance por DEC-F-025; no tiene dependencias activas | No implementar; conservar ID solo para trazabilidad |

## 3. Dependencias transversales

| Capacidad compartida | Dependencia/decisión asociada |
|---|---|
| Identidad y autorización backend | DEC-F-011, DEC-F-012 y DEC-T-004 |
| Auditoría e historial | RNF-06, RNF-07 y ADR-003; eventos y retención por especificar |
| Archivos y acceso | Abstracción y almacenamiento fuera de DB en volumen local definidos por ADR-012; formatos/límites iniciales y retención/respaldo según DEC-T-002 |
| Estados por proceso | DEC-F-022; sin máquina universal ni editor de workflows en V1 |
| Trabajos largos y errores | MOD-13 OCR/importación y MOD-16 reportes/analítica cuando excedan una consulta interactiva; DEC-T-003 |
| Integración externa | DEC-F-021 y autorización; sistema “ANSI” no identificado |

## 4. Reglas de precedencia

- Los módulos pueden desarrollarse en paralelo solo si sus contratos y decisiones están acordados y no comparten archivos con cambios conflictivos.
- Para datos del CPD, campus, Consejo, correo oficial o “ANSI”, la dependencia externa se modela como envío/recepción manual hasta aprobación de integración.
- MOD-08 define la malla/estructura curricular; MOD-06 es la oferta concreta de grupos por periodo. No confundir semestre sugerido de una materia con el periodo académico en que realmente se abre.
- MOD-09 ofrece docentes activos como referencia; MOD-10 conserva candidatos/CV y campañas. La oferta histórica no prueba por sí sola el estado laboral vigente.
- MOD-06 depende de MOD-08, MOD-09 y del calendario oficial. Las advertencias de choque de horario/capacidad son consultivas.
- MOD-07 puede reutilizar materias de MOD-08 y datos de MOD-06/MOD-09 para preparar una mesa examinadora, pero no determina elegibilidad ni registra la inscripción de estudiantes; confirmar esos extremos con Dirección/CPD.
- El directorio interno de estudiantes es una dependencia futura para enlazar solicitudes de MOD-04/MOD-05; definirlo después de cerrar Incremento 3 sin reescribir ahora sus registros ni formularios.
- El fallo de OCR/importación/analítica no bloquea la operación manual. RPA, asistente y voz están fuera del alcance por DEC-F-025.
- Un módulo no consume datos sensibles de otro sin permiso explícito y verificado en backend.
- La precedencia no convierte una función de fase posterior en descartada del alcance objetivo.

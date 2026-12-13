# Índice y reglas del paquete SDD

## Propósito

Este índice define qué documentos debe seguir una persona o agente de IA y cómo resolver discrepancias. La documentación está en consolidación; los documentos marcados como borrador no constituyen contratos de implementación.

## Jerarquía de fuentes

1. **Alcance y requisitos funcionales canónicos:** [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md). Los RF-01–RF-33, RNF-01–RNF-18 y CU-01–CU-34 de ese documento son los únicos identificadores normativos actuales.
2. **Decisiones funcionales:** [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md). Un elemento `Pendiente` no es una regla; uno `Provisional` solo aplica en el alcance explícito que indica el registro.
3. **Organización de módulos:** [MODULE_CATALOG.md](./MODULE_CATALOG.md). Es una propuesta de agrupación; no crea requisitos ni cambia la fuente canónica.
4. **Especificación detallada de una función:** ficha en `docs/modules/` o el documento de función que el índice señale. Una ficha no puede anular una decisión confirmada.
5. **Decisiones técnicas:** [ARCHITECTURE_DECISION_RECORDS.md](./decisions/ARCHITECTURE_DECISION_RECORDS.md). Solo los ADR con estado `Aceptado` son vinculantes.
6. **Principios técnicos generales:** [00_PROJECT_CONSTITUTION.md](./00_PROJECT_CONSTITUTION.md), subordinado a las decisiones aceptadas y al registro funcional. Las listas de herramientas/versiones señaladas como candidatas no están aprobadas.
7. **Estándares de interfaz:** [FRONTEND_UI_UX_STANDARDS.md](./design/FRONTEND_UI_UX_STANDARDS.md). De lectura obligatoria antes de cualquier trabajo en `apps/web`; define la presentación y no crea requisitos ni cambia reglas de negocio.
8. **Arquitectura, API y modelo de datos:** documentos de arquitectura, [02_API_CONTRACTS.md](./02_API_CONTRACTS.md) y [01_DOMAIN_AND_DATABASE.md](./01_DOMAIN_AND_DATABASE.md). Los últimos dos son borradores y no deben convertirse directamente en migraciones o código.
9. **Prácticas de ingeniería:** documentos de `docs/execution/`. Cualquier instrucción heredada que contradiga una fuente superior queda anulada.

## Estado de los documentos

| Documento | Uso actual |
|---|---|
| `ESPECIFICACION_CONSOLIDADA_SISTEMA.md` | Fuente funcional; contiene el catálogo canónico de RF, RNF y CU, el alcance y las preguntas abiertas. Las bases de correspondencia documentadas como provisionales no sustituyen la validación institucional. |
| `decisions/DECISION_REGISTER.md` | Registro de decisiones de negocio y técnicas, con estado, fuente, responsable y efecto. Las referencias externas sirven como comparación, no como aprobación normativa para UAGRM. |
| `MODULE_CATALOG.md` | Mapa propuesto de módulos, capacidades transversales, trazabilidad y puntos de validación; MOD-17/RPA está retirado del alcance por DEC-F-025. |
| `modules/FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md` | Ficha de correspondencia con base operativa provisional autorizada para desarrollo, referencias comparativas y validaciones institucionales aún pendientes; no es una política aprobada por UAGRM. |
| `modules/FEAT_SOL_001_SOLICITUDES_Y_CASOS_ESPECIALES.md` | Ficha del Incremento 3 (MOD-04/MOD-05), v0.3: temporadas de recepción y alcance implementado en desarrollo, interfaz, cinco reglas provisionales y pendientes; no es política aprobada. |
| `modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md` | Alcance del Incremento 4: malla curricular versionada, directorio docente, oferta por periodo, vista horaria y propuesta revisable para programación/lista de mesa examinadora; ejemplos solo orientativos y decisiones pendientes identificadas. |
| `modules/FEAT_POST_001_CONVOCATORIAS_Y_POSTULANTES.md` | Primer recorrido del Incremento 5 (MOD-10): convocatorias, postulaciones y CV PDF solo para Dirección, separados del directorio docente; decisiones pendientes identificadas. No es política aprobada. |
| `modules/FEAT_DOC_001_OCR_Y_BUSQUEDA_DOCUMENTAL.md` | Primer recorrido del Incremento 6 (MOD-13/MOD-14): OCR local de adjuntos de correspondencia, revisión humana y búsqueda de texto validado; importador del CPD bloqueado por falta de muestras autorizadas. No es política aprobada. |
| `modules/FEAT_ANA_001_ALERTAS_REPORTES_Y_TABLERO.md` | Ficha del Incremento 7 (MOD-15/MOD-16): reglas de alerta, reportes, tablero, permisos provisionales e interfaz; estimaciones de demanda bloqueadas por DEC-T-006. No es política aprobada. |
| `ai/EVALUACION_DATOS_PREDICCION.md` | Inventario y evaluación de los datos para predecir demanda (2026-12-13): no hay datos suficientes ni evaluación temporal posible. |
| `modules/MOD_01` a `MOD_07` | Fichas técnicas heredadas con referencias RF/CU y detalles candidatos que no siempre coinciden con el catálogo canónico. No usarlas como contratos hasta armonizarlas. Sus secciones de frontend (`web-client`) son solo antecedentes. |
| `03_REQUIREMENTS_SPECIFICATION.md` | Índice SRS y trazabilidad; no mantiene un segundo catálogo independiente. |
| `06_USE_CASES_AND_WORKFLOWS.md` | Casos CU con los mismos IDs y nombres canónicos; diagramas solo ilustrativos salvo que estén validados. |
| `05_USER_ROLES_AND_PERMISSIONS.md` | Matriz inicial propuesta: Director administra cuentas/configuración crítica; Coordinación conserva capacidad operativa amplia; Secretaría/Auxiliar registra, consulta, da seguimiento y reporta. Validar detalles por operación antes de producción. |
| `USER_GUIDE_SPEC.md` | Esqueleto del futuro manual; no contiene instrucciones operativas hasta que los flujos estén implementados y validados. |
| `01_DOMAIN_AND_DATABASE.md`, `02_API_CONTRACTS.md` | Diseños de dominio y API por aprobar; no son contratos ejecutables. |
| `execution/IMPLEMENTATION_ROADMAP.md` | Plan por incrementos con tareas y criterios de salida; no fija fechas ni tecnologías pendientes. |
| `execution/DEPENDENCY_MATRIX.md` | Dependencias funcionales orientativas para ordenar la integración. |
| `execution/ACCEPTANCE_CRITERIA.md` | Criterios iniciales; los derivados de la reunión requieren validación formal antes de producción. |
| `execution/IMPLEMENTATION_TRACKER.md` | Estado y backlog actual; actualizar al completar una tarea real. |
| `decisions/DECISION_REGISTER.md` — DEC-F-025 | Cambio de alcance del 2026-12-13: Incremento 7 incluye dashboard y analítica/alertas predictivas; RPA, asistente y voz quedan fuera. |
| `design/FRONTEND_UI_UX_STANDARDS.md` | **Vigente y obligatorio para el frontend:** flujo de trabajo, identidad visual, componentes, patrones y lista de revisión visual (CA-16). |
| `design/NAVIGATION_AND_LAYOUT.md` | Vigente: estructura general y barra lateral. |
| `design/UI_UX_GUIDELINES.md`, `design/COMPONENTS_AND_DESIGN_SYSTEM.md` | Sustituidos por los estándares de interfaz; solo remiten a ellos. |
| `architecture/ARCHITECTURE_REACT_TS.md` | Vigente: arquitectura real de `apps/web` (ADR-014). |
| `architecture/`, `decisions/ARCHITECTURE_DECISION_RECORDS.md` | Arquitectura objetivo y decisiones técnicas; los documentos arquitectónicos son propuestas subordinadas a los ADR aceptados y DEC-F-025, que retira RPA/asistente/voz. |
| `execution/AGENT_ORCHESTRATION_GUIDE.md` | Plantilla complementaria para asignar trabajo a agentes; las instrucciones del proyecto están en `CLAUDE.md`. |
| Copias de documentos con sufijo `_md.md` | Legados/obsoletos; no usar como instrucciones vigentes. |
| `cat_logo_de_requisitos_y_casos_de_uso.md` | Catálogo histórico; conservar como antecedente, no usar sus IDs ni reglas. |

## Regla de trazabilidad

Cada ficha de implementación debe indicar los RF y CU canónicos que cubre, las decisiones que aplica, criterios de aceptación y pruebas. Si incluye pantallas, debe contener además la sección «Interfaz» definida en los estándares, escrita antes de programar. Si una ficha descubre una contradicción o una decisión pendiente, se actualiza primero el registro correspondiente; no se crea un ID paralelo.

## Estado del repositorio

Desde el 2026-12-07 existe el esqueleto del Incremento 0: `apps/api` (Spring Boot/Java 21), `apps/web` (React/TypeScript/Vite), `compose.yaml` con PostgreSQL de desarrollo y CI en `.github/workflows/ci.yml`. Las decisiones están en ADR-010 a ADR-015; versiones y comandos exactos en el [README](../README.md) raíz; resultados de validación en [IMPLEMENTATION_TRACKER.md](./execution/IMPLEMENTATION_TRACKER.md). Desde entonces se implementaron, como base provisional de desarrollo, los Incrementos 1–6 en distintos estados (ver tracker). DEC-F-025 actualiza el alcance: Incremento 7 incorpora dashboard y analítica predictiva; RPA, asistente y voz ya no se implementarán.

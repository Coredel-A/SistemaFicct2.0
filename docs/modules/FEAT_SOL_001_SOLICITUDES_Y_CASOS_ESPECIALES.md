# FEAT-SOL-001: Solicitudes estudiantiles y casos especiales académicos

**Versión:** 0.1
**Estado:** Primer recorrido vertical implementado y validado en local (2026-12-08). **Parcialmente especificado**: las partes que dependen de decisiones pendientes no están implementadas (ver "Bloqueos"). **No apto para producción.** No constituye normativa institucional.
**Módulos:** MOD-04 (solicitudes y trámites estudiantiles) y MOD-05 (casos especiales académicos y parámetros), según [MODULE_CATALOG.md](../MODULE_CATALOG.md).
**RF relacionados:** RF-09, RF-10 (parcial), RF-11 (parcial), RF-12 (parcial), RF-14, RF-15, RF-16 (parcial), RF-24, RF-06 (parcial: evidencia con correspondencia).
**CU relacionados:** CU-09, CU-10 (parcial), CU-12, CU-13 (parcial), CU-14, CU-15, CU-16 (parcial), CU-34.
**Decisiones aplicadas:** DEC-F-001, DEC-F-002, DEC-F-003, DEC-F-004, DEC-F-006, DEC-F-007, DEC-F-008, DEC-F-011, DEC-F-016, DEC-F-022, DEC-T-002, DEC-T-005 en [DECISION_REGISTER.md](../decisions/DECISION_REGISTER.md).

## Objetivo

Permitir al personal interno registrar las solicitudes que recibe de estudiantes, darles seguimiento con historial y evidencia, distinguir lo que comunican unidades externas (CPD, campus) y, en casos especiales académicos, facilitar a las autoridades la comparación de todas las solicitudes por PPA y cupos de referencia. El sistema no decide: no admite, rechaza, prioriza ni asigna cupos.

## Alcance implementado (primer recorrido)

1. **Registro interno (CU-09, RF-09):** tipo de trámite, estudiante (nombre y, opcionalmente, registro universitario), periodo (texto libre), fecha de recepción (no futura), descripción. La fecha de registro y el autor los asigna el sistema. Sin cuentas de estudiantes.
2. **Tipos de trámite:** catálogo inicial con etiquetas provisionales de la especificación §3.3: cambio de carrera, carrera paralela, cambio de residencia, traspaso y caso especial académico. **La exención CUP/PSA existe pero no está habilitada** (ver "Discrepancias").
3. **Catálogo versionado de requisitos (RF-10, CU-13 parcial):** el Director registra versiones nuevas por tipo de trámite con fuente, vigencia y requisitos `BASE` o `LOCAL`. Una versión no se modifica. Cada solicitud guarda la versión vigente a su fecha de recepción; registrar otra versión no cambia las solicitudes ya registradas. Si no hay catálogo, la solicitud lo indica y no se inventan requisitos.
4. **Seguimiento (CU-12, RF-11/RF-12 parcial):** observaciones y actuaciones con fecha opcional; documentos adjuntos con la política provisional de DEC-T-002 (carga deshabilitada por defecto). Historial de solo inserción. Sin estados manuales: la lista muestra hechos derivados (derivada sin respuesta externa, respuesta externa registrada).
5. **Eventos externos (CU-34):** derivación (unidad de destino, fecha, descripción, evidencia opcional: documento de la solicitud u oficio **emitido**) y respuesta externa (unidad de origen, fecha, resultado comunicado como texto literal, derivación a la que responde, evidencia opcional: documento u oficio **recibido**). Se marcan como ámbito `EXTERNO`; quien registra es el personal, no la unidad. El resultado no se interpreta como estado ni como decisión de la Dirección.
6. **Límite provisional de materias (RF-14, CU-14):** parámetro `CASOS_ESPECIALES_LIMITE_MATERIAS`, valor inicial 5 (DEC-F-003) con motivo y fuente. El Director registra cambios con valor, vigencia (no retroactiva), motivo, fuente opcional, actor y fecha; el historial se conserva. Cada caso especial guarda el valor vigente al registrarse. **Superarlo es solo una advertencia.** No se aplica a otros trámites: el API rechaza PPA o materias en tipos que no son caso especial.
7. **Cupos de referencia (RF-16 parcial, CU-16 parcial):** el Director registra cupos disponibles por periodo, materia y grupo opcional, con origen obligatorio. El valor vigente es el último; los anteriores se conservan.
8. **Comparación (RF-15, CU-15):** todas las solicitudes de casos especiales del periodo (también las de PPA menor a 60 y sin PPA), ordenables por PPA descendente (por defecto), ascendente o fecha de recepción; señal de empate de PPA; materias con número de solicitudes y cupos de referencia. Texto fijo: el orden no admite, rechaza ni prioriza. No se aplica ningún umbral de PPA. La consulta se audita y no modifica las solicitudes.

## Actores y autorización (base provisional de la matriz §3)

| Operación | Director | Coordinación | Secretaría/Auxiliar | Fuente en la matriz |
|---|---|---|---|---|
| Consultar solicitudes, historial, documentos, catálogo, límite y cupos | Sí | Sí | Sí | "Trámites y casos especiales"; "Parámetros críticos y catálogos globales: consultar" |
| Registrar solicitud, observación, actuación, documento, derivación y respuesta externa | Sí | Sí | Sí | "Registrar recepción, documentos, observaciones y seguimiento"; CU-34 |
| Ver la comparación de casos especiales | Sí | Sí | No (403) | "Gestionar y revisar casos" (Director, Coordinación) |
| Registrar versiones del catálogo de requisitos | Sí | No (403) | No (403) | "Catálogos globales: administrar" (Director) |
| Cambiar el límite de materias | Sí | No (403) | No (403) | "Parámetros críticos" y CU-14 ("Director configura") |
| Registrar cupos de referencia | Sí | No (403) | No (403) | CU-16 ("Director configura"); el registro de Coordinación "según proceso" queda pendiente |
| Registrar determinaciones humanas, cambiar estados, corregir o anular solicitudes | No implementado | No implementado | No implementado | Pendiente (ver "Bloqueos") |

La API autoriza por URL y por método (`@PreAuthorize`). Permisos: `CONSULTAR_SOLICITUDES`, `REGISTRAR_SOLICITUDES`, `COMPARAR_CASOS_ESPECIALES`, `ADMINISTRAR_CATALOGO_REQUISITOS`, `CONFIGURAR_LIMITE_MATERIAS`, `REGISTRAR_CUPOS_REFERENCIA` en `MatrizPermisos`.

## Datos e integridad

- Migración `V4__solicitudes_y_casos_especiales.sql`, solo aditiva (probada sobre una base V3 con datos).
- Tablas de solo inserción (disparadores rechazan `UPDATE`, `DELETE` y `TRUNCATE`): `solicitud`, `solicitud_materia`, `solicitud_adjunto`, `solicitud_actuacion`, `requisitos_version`, `requisito`, `parametro_historial`, `cupo_referencia`. `tipo_tramite` no se borra; sus cambios requieren una migración revisada.
- Bitácora: registro, actuaciones, derivaciones, respuestas, documentos (agregado, rechazado, descargado), versiones de requisitos, cambios del límite, cupos y consultas de la comparación. La bitácora no guarda el nombre del estudiante ni el PPA.
- PPA: número entre 0 y 100 con dos decimales (validación técnica, no regla institucional). Periodo y materia son texto: aún no existen catálogos de periodos ni de materias (Incremento 4); la coincidencia de cupos con materias no distingue mayúsculas.

## Discrepancias identificadas

1. **Exención CUP/PSA:** `MODULE_CATALOG.md` la incluye como "tipo de trámite provisional"; la especificación (§8) la sitúa "tras validar su formulario vigente" y el roadmap pide registrarla "conforme al checklist confirmado". DEC-F-008 sigue sin confirmar elegibilidad, documentos ni autoridad. Se aplicó la lectura más restrictiva: el tipo existe pero **no está habilitado** (no admite solicitudes ni versiones de requisitos) hasta que Dirección valide DEC-F-008. Habilitarlo requiere una migración.
2. **Estados:** la especificación §3.3 propone etiquetas provisionales (`Recibida`, `En revisión`, `Observada`, `Derivada`, …) mientras DEC-T-005 (máquina de estados) sigue pendiente. No se implementaron estados ni transiciones; solo hechos derivados del historial. Validar si las autoridades necesitan estados manuales.
3. **Cupos (CU-16 frente a DEC-F-004):** CU-16 indica que Coordinación "registra según proceso", pero DEC-F-004 deja pendiente quién valida cada valor. Solo el Director registra cupos hasta validarlo.

## Bloqueos y decisiones pendientes

| Pendiente | Decisión | Efecto en esta ficha |
|---|---|---|
| Registrar determinaciones humanas (aprobación, rechazo, observación; RF-13, CU-11) | DEC-F-016 (participantes y firmas), alcance de Coordinación "cuando le correspondan" (DEC-F-011) | No implementado. La comparación no tiene todavía dónde registrar el resultado de la reunión de autoridades. |
| Requisitos obligatorios, quién puede omitirlos o cambiar requisitos locales | DEC-F-006 | Se registran origen BASE/LOCAL y fuente; no se registra ni exige obligatoriedad. No hay verificación por requisito (CU-10 parcial). |
| Exención CUP/PSA | DEC-F-008 | Tipo deshabilitado. |
| Relación exacta de cada trámite con CPD/campus, estados externos | DEC-F-007 | Derivación y respuesta son genéricas; el resultado es texto literal. |
| Estados y transiciones | DEC-T-005, DEC-F-022 | Sin estados manuales. |
| Ventanas de recepción y ampliaciones con documento autorizante | DEC-F-020 (confirmada; faltan datos mínimos y usuarios habilitados) | No implementado en este recorrido; es el siguiente candidato que no depende de decisiones bloqueantes de alto impacto. |
| Corrección o anulación de una solicitud | Sin criterio definido para solicitudes | Datos inmutables; un error de registro no se puede corregir todavía. |
| Fuente, unidad y validador de cupos | DEC-F-004 | Origen obligatorio en texto; solo Director. |
| Empates y excepciones en casos especiales | DEC-F-016 | Se señala el empate; el orden entre empatados no es criterio. |
| Categorías, valor y responsable del límite de materias | DEC-F-003 | Valor inicial 5, solo casos especiales, configurable por Director. |
| Datos personales mínimos de la solicitud | DEC-F-011 / protección de datos | Nombre y registro opcional; sin datos de contacto. |
| Archivos en producción | DEC-T-002 | Carga deshabilitada por defecto. |

## Criterios de aceptación y pruebas

| Criterio | Prueba automatizada |
|---|---|
| Los tres perfiles registran y consultan; sin permisos → 403 por URL y por método | `SolicitudesTests` |
| Exención CUP/PSA no habilitada (solicitudes y catálogo) | `SolicitudesTests.la_exencion_cup_psa_no_esta_habilitada...` |
| PPA y materias solo en casos especiales; límite no extendido | `SolicitudesTests.ppa_y_materias_solo...`, `los_tres_perfiles_registran...` |
| Versión de requisitos por fecha de recepción; versiones previas intactas; solo Director | `SolicitudesTests.cada_solicitud_conserva...`, `solo_el_director_registra_versiones...` |
| Historial de solo inserción (API y base de datos) | `SolicitudesTests.observaciones_y_actuaciones...`, `la_base_de_datos_rechaza...` |
| Derivación y respuesta externa diferenciadas, con validación de derivación y evidencia | `SolicitudesTests.derivacion_y_respuesta...`, `los_eventos_externos_validan...` |
| Documentos con política DEC-T-002, descarga auditada | `SolicitudesTests.un_documento_se_adjunta...` |
| Límite: inicial provisional, solo Director, historial, sin retroactividad, valor aplicado conservado, advertencia sin rechazo | `CasosEspecialesTests` (3 pruebas) |
| Cupos: solo Director, origen obligatorio, historial | `CasosEspecialesTests.solo_el_director_registra_cupos...` |
| Comparación: todas las solicitudes (incluye PPA < 60 y sin PPA), orden, empates, cupos, sin decisión ni cambios, auditada; Secretaría 403 | `CasosEspecialesTests.la_comparacion_incluye...`, `secretaria_no_accede...` |
| Migración V4 no destructiva | `MigracionV4Tests` |
| Interfaz: advertencia sin rechazo, exención deshabilitada, respuesta externa diferenciada, comparación sin escrituras, formularios por permiso | `apps/web/src/App.test.tsx` (bloque "Incremento 3") |

## Estado

- **Listo para desarrollo:** sí, para el alcance implementado.
- **Validado en local:** sí (ver el tracker, sesión 2026-12-08).
- **Apto para producción:** no. Requiere validación de la matriz (DEC-F-011), las decisiones de la tabla de bloqueos y la política de archivos (DEC-T-002).

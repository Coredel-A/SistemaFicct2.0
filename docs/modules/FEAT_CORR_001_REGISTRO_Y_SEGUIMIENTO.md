# FEAT-CORR-001: Registro y seguimiento de correspondencia

**Versión:** 0.4
**Estado:** Base operativa provisional documentada e implementada en desarrollo (2026-12-08, ver "Estado de implementación"), pendiente de validación por las autoridades de la UAGRM. Listo en desarrollo; **no apto para producción**. No constituye normativa institucional; los criterios pueden cambiar. La carga de archivos en producción sigue bloqueada hasta aprobar conservación, respaldos y restauración.
**RF relacionados:** RF-05, RF-06, RF-07, RF-08, RF-24.  
**CU relacionados:** CU-05, CU-06, CU-07, CU-08.  
**Fuente de decisiones:** [DECISION_REGISTER.md](../decisions/DECISION_REGISTER.md).

## Objetivo

Permitir al personal interno registrar oficios recibidos y emitidos, asociar sus documentos, consultar el seguimiento y conservar respuestas y reiterativas relacionadas. Las alertas son internas; el sistema no envía oficios ni comunicaciones externas automáticamente.

## Alcance

Incluye:

- Registro de correspondencia recibida o emitida.
- Consulta y filtrado de registros según permisos que se aprueben.
- Asociación de archivos y de expedientes/registros relacionados.
- Historial de actuaciones, por ejemplo derivación, respuesta recibida y reiterativa emitida.
- Fecha de seguimiento opcional por oficio y aviso interno cuando llegue la fecha sin respuesta registrada.

No incluye en esta ficha:

- Envío automático de correo u oficio.
- Generación de un correlativo oficial no confirmado.
- Plazo general para reiterativas.
- Integración directa con CPD, campus u otra unidad.
- Definir permisos exclusivos por rol.

## Actores y autorización

Los únicos usuarios del sistema en el alcance actual son Director, Coordinación Académica y Secretaría/Auxiliar. Una unidad destinataria o remitente externa no inicia sesión: el usuario interno registra su participación o respuesta.

La matriz inicial de `05_USER_ROLES_AND_PERMISSIONS.md` y DEC-F-011 es la base revisable para el desarrollo. Los permisos por acción de esta ficha deben probarse contra esa matriz; si el flujo requiere una autorización no descrita, dejarla denegada hasta documentarla. La validación final de Dirección sigue siendo requisito antes de producción.

## Flujo principal

1. El usuario interno autorizado inicia el registro e indica si el oficio es recibido o emitido.
2. Completa los metadatos definidos para el tipo de correspondencia. Se exigen los campos mínimos provisionales por dirección del oficio; los campos obligatorios definitivos y sus excepciones siguen pendientes de validación.
3. Puede adjuntar el documento original y asociarlo a un expediente u otro registro existente.
4. Puede indicar una fecha de seguimiento para ese oficio. La fecha es opcional; no se calcula desde un plazo global.
5. El sistema guarda el registro con identificador interno y actor/fecha de creación. El formato de identificador externo u oficial se conserva como dato, no se inventa.
6. El usuario agrega actuaciones cuando corresponda. Cada actuación identifica fecha, actor, descripción y, si es externa, origen y evidencia.
7. Si se registra una respuesta, se vincula al oficio correspondiente. Si se emite una reiterativa, se registra como nueva correspondencia relacionada con el original.
8. Cuando se alcanza la fecha de seguimiento y no hay respuesta registrada, el sistema muestra una alerta interna a usuarios autorizados. No envía automáticamente una reiterativa.

## Datos propuestos

La siguiente base provisional puede guiar el desarrollo mientras se obtiene validación institucional:

| Dato | Tratamiento inicial propuesto | Estado |
|---|---|---|
| Tipo: recibida/emitida | Obligatorio; distingue la dirección del oficio. | Base provisional; validar excepciones |
| Asunto | Obligatorio para identificar y buscar el registro. | Base provisional; validar formato y excepciones |
| Origen/remitente o destino | Obligatorio según la dirección del oficio. Unidad interna relacionada/responsable puede registrarse aparte. | Base provisional; validar casos sin dato disponible |
| Fecha correspondiente | Fecha de recepción para oficio recibido y fecha de emisión para oficio emitido. Mantener aparte la fecha que figura en el documento, si difiere. | Base provisional; validar excepciones |
| Fecha de registro | La genera automáticamente el sistema y no sustituye las fechas del documento o de recepción/emisión. | Base provisional |
| Número/referencia oficial | Conservar exactamente lo que figura cuando exista; no inventar correlativos. | Opcional; formato oficial no definido |
| Documento adjunto | Conservar original y controlar acceso. | Opcional en el registro; formatos/límites iniciales en DEC-T-002. Retención y respaldos deben aprobarse antes de producción |
| Fecha de seguimiento | Se establece por oficio cuando corresponda; no se calcula desde un plazo global. | Confirmado; opcional |
| Actuaciones | Historial de hechos, por ejemplo, derivación, respuesta y reiterativa relacionada. Cada actuación conserva actor y fecha. | Base confirmada; catálogo extensible |
| Indicador visible | Mostrar hechos o indicadores derivados, por ejemplo, respuesta registrada o seguimiento vencido; no requerir estado manual en la primera versión. | Base provisional para V1 |
| Registro relacionado | Permite asociar trámite, expediente u oficio relacionado. | Tipos de vínculo por validar; la entidad expediente aún no existe |

### Corrección, anulación y auditoría (propuesta provisional)

- Una corrección conserva el valor anterior y registra el nuevo, motivo, actor y fecha; no sobrescribe la historia sin evidencia.
- Una anulación marca el registro como anulado, conserva sus datos y motivo, y no ejecuta borrado físico ordinario; conservar evidencia asociada cuando esté disponible.
- Los permisos concretos para corregir o anular quedan pendientes de validación de Dirección y de las reglas institucionales. En desarrollo, la corrección queda habilitada para los tres perfiles por la fila "modificar" de la matriz inicial; la anulación existe en código pero queda denegada a todos los perfiles hasta su validación (ver "Estado de implementación").

### Indicadores y avisos (propuesta provisional)

- No mantener estados de flujo editables manualmente en la primera versión; registrar actuaciones y derivar indicadores verificables de ellas.
- Mantener una bandeja compartida de seguimiento, visible solo para usuarios autorizados a consultar correspondencia. Si un oficio tiene responsable asignado, identificar también el aviso para ese responsable.
- No enviar correos, reiterativas ni comunicaciones externas automáticamente. Los destinatarios por rol, la asignación y cualquier canal de notificación deben validarse antes de habilitarlos.

### Conservación documental y respaldo

- Antes de fijar plazos, inventariar y clasificar tipos/series documentales, identificar obligaciones y necesidades, definir el evento que inicia el plazo y la disposición final, y obtener aprobación de la autoridad institucional competente.
- No purgar documentos automáticamente mientras no exista una política aprobada. El plazo de conservación de expedientes no se deduce del periodo de retención de respaldos.
- Como base técnica revisable de DEC-T-002 se mantienen respaldos cifrados diarios, almacenamiento separado, 30 puntos diarios y prueba trimestral de restauración. Dirección y soporte técnico deben asignar responsables, acordar objetivos de recuperación (RPO/RTO) y conservar evidencia de restauración antes de producción.

### Referencias comparativas y límites

Estas referencias orientan el método; no establecen por sí solas reglas para UAGRM:

- [ISO 15489-1:2016](https://www.iso.org/standard/62542.html), principios de gestión de documentos, metadatos, responsabilidades y controles.
- [NARA: inventario de documentos](https://www.archives.gov/records-mgmt/scheduling/knowing), [programación de conservación](https://www.archives.gov/records-mgmt/scheduling/sch-records) y [aprobación](https://www.archives.gov/records-mgmt/scheduling/approval). Son procedimientos de la administración federal de EE. UU.; se usan únicamente como ejemplo comparativo.
- [NIST SP 800-34 Rev. 1](https://csrc.nist.gov/pubs/sp/800/34/r1/upd1/final), guía de planificación de contingencia y recuperación de sistemas.
- [Decreto Supremo boliviano 23.934](https://www.lexivox.org/norms/BO-RE-DS23934.html), referencia secundaria sobre comunicación administrativa en ministerios; verificar texto oficial, vigencia y aplicabilidad antes de trasladar cualquier criterio a UAGRM.
- [Reglamento de Archivo de AGETIC](https://agetic.gob.bo/sites/default/files/2025-02/Reglamento-de-Archivo-de-la-AGETIC-orginal-firmado-firmado-1.pdf), ejemplo de política propia de otra entidad boliviana; no rige para UAGRM.

La aplicación de normas bolivianas y la existencia de una política interna aplicable deben confirmarse con Archivo/Secretaría General y Asesoría Jurídica de UAGRM, además de Dirección y soporte técnico.

## Reglas y manejo de errores

- No establecer plazo de reiterativa ni fecha de seguimiento por defecto.
- No generar ni modificar un número oficial de oficio.
- No sobrescribir el documento original al procesarlo con OCR.
- La obligatoriedad de adjuntar un archivo aún debe validarse; no convertir la ausencia de adjunto en rechazo del registro sin una regla aprobada.
- Si falla OCR, búsqueda o almacenamiento de un adjunto, informar el error; conservar la operación manual cuando sea posible.
- Toda actuación deberá conservar autor y fecha. No presentar una respuesta externa como decisión interna.
- Los permisos se comprobarán en backend conforme a la matriz inicial propuesta; no confiar en controles de interfaz. Registrar toda consulta o cambio sensible.

## Criterios de aceptación candidatos

Estos criterios verifican comportamientos confirmados y la matriz inicial propuesta; los campos obligatorios y algunas autorizaciones finas siguen pendientes.

1. **Identificación:** Dado un usuario interno autorizado, cuando registra un oficio recibido o emitido, entonces el sistema conserva el tipo y los metadatos ingresados con actor, fecha e identificador interno, sin inventar un correlativo oficial.
2. **Seguimiento opcional:** Dado un oficio sin fecha de seguimiento, cuando se guarda, entonces el sistema no inventa una fecha límite ni aplica un plazo global.
3. **Alerta interna:** Dado un oficio con fecha de seguimiento y sin respuesta registrada, cuando se alcanza esa fecha, entonces el sistema genera/muestra una alerta interna según permisos y no envía una reiterativa.
4. **Respuesta externa:** Dado que se registra una respuesta proveniente de otra unidad, entonces queda vinculada al oficio y se identifica su origen externo y evidencia cuando esté disponible.
5. **Reiterativa:** Dado que se registra una reiterativa, entonces queda como registro relacionado con el oficio original; el sistema no la envía automáticamente.
6. **Permisos:** Probar los permisos de cada acción del flujo contra DEC-F-011 y `05_USER_ROLES_AND_PERMISSIONS.md`, incluyendo denegación para usuarios no autorizados y acceso restringido a adjuntos sensibles. Cualquier cambio de la matriz requiere actualizar y repetir estas pruebas.

## Estado de implementación (2026-12-08)

**Listo en desarrollo; no apto para producción.** Lo siguiente aplica la base provisional de esta ficha y DEC-F-015/DEC-T-002 como propuestas revisables, no como reglas institucionales.

| Elemento | Implementado | Límite o pendiente |
|---|---|---|
| Campos mínimos | Recibido: tipo, asunto, fecha de recepción, origen/remitente. Emitido (incluida la reiterativa): tipo, asunto, fecha de emisión, destino. Sin ellos, 400 `CAMPOS_MINIMOS_INCOMPLETOS`. | Se exigen solo en registros nuevos. Los registros previos siguen consultables y muestran el indicador derivado `camposMinimosFaltantes`. Excepciones sin validar. |
| Fecha de registro | La genera el sistema; separada de la fecha del documento y de la de recepción/emisión. | — |
| Número oficial y adjunto | Opcionales; sin correlativos. | — |
| Corrección | `POST /api/correspondencia/{id}/correcciones` con versión, motivo y campos. Se conserva el valor anterior y el nuevo por campo, con motivo, actor y fecha (tabla de solo inserción `correspondencia_correccion`) y una actuación "Corrección de datos". Usa control de versión (409) y no puede vaciar un campo mínimo con valor. La auditoría registra los nombres de los campos, no sus valores. | Permiso `CORREGIR_CORRESPONDENCIA` para los tres perfiles, derivado de la fila "modificar" de la matriz inicial (§3); pendiente de validación de Dirección. No se corrigen tipo, fecha de registro, autor ni anulación. |
| Anulación | `POST /api/correspondencia/{id}/anulacion` con motivo: conserva el registro, historial, adjuntos y relaciones; la base de datos impide revertirla o borrar. Un oficio anulado sigue consultable, sale de las alertas y rechaza nuevas escrituras (409 `CORRESPONDENCIA_ANULADA`). | **Denegada a todos los perfiles** (`ANULAR_CORRESPONDENCIA` no está en la matriz): la matriz no la autoriza explícitamente. Requiere validación de Dirección/Secretaría. |
| Estados | No hay estados manuales; solo indicadores derivados (respuesta registrada, seguimiento vencido, anulado, datos incompletos, responsable). | Validar si algún proceso requiere estados explícitos. |
| Bandeja de avisos | Compartida, solo para usuarios con `CONSULTAR_CORRESPONDENCIA`; muestra el responsable si existe y permite filtrar "asignados a mí". | No existe operación para asignar responsable (quién asigna está pendiente); la columna existe pero queda vacía. Sin correos ni comunicaciones externas. |
| Migración | `V3__correspondencia_correccion_anulacion_responsable.sql`, no destructiva (solo agrega columnas y tablas); probada de V2 a V3 con datos previos. | — |
| Archivos | Sin cambios respecto de DEC-T-002: carga deshabilitada por defecto, sin purga automática ni plazos de retención. | Conservación documental y retención de respaldos se mantienen separadas; carga en producción bloqueada hasta aprobar conservación, respaldos y restauración. |

**Validaciones ejecutadas:** API `mvnw -B verify` → 138 pruebas, 0 fallos (incluye `CorrespondenciaBaseProvisionalTests` y `MigracionV3Tests`); web `lint`, `format:check`, `typecheck`, `test` (29 pruebas) y `build` sin errores. No verificado: CI y prueba manual en navegador de esta versión.

## Interfaz (2026-12-11)

> **Desde el 2026-12-12** el registro admite un documento opcional en el mismo formulario, cada adjunto muestra el estado de su texto y la búsqueda incluye el contenido validado. Se describe en [FEAT-DOC-001](FEAT_DOC_001_OCR_Y_BUSQUEDA_DOCUMENTAL.md), §Interfaz. El adjunto sigue siendo opcional.

Estándares: [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md). Solo cambia la presentación y la navegación; los campos, reglas, permisos y operaciones son los descritos arriba.

- **Quién y para qué:** Secretaría/Auxiliar registra y da seguimiento; Coordinación y Dirección consultan y corrigen según la matriz provisional. Lo primero que se necesita es encontrar un oficio y saber si espera respuesta.
- **Inicio (P5):** cifras de oficios con seguimiento vencido y sin respuesta registrada, cada una con enlace al listado filtrado, y la bandeja de avisos («Solo asignados a mí»), con enlace a cada oficio.
- **Listado (P1), `/correspondencia`:** texto y tipo a la vista; fechas y casillas en «Más filtros»; filtros aplicados como fichas que se quitan de a una. Filtros y página quedan en la dirección y se recuperan al volver de un oficio. El asunto es el enlace al oficio. Aviso con enlace cuando hay oficios con seguimiento vencido.
- **Expediente (P2), `/correspondencia/:id`:** encabezado con N.º interno, tipo, asunto y quién lo registró; avisos (anulado, seguimiento vencido, datos incompletos); historial al centro; datos, seguimiento, documentos y relacionados al costado.
- **Acciones:** «Registrar actuación» (principal), «Registrar respuesta externa», «Corregir datos», «Registrar reiterativa» (pantalla propia, `/:id/reiterativa`) y, si el permiso existiera, «Anular registro». Cada formulario se abre en un panel lateral, uno a la vez; el resultado se anuncia con un aviso breve y el error queda dentro del panel.
- **Formularios:** salir con cambios sin registrar (panel, barra lateral, ruta, atrás o cerrar la pestaña) pide confirmación (V7).
- **Pruebas:** `apps/web/src/App.test.tsx` (bloque «Incremento 2»), incluidas la dirección propia de cada oficio, los filtros en la dirección y el aviso de cambios sin registrar.

## Validaciones institucionales pendientes

- Confirmar los campos mínimos propuestos por tipo de oficio y excepciones cuando el dato no esté disponible.
- Definir permisos por acción para corrección/anulación y el nivel de detalle de auditoría.
- Confirmar si los indicadores derivados satisfacen el seguimiento o si algún proceso requiere estados explícitos.
- Validar quién consulta la bandeja de avisos, cómo se asigna un responsable y si se autoriza algún canal adicional.
- Aprobar clasificación, calendario de conservación y disposición final; confirmar destino/responsable de respaldos, objetivos de recuperación y pruebas según DEC-T-002.
- Validar permisos de consulta/descarga y datos personales, así como la vinculación a expediente cuando exista esa entidad.
- Necesidades exactas de búsqueda y exportación para cada rol.

El usuario autorizó usar estas propuestas como base provisional de desarrollo. Pueden sufrir cambios por la validación de las autoridades; deben registrarse la fuente, fecha, persona que valida y documentos afectados cuando se confirme una decisión. No habilitar carga de archivos en producción hasta aprobar la política de conservación, respaldos y restauración.

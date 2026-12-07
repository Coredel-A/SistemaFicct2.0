# FEAT-CORR-001: Registro y seguimiento de correspondencia

**Versión:** 0.2  
**Estado:** Lista para avanzar con la matriz de permisos inicial propuesta; permanecen pendientes campos obligatorios y reglas de operación, y no se habilitan cargas en producción hasta validar retención/respaldo de archivos.  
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
2. Completa los metadatos definidos para el tipo de correspondencia. Los campos obligatorios definitivos siguen pendientes.
3. Puede adjuntar el documento original y asociarlo a un expediente u otro registro existente.
4. Puede indicar una fecha de seguimiento para ese oficio. La fecha es opcional; no se calcula desde un plazo global.
5. El sistema guarda el registro con identificador interno y actor/fecha de creación. El formato de identificador externo u oficial se conserva como dato, no se inventa.
6. El usuario agrega actuaciones cuando corresponda. Cada actuación identifica fecha, actor, descripción y, si es externa, origen y evidencia.
7. Si se registra una respuesta, se vincula al oficio correspondiente. Si se emite una reiterativa, se registra como nueva correspondencia relacionada con el original.
8. Cuando se alcanza la fecha de seguimiento y no hay respuesta registrada, el sistema muestra una alerta interna a usuarios autorizados. No envía automáticamente una reiterativa.

## Datos propuestos

| Dato | Tratamiento inicial | Estado |
|---|---|---|
| Tipo: recibida/emitida | Distingue la dirección del oficio. | Confirmado en alcance |
| Remitente, destinatario y unidad relacionada | Datos descriptivos del documento y su contexto. | Campos mencionados; obligatoriedad por validar |
| Asunto y resumen | Facilitan consulta y reporte. | Propuesto; obligatoriedad por validar |
| Número/referencia externa | Conservar exactamente lo que figura en el documento cuando exista. | Formato oficial no definido |
| Fechas del documento, recepción, emisión y registro | No confundir fecha del documento con fecha de ingreso al sistema. | Campos candidatos; validar cuáles son obligatorios |
| Documento adjunto | Conservar original y controlar acceso. | Necesidad confirmada; interfaz y almacenamiento definidos; formatos/límites iniciales propuestos en DEC-T-002. Retención y respaldos se validan antes de producción |
| Fecha de seguimiento | Se establece para cada oficio cuando corresponda. | Confirmado; opcional |
| Actuaciones | Historial de derivación, respuesta y reiterativa relacionada. | Necesidad confirmada; catálogo de eventos por validar |
| Estado visible | Debe resumir el seguimiento, sin asumir un conjunto universal. | Pendiente de validar |
| Registro relacionado | Permite asociar trámite, expediente u oficio relacionado. | Confirmado como necesidad general; tipos de vínculo por validar |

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

## Decisiones necesarias para cerrar esta ficha

- Detalle de permisos por acción y tipo de documento, tomando la matriz inicial como base; validar antes de producción.
- Campos obligatorios por tipo de oficio y campos personales permitidos.
- Vocabulario de estados y actuaciones, si se requiere uno.
- Reglas de edición/corrección y eliminación/anulación.
- Destinatarios, frecuencia y tratamiento de alertas internas.
- Confirmar retención, destino/responsable de respaldos y restauración según DEC-T-002; la propuesta inicial de formatos y límites puede cambiar.
- Necesidades exactas de búsqueda y exportación para cada rol.

Puede implementarse el flujo en desarrollo usando las propuestas revisables y dejando explícitos los campos aún no validados. No habilitar carga de archivos en producción hasta aprobar la política de retención, respaldos y restauración.

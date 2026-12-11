# FEAT-POST-001 — Convocatorias y postulantes docentes (Incremento 5, MOD-10)

**Estado:** primer recorrido implementado en desarrollo (2026-12-09). Estructura técnica reversible. **No es política aprobada ni apta para producción.**

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Requisito | RF-21 (parcial): convocatorias, criterios por convocatoria y CV con acceso completo solo de Dirección. Sin resultados comunicados. |
| Caso de uso | CU-21 (parcial): registrar convocatoria/postulación y documentación con CV restringido a Dirección. |
| Decisiones | DEC-F-014 (carga manual por Dirección, sin correo; CV completo solo Dirección; criterios por campaña), DEC-F-024 (postulantes separados del directorio activo), DEC-F-011 (matriz V1: Coordinación y Secretaría sin acceso a postulaciones ni CV), DEC-T-002 (formatos, límites y carga deshabilitada por defecto). |
| Requisitos no funcionales | RNF-08 (datos sensibles restringidos y fuera de los logs), RNF-06/07 (auditoría). |

## Comportamiento implementado

- **Convocatoria:** título, fecha de inicio y de cierre (cierre ≥ inicio) y texto de los criterios tal como se publicaron. Por instrucción del usuario (2026-12-09) ya no se pide la fuente de la publicación (V10 deja la columna opcional; las registradas antes la conservan). Los criterios se guardan con esa convocatoria; no son reglas permanentes ni se evalúan. La convocatoria no se modifica después de registrarla.
- **Postulación con su CV:** nombre del postulante, fecha de recepción, observación opcional y el CV en PDF, en un solo registro (instrucción del usuario, 2026-12-09). Sin un CV válido la postulación no se registra; no existe la carga del CV después. Si la fecha de recepción cae fuera de las fechas de la convocatoria, se señala como dato informativo y **no** se rechaza (el tratamiento de esos casos no está definido).
- **CV:** se valida el contenido real (no solo la extensión); se rechazan otros formatos, ejecutables, archivos cifrados y los que superan el máximo por archivo (límite provisional de DEC-T-002). El original se conserva sin cambios fuera de la base de datos. No hay extracción de texto ni OCR (Incremento 6).
- **Acceso:** todas las operaciones son solo de Dirección. Registrar la postulación y descargar el CV exigen además el permiso `GESTIONAR_CV_POSTULANTES`, separado de la consulta, para que una futura apertura de datos mínimos a otros perfiles no les dé el CV.
- **Auditoría:** registro de convocatoria, postulación, carga, rechazo (asociado a la convocatoria) y descarga de CV, con identificadores y sin el nombre del postulante ni el del archivo.
- **Separación de MOD-09:** ninguna tabla de postulantes referencia al directorio de docentes; registrar una postulación no crea ni modifica docentes.
- **Solo inserción:** la base de datos rechaza modificar o borrar convocatorias, postulaciones y CV.

## API

| Método y ruta | Permiso |
|---|---|
| `GET /api/convocatorias-docentes` (paginado), `GET /api/convocatorias-docentes/{id}`, `GET /api/convocatorias-docentes/{id}/postulaciones` (paginado) | `CONSULTAR_POSTULANTES` |
| `POST /api/convocatorias-docentes` | `REGISTRAR_POSTULANTES` |
| `POST /api/convocatorias-docentes/{id}/postulaciones` (multipart: `datos` en JSON y `curriculum` en PDF) | `REGISTRAR_POSTULANTES` y `GESTIONAR_CV_POSTULANTES` |
| `GET /api/postulaciones-docentes/{id}` | `CONSULTAR_POSTULANTES` y `GESTIONAR_CV_POSTULANTES` |
| `GET /api/postulaciones-docentes/configuracion-cv`, `GET /api/postulaciones-docentes/{id}/curriculums/{cvId}` | `GESTIONAR_CV_POSTULANTES` |

Migraciones: `V9__convocatorias_y_postulaciones_docentes.sql` y `V10__convocatoria_sin_fuente.sql` (aditivas, no destructivas).

## Fuera de alcance o bloqueado

- Integración con el correo oficial, recepción automática, evaluación, puntaje o selección.
- Alta del postulante como docente activo: requiere fuente y confirmación institucional (DEC-F-014, DEC-F-024).
- Estados de convocatoria y postulación y resultados comunicados: la especificación los propone, pero no están validados.
- Datos mínimos adicionales (documento de identidad, contacto, méritos, áreas de interés), y si otro perfil puede registrar datos no sensibles.
- Reemplazar o añadir un CV a una postulación ya registrada: no existe la operación.
- Retención de CV: sin política aprobada no hay borrado ni purga.
- Carga en producción: deshabilitada hasta aprobar conservación, respaldos y restauración (DEC-T-002); con la carga deshabilitada no se pueden registrar postulaciones.

## Pruebas

- API: `PostulantesDocentesTests` (8) y `PostulantesCargaDeshabilitadaTests` (1): matriz, registro de postulación con CV y descarga del original, convocatoria sin fuente, 403 para Coordinación y Secretaría en todas las rutas, separación del directorio docente, postulación rechazada sin CV o con archivo no válido, fechas, solo inserción, configuración y carga deshabilitada.
- Web: `ModuloPostulantes.test.tsx` (2): registrar la postulación con su CV en el mismo formulario y enlace de descarga; carga deshabilitada.

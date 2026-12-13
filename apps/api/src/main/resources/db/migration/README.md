# Migraciones de base de datos

Convención de Flyway: `V<n>__<descripcion_en_snake_case>.sql` (por ejemplo `V1__crear_tabla_usuarios.sql`).

- Incremento 0 no creaba tablas de negocio; V1 (cuentas y auditoría), V2 (correspondencia y adjuntos) y V3 (corrección, anulación y responsable; no destructiva) se añadieron en los Incrementos 1 y 2. V4 (solicitudes y casos especiales; solo aditiva, con el valor provisional inicial del límite de materias) corresponde al Incremento 3.
- V5 (malla curricular versionada; solo aditiva, sin datos de mallas) corresponde al Incremento 4, etapa MOD-08. No depende de las tablas de V4.
- V6 (duración declarada y documento fuente de cada versión de malla; solo aditiva) corresponde al Incremento 4, etapa MOD-08. Las versiones anteriores conservan su fuente de texto y quedan sin duración ni documento.
- V7 (directorio mínimo de docentes con historial de vigencias, catálogo de modalidades y oferta por periodo con grupos y sesiones; solo aditiva) corresponde al Incremento 4, etapas MOD-09 y MOD-06. Tablas de solo inserción salvo el catálogo de modalidades; la modalidad virtual se crea deshabilitada (DEC-F-010).
- V8 (mesa examinadora, mesa extraordinaria y curso de verano como registros por tipo, con versiones, sesiones, docentes del directorio y documento de autorización; solo aditiva y de solo inserción) corresponde al Incremento 4, etapa MOD-07. Reutiliza la función de solo inserción de V7.
- V9 (convocatorias de postulantes docentes, postulaciones y CV PDF; solo aditiva y de solo inserción, con función propia) corresponde al Incremento 5, primer recorrido de MOD-10. No referencia el directorio de docentes (MOD-09) ni las tablas de V4.
- V10 (la fuente de la convocatoria deja de ser obligatoria; no destructiva, conserva los valores existentes) corresponde al Incremento 5, MOD-10, por instrucción del usuario.
- V11 (estados de los planes, documentos de la oferta, grupos compartidos, cartas de mesa extraordinaria y cobertura docente; tablas de solo inserción, y fecha y hora opcionales en las sesiones de mesas y cursos; no destructiva) corresponde al Incremento 4, por instrucción del usuario.
- V12 (versión vigente de cada plan de malla, equivalencias entre planes con anulación, datos de docente —correo institucional y categoría— y oficios de remisión al CPD; tablas nuevas de solo inserción; no destructiva) corresponde al Incremento 4, según las decisiones validadas el 2026-12-11.
- V13 (estados EN_CURSO y CERRADO del ciclo de la oferta, oficio al CPD de una corrección en curso, documento de aprobación del Vicedecano —amplía `oferta_documento.tipo` a 40 caracteres— y postulación de origen de un docente; no destructiva) cierra el Incremento 4 según las definiciones delegadas del 2026-12-11.
- V14 (estados de convocatoria y de postulación como historiales de solo inserción, y datos mínimos de la postulación en columnas opcionales; no destructiva): validación del Incremento 5, 2026-12-11.
- V15 (POA por gestión con su PDF, actividades y avances de solo inserción; crea `rechazar_cambio_institucional()`; no destructiva): MOD-11.
- V16 (titulados y número de título, trabajos de grado y sus estados, pasantías y sus pasos, eventos, asistentes y documentos del evento, todo de solo inserción; no destructiva): MOD-12.
- V17 (texto OCR de los documentos con sus versiones y búsqueda; solo añade tablas y la extensión `unaccent`) corresponde al Incremento 6.
- V18 (requisitos verificados, determinaciones, correcciones, anulación, fechas de recepción y cupos por trámite; listas iniciales de requisitos; habilita la exención CUP/PSA; no destructiva) corresponde al Incremento 3. Sustituye los disparadores de `solicitud` y `solicitud_materia` para admitir solo cambios con su corrección o anulación registrada.
- V19 (temporadas de recepción, creadas a partir de las fechas ya registradas, y estados de revisión y cierre; no destructiva) corresponde al Incremento 3. Deja sin uso, con sus datos, las tablas de cupos de solicitudes.
- V20 (el documento que autoriza las fechas de una temporada se adjunta y es opcional; no destructiva, conserva lo escrito antes) corresponde al Incremento 3.
- V21 (borradores de la malla, y área y mención opcionales de cada materia; no destructiva) corresponde al Incremento 4, etapa MOD-08. Un borrador registrado o descartado no cambia ni se borra.
- V22 (documentos digital y firmado del POA, partidas de gasto, y código, indicador y responsable opcionales de cada actividad; no destructiva, conserva como firmados los PDF ya registrados) corresponde al Incremento 5, MOD-11.
- V23 (constancias de atención de alertas, de solo inserción; solo añade una tabla, porque las alertas se calculan al consultarlas) corresponde al Incremento 7, MOD-15.
- Las migraciones no deben ser destructivas: los registros existentes deben seguir consultables.
- Una migración publicada no se edita; los cambios se hacen con una migración nueva.
- No incluir datos personales reales ni credenciales en migraciones.

# Actores y Matriz Inicial Propuesta de Permisos

## 1. Estado

Esta matriz inicial es una propuesta revisable preparada con autorización del usuario el 2026-12-07. El Director administra las cuentas y la configuración crítica del sistema. Esto no significa que deba ejecutar personalmente cada tarea operativa ni que el sistema decida quién tiene autoridad legal para resolver cada trámite. Validar la matriz por operación antes de usar cuentas reales en producción. No copiar los endpoints, estados o permisos de las fichas heredadas `MOD_01`–`MOD_07`.

Los únicos actores humanos con cuenta en el alcance actual son:

1. Director de Carrera.
2. Coordinación Académica.
3. Secretaría/Auxiliar.

Estudiantes, postulantes docentes, CPD, campus, Consejo de Carreras y otras unidades no inician sesión. Sus solicitudes o respuestas se registran por el personal interno.

## 2. Evidencia de la reunión

- El Director es quien accede al correo oficial donde se reciben currículums y al sistema académico externo mencionado como “ANSI”.
- La persona entrevistada no tenía acceso a esos sistemas externos. Esto no establece por sí solo todos sus permisos en la nueva aplicación.
- El nombre “ANSI” no se ha verificado; no diseñar integración ni asumir disponibilidad de datos.
- El usuario ha indicado que los CV llegan por correo y que el acceso a ese correo lo tiene el Director.

## 3. Matriz inicial propuesta para la primera versión

| Rol | Administración del sistema | Operación y datos | Límites iniciales |
|---|---|---|---|
| Director | Administra cuentas, asigna los tres perfiles fijos, supervisa auditoría y cambia parámetros/catálogos críticos con historial. | Acceso a todas las áreas, reportes y exportaciones; único con acceso al CV completo y sus respaldos y a información económica detallada del POA. | No puede borrar o alterar la bitácora ni eliminar físicamente documentos fuera de una política de retención autorizada. |
| Coordinación Académica | No administra cuentas, perfiles, permisos globales ni parámetros críticos. Puede solicitar cambios de catálogo para aprobación de Dirección. | Acceso operativo amplio a planificación, procesos académicos y expedientes necesarios para su trabajo; puede registrar y consultar actuaciones y resultados humanos conforme al proceso. Acceso a reportes operativos y a información POA no económica cuando sea necesaria. | Sin acceso al CV completo, respaldos de postulantes ni información económica detallada del POA. No borra físicamente registros ni altera la auditoría. |
| Secretaría/Auxiliar | No administra cuentas, perfiles, permisos globales ni parámetros críticos. | Registra y consulta correspondencia, documentos, solicitudes y actuaciones; mantiene seguimientos; realiza búsquedas y genera reportes autorizados para sus tareas. | Sin acceso al CV completo, respaldos de postulantes ni información económica detallada del POA. No aprueba por el hecho de registrar, no borra físicamente registros ni altera la auditoría. |

### Permisos iniciales por área

| Área/operación | Director | Coordinación Académica | Secretaría/Auxiliar |
|---|---|---|---|
| Cuentas y perfiles | Crear/desactivar cuentas, asignar uno de los perfiles fijos y revisar accesos. | Solicitar altas, bajas o cambios. | Solicitar altas, bajas o cambios. |
| Parámetros críticos y catálogos globales | Administrar y revisar el historial de cambios. | Consultar; proponer cambios para aprobación de Dirección. | Consultar lo necesario para registrar y dar seguimiento. |
| Correspondencia y documentos | Consultar, registrar, modificar y dar seguimiento. | Consultar, registrar, modificar y dar seguimiento. | Consultar, registrar, modificar metadatos y dar seguimiento. |
| Trámites y casos especiales | Acceso completo; registrar o revisar determinaciones humanas según el proceso. | Gestionar y revisar casos; registrar determinaciones humanas cuando le correspondan según el proceso. | Registrar recepción, documentos, observaciones y seguimiento; no aprobar por el solo hecho de registrar. |
| Planificación, mesas, cursos, migraciones y cobertura docente | Acceso completo y control de configuración crítica. | Crear, consultar y actualizar la gestión académica operativa. | Registrar documentos/estados recibidos, consultar y generar reportes autorizados. |
| Postulantes docentes y currículums | Acceso a todos los datos y documentos. | Sin acceso a postulaciones ni CV en la propuesta V1. | Sin acceso a postulaciones ni CV en la propuesta V1. |
| POA | Acceso completo, incluida información económica detallada. Único que lee, registra y agrega documentos del POA. | Consultar y trabajar con información operativa no económica y reportes autorizados. | Sin acceso a información POA en la propuesta V1. |
| Titulados, eventos, asistencia y certificados | Acceso completo. | Registrar, consultar y actualizar la gestión operativa. | Registrar, consultar, dar seguimiento y preparar reportes autorizados. |
| Búsqueda, reportes y exportación | En todas las áreas, respetando la clasificación de datos. | En áreas operativas autorizadas; sin datos de CV ni POA económico. | Solo datos necesarios para sus funciones; sin CV ni POA económico. |
| Auditoría | Consultar bitácora completa y revisar operaciones sensibles. | Sin acceso a la bitácora completa. | Sin acceso a la bitácora completa. |
| Borrado físico de registros/documentos | No disponible como acción ordinaria; cualquier disposición futura sigue una política de retención aprobada y deja evidencia. | No permitido. | No permitido. |

Reglas comunes:

- Las cuentas son solo para los tres actores internos. No hay autorregistro ni cuentas para estudiantes, docentes o unidades externas.
- La autoridad para decidir un trámite no se deriva del perfil de acceso: el sistema registra la decisión humana y su responsable conforme al proceso aplicable.
- No habilitar borrado físico ordinario. Las correcciones, anulaciones y archivado deben conservar quién actuó, cuándo y el valor anterior cuando corresponda. La eliminación por retención requiere una política aprobada.
- La autorización se aplica en el backend. Las consultas y exportaciones respetan los mismos límites de datos; el acceso a información sensible y los cambios de configuración quedan auditados.
- Los perfiles se mantienen fijos en V1; el Director asigna perfiles, pero no se construye un editor dinámico de permisos.

## 4. Propuesta de cuentas y sesiones (DEC-T-004)

- El primer usuario con perfil Director se provisiona mediante un procedimiento de bootstrap seguro, de un solo uso y sin contraseña predeterminada en el código o repositorio.
- El Director crea y desactiva las cuentas de Coordinación y Secretaría/Auxiliar. La desactivación preserva los expedientes y la auditoría; no se elimina la cuenta con historial.
- Propuesta inicial de sesión: cierre tras 30 minutos de inactividad y duración máxima de 8 horas. Revisar estos tiempos con Dirección/soporte técnico antes de producción.
- Recuperación de acceso manual por Dirección. No usar invitaciones temporales ni recuperación por correo hasta aprobarlas.

### 4.1. Aplicación en código (Incremento 1, 2026-12-07)

Base provisional de desarrollo, no política institucional definitiva. La matriz está en `apps/api/src/main/java/bo/edu/uagrm/ficct/api/seguridad/MatrizPermisos.java` y solo contiene permisos de operaciones ya implementadas; todo lo demás se deniega.

| Operación implementada | Director | Coordinación Académica | Secretaría/Auxiliar |
|---|---|---|---|
| Iniciar y cerrar sesión; consultar la sesión propia | Sí | Sí | Sí |
| Listar cuentas, crear cuentas de Coordinación o Secretaría, desactivar cuentas | Sí | No (403 auditado) | No (403 auditado) |
| Crear cuentas Director | Solo mediante el procedimiento de arranque (de un solo uso) | No | No |
| Desactivar la propia cuenta o una cuenta Director | No | No | No |
| Borrar cuentas o registros de auditoría | No existe la operación; la base de datos lo rechaza | Igual | Igual |
| Consultar y buscar correspondencia, su historial y alertas; descargar adjuntos (Incremento 2) | Sí | Sí | Sí |
| Registrar oficios, actuaciones, respuestas externas, reiterativas y relaciones; cambiar la fecha de seguimiento; adjuntar documentos (Incremento 2) | Sí | Sí | Sí |
| Corregir metadatos de correspondencia con motivo e historial (2026-12-08) | Sí | Sí | Sí |
| Anular correspondencia (conserva registro y evidencia) | No (403): sin autorización explícita en la matriz; pendiente de validación de Dirección/Secretaría | Igual | Igual |
| Borrar correspondencia, historial, adjuntos o relaciones | No existe la operación; la base de datos lo rechaza | Igual | Igual |
| Consultar temporadas, solicitudes, historial, documentos, catálogo de requisitos y límite de materias (Incremento 3) | Sí | Sí | Sí |
| Recibir documentos y leerlos con OCR; registrar solicitudes, requisitos verificados, observaciones, actuaciones, documentos, derivaciones y respuestas externas; corregir solicitudes con motivo (Incremento 3) | Sí | Sí | Sí |
| Crear temporadas de recepción y cambiar sus fechas; pasar solicitudes a revisión y finalizarlas (Incremento 3) | Sí | Sí | No (403) |
| Registrar versiones del catálogo de requisitos; cambiar el límite de materias (Incremento 3) | Sí | No (403) | No (403) |
| Consultar versiones de la malla curricular y su vista por semestre (Incremento 4, MOD-08) | Sí | Sí | Sí |
| Registrar una versión de la malla curricular (Incremento 4, MOD-08; CU-18: Dirección administra la malla como propuesta inicial) | Sí | No (403): edición/revisión por Coordinación pendiente de validación (DEC-F-023) | No (403) |
| Ver, crear, editar y descartar borradores de malla, y leer un archivo para empezarlos (Incremento 4, MOD-08; aprobado por el usuario el 2026-12-12) | Sí | No (403) | No (403) |
| Modificar, borrar o publicar una versión de malla | No existe la operación; la base de datos rechaza modificar o borrar | Igual | Igual |
| Ver planes de mesas y cursos de verano (Incremento 4, MOD-07; 2026-12-11) | Sí | Sí | Solo los aceptados |
| Registrar planes de mesas, cursos y oferta, sus versiones, estados y documentos (Incremento 4) | Sí | Sí | No (403) |
| Registrar y buscar cartas de mesa extraordinaria (Incremento 4) | Sí | Sí | Sí |
| Consultar la cobertura docente (Incremento 4, MOD-09) | Sí | Sí | Sí |
| Registrar casos de cobertura docente y sus cambios de estado (Incremento 4, MOD-09) | Sí | Sí | No (403) |
| Consultar y registrar convocatorias de postulantes docentes con sus criterios y las postulaciones recibidas (Incremento 5, MOD-10) | Sí | No (403) | No (403) |
| Adjuntar el CV al registrar la postulación, ver sus metadatos y descargar el CV completo (Incremento 5, MOD-10; DEC-F-014) | Sí | No (403) | No (403) |
| Modificar o borrar convocatorias, postulaciones o CV; seleccionar postulantes o darlos de alta como docentes | No existe la operación; la base de datos rechaza modificar o borrar | Igual | Igual |
| Registrar la determinación de las autoridades; anular solicitudes (Incremento 3) | Sí | No (403) | No (403) |
| Consultar alertas operativas, según el permiso de consulta de cada fuente (Incremento 7, MOD-15; 2026-12-13) | Sí | Sí | Sí |
| Registrar la atención de una alerta (Incremento 7, MOD-15) | Sí | Sí | Solo las de correspondencia |
| Consultar el tablero y los reportes, y exportarlos en CSV (Incremento 7, MOD-16) | Sí | Sí, sin montos del POA | Sí, sin montos del POA |
| Consultar por qué no hay estimaciones de demanda (Incremento 7; DEC-T-006 pendiente) | Sí | Sí | No (403) |
| Editar la situación de una solicitud | No existe la operación; se deduce de lo registrado | Igual | Igual |
| Borrar solicitudes, historial, versiones de requisitos, parámetros o cupos | No existe la operación; la base de datos lo rechaza | Igual | Igual |

Las filas del Incremento 2 aplican la fila "Correspondencia y documentos" de la §3 (permisos `CONSULTAR_CORRESPONDENCIA` y `REGISTRAR_CORRESPONDENCIA`). La parte "modificar" de esa fila se aplica como `CORREGIR_CORRESPONDENCIA` (base provisional de FEAT-CORR-001: se conserva el valor anterior, el motivo, el actor y la fecha). La matriz no menciona anular, por lo que `ANULAR_CORRESPONDENCIA` no se asigna a ningún perfil.

Las filas del Incremento 7 son provisionales (DEC-F-011) y aplican «Búsqueda, reportes y exportación». El acceso de Secretaría al POA sin montos sigue la validación del 2026-12-11 del registro de decisiones, que discrepa de la fila «POA» de la §3. Ver [FEAT-ANA-001](./modules/FEAT_ANA_001_ALERTAS_REPORTES_Y_TABLERO.md).

Las filas del Incremento 3 aplican "Trámites y casos especiales" (registrar recepción, documentos, observaciones y seguimiento para los tres perfiles; "gestionar y revisar casos" para Director y Coordinación) y "Parámetros críticos y catálogos globales" (administra el Director; los demás consultan). Que los tres perfiles corrijan y solo el Director anule es provisional (2026-12-12). Ver [FEAT-SOL-001](./modules/FEAT_SOL_001_SOLICITUDES_Y_CASOS_ESPECIALES.md).

## 5. Requisitos mínimos antes de habilitar producción

- Validar esta matriz por operación, módulo y tipo de dato, especialmente decisiones, exportaciones y acceso a información económica.
- Aprobar el procedimiento de bootstrap de la cuenta Director y el procedimiento de desactivación de cuentas.
- Confirmar los tiempos de sesión y recuperación de acceso.
- Ejecutar pruebas positivas y negativas para cada permiso de la matriz.
- Confirmar retención, respaldo y acceso a documentos según DEC-T-002.

## 6. Trazabilidad

Consultar DEC-F-001, DEC-F-011, DEC-F-012, DEC-F-014 y DEC-T-004 en [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md). La matriz es una base para el Incremento 1, no una política inmutable; los cambios deben quedar versionados y no pueden borrar la auditoría histórica.

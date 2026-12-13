# Especificación consolidada del sistema

## 1. Propósito y alcance

Este documento consolida las necesidades levantadas en las entrevistas con autoridades de la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM), las aclaraciones posteriores sobre reglas y alcance, y las funciones inteligentes y de automatización consideradas para el proyecto.

El sistema será una aplicación web interna para apoyar la gestión administrativa, documental y académica de la Dirección. Su propósito es reducir búsquedas manuales y tareas repetitivas, mejorar la trazabilidad y facilitar reportes para la gestión y la acreditación. El sistema asistirá al personal; las decisiones administrativas seguirán bajo responsabilidad de los funcionarios autorizados.

El estado de cada aclaración funcional se registra en [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md). Los requisitos marcados como provisionales no son normativa; los pendientes no autorizan decisiones de implementación.

La agrupación de requisitos en áreas funcionales se presenta como propuesta en [MODULE_CATALOG.md](./MODULE_CATALOG.md). Los límites y nombres de los módulos deben validarse; esta agrupación no agrega requisitos ni altera los RF, RNF o CU canónicos.

### 1.1. Alcance de la primera versión

La primera versión será de uso interno. Sus únicos actores humanos son:

1. Director de Carrera.
2. Coordinador o Coordinadora Académica.
3. Auxiliar Administrativo o Secretario/a.

Estudiantes, docentes postulantes y otras unidades universitarias no tendrán cuentas ni acceso directo en esta versión. El personal interno registrará las solicitudes y documentos que reciba presencialmente o por los canales institucionales vigentes. Un portal de consulta para estudiantes, acceso para docentes e integración directa con el CPD se consideran posibilidades futuras, no requisitos de la primera versión.

El sistema no reemplaza al CPD, Registro y Trámites, JAF, Decanatura ni Vicedecanatura. Registrará las gestiones y respuestas recibidas de esas unidades y, en una etapa posterior, podrá incorporar integraciones si existen mecanismos autorizados.

Las capacidades de OCR, importación asistida, analítica predictiva, RPA y asistente de consulta (incluida la posibilidad de voz) forman parte del alcance objetivo consolidado. Las etapas de la sección 8 ordenan su implementación de manera incremental; no significan que estas capacidades queden fuera del proyecto. La integración directa con sistemas externos sí depende de autorización y viabilidad técnica.

## 2. Actores y responsabilidades

| Actor | Responsabilidades principales | Límites de acceso |
|---|---|---|
| Director de Carrera | Administra las cuentas, los perfiles y la configuración crítica de la aplicación; participa en la gestión y decisiones que le competen. | La matriz inicial por acción es provisional. Las operaciones sensibles deben quedar auditadas; el Director no puede borrar ni alterar la auditoría. |
| Coordinador/a Académico/a | Participa ampliamente en la gestión y seguimiento operativo, planificación académica, verificación de requisitos y atención de casos; mantiene capacidad operativa en su área sin administrar cuentas ni permisos globales. | Los límites por operación y proceso están en la matriz inicial propuesta; no inferir autoridad legal para decidir solo por tener un permiso técnico. |
| Auxiliar Administrativo / Secretario/a | Apoya recepción y registro de documentación, consultas, seguimiento y reportes autorizados. | El acceso a datos sensibles y las operaciones permitidas están delimitados en la matriz inicial propuesta; no administra cuentas ni configuraciones críticas. |

La reunión más reciente indica que el Director es quien accede al correo oficial de la carrera y al sistema académico externo mencionado como “ANSI”; la identidad de ese sistema sigue sin verificarse. Esa separación de acceso externo no define automáticamente todos los permisos de la aplicación nueva. La matriz inicial propuesta en [05_USER_ROLES_AND_PERMISSIONS.md](./05_USER_ROLES_AND_PERMISSIONS.md) mantiene perfiles fijos, restringe a Dirección el CV completo y la información económica detallada del POA, y da a Coordinación capacidad operativa amplia. Los detalles son revisables y deben probarse antes de producción. La aplicación comprobará la autorización en el backend y auditará operaciones sensibles.

## 3. Necesidades y procesos identificados en las entrevistas

### 3.1. Correspondencia y oficios — prioridad operativa máxima

- Registrar oficios recibidos y emitidos, remitente, destinatario, fechas, asunto, unidad relacionada, adjuntos, número de referencia y expediente asociado.
- Hacer seguimiento de estados como recibido, enviado/derivado, recepcionado por destino, respondido/solucionado y pendiente.
- Registrar una fecha de seguimiento o vencimiento cuando corresponda y alertar internamente al personal autorizado si llega esa fecha sin respuesta.
- Permitir registrar una reiterativa como nueva actuación relacionada con el oficio original.
- Buscar el historial por datos estructurados y, cuando haya texto validado por OCR, por contenido.
- Las alertas no enviarán automáticamente comunicaciones al estudiante ni emitirán o enviarán reiterativas.

No se asume un plazo normativo único para todos los oficios. El plazo o fecha de seguimiento se registrará por oficio conforme al caso y a la información disponible.

**Base provisional para desarrollo (sujeta a validación institucional):** se propone exigir tipo, asunto, fecha correspondiente (recepción o emisión) y origen/remitente o destino, según el tipo; la fecha de registro será automática. Número oficial y adjunto serán opcionales. La primera versión conservará actuaciones y mostrará indicadores derivados, sin estados manuales; las correcciones deberán dejar trazabilidad y las anulaciones conservar el registro; los avisos se mostrarán en una bandeja compartida restringida a usuarios autorizados y podrán identificar al responsable asignado. No se purgarán documentos automáticamente sin una política aprobada. Estos criterios se apoyan en referencias comparativas de gestión documental, no constituyen normativa de UAGRM y pueden cambiar tras la revisión de Dirección, Secretaría, Archivo/Secretaría General, Asesoría Jurídica y soporte técnico. El detalle se mantiene en [FEAT-CORR-001](./modules/FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md) y [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md); la conservación y los respaldos se rigen por la validación pendiente de DEC-T-002.

### 3.2. Casos especiales académicos

- Registrar solicitudes, estudiante, semestre, materias solicitadas, recaudos, observaciones, decisión, firmas requeridas y derivaciones al CPD.
- Controlar el flujo administrativo desde recepción hasta respuesta o ejecución informada por el CPD.
- Mantener historial de solicitudes aceptadas, rechazadas, observadas y ejecutadas.
- Registrar topes o frenos autorizados para una materia/grupo y periodo, de modo que aparezcan como advertencia al revisar nuevas solicitudes.

Reglas y criterios:

- El límite provisional de cinco materias aplica a las solicitudes de casos especiales académicos. No se extiende por defecto a cambios de carrera u otros trámites especiales.
- No se identificó normativa explícita que respalde este límite. Se manejará como parámetro provisional y configurable, sin presentarlo como norma confirmada.
- El parámetro debe conservar historial de cambios: valor anterior y nuevo, usuario que lo modificó, fecha y vigencia.
- La Dirección realiza la recepción y las verificaciones que le corresponden, y gestiona la derivación al CPD u otra instancia. La validación o ejecución externa no se atribuirá automáticamente a la Dirección.
- El sistema registrará quién tomó o comunicó cada resultado y si proviene de una decisión interna o de una respuesta externa.
- Las verificaciones de cupos normales, prerrequisitos, choques y bloqueos deben distinguirse según la información que realmente esté disponible en el sistema. Las validaciones propias del sistema central del CPD no se asumirán verificadas si no hay integración o informe confirmado.
- Se reciben las solicitudes durante la ventana comunicada, sin excluir automáticamente a ninguna. Fuera de ella no se reciben. La lista se ordena por PPA como ayuda, y los casos especiales se revisan además según las normas aplicables ([temporadas de recepción, 2026-12-12](./decisions/DECISION_REGISTER.md)).
- La selección y las excepciones se acuerdan en una reunión de autoridades; el sistema guarda la decisión, responsables, fecha, periodo y evidencia disponible. Los cupos son internos de la Dirección y no se registran (2026-12-12). No admite, rechaza ni asigna automáticamente.
- La entrevista menciona reuniones con Dirección, Decanato y Vicedecanato; se debe confirmar quiénes participan y firman en cada proceso/convocatoria.
- La respuesta posterior del CPD es un resultado externo separado de la decisión interna y puede confirmar, observar o rechazar lo solicitado según sus verificaciones.

### 3.3. Trámites especiales de estudiantes

Incluye cambios de carrera, carrera paralela, cambio de residencia, traspasos y exención de pruebas de ingreso CUP/PSA. Cada solicitud se registra como expediente con tipo de trámite, requisitos aplicables, documentos, fechas, observaciones, decisión humana, derivación y respuestas externas. El cambio individual de modalidad se registra como tipo de trámite solo si el alcance final lo confirma.

- La entrevista indica que existen requisitos universitarios base y que cada oficina podría añadir o retirar requisitos locales, pero no define los límites de esa facultad. El sistema distinguirá requisito base de requisito local, su fuente, vigencia y versión; no permitirá omitir un requisito base marcado como obligatorio sin autorización validada.
- Una solicitud conservará la versión del catálogo de requisitos aplicada al momento de su recepción. La posibilidad de actualizar requisitos se implementará inicialmente como administración de catálogos con historial, no como sustitución retroactiva de solicitudes existentes.
- Las fechas de recepción proceden de una comunicación o resolución de autoridades superiores. Una ampliación debe registrarse con su autorización, evidencia, vigencia y usuario que la incorpora.
- Estados de una solicitud (2026-12-12): `Recibida`, `En revisión`, `Observada`, `Aprobada`, `Rechazada`, `Finalizada` y `Anulada`. La derivación y la respuesta externa se anotan en el historial. Son etiquetas operativas provisionales; no forman una máquina universal ni autorizan por sí solas una transición o decisión.
- “Exención de pruebas de ingreso” se refiere, según la aclaración actual, a profesionales que solicitan no rendir CUP o PSA. CUP incluye cursos y exámenes; PSA es un examen directo. La elegibilidad exacta, documentos obligatorios y autoridad final deben confirmarse contra la convocatoria/requisito vigente.
- El PPA de 60 puntos es una referencia para apoyar el análisis, no una condición automática ni una decisión del sistema.
- En cambio de carrera, carrera paralela, cambio de residencia y traspaso se recepcionan todas las solicitudes, sin excluir a quienes tengan un PPA menor a 60, y al cierre se comparan los PPA de mayor a menor respecto a los cupos disponibles (corregido según el [contraste del 2026-12-12](./decisions/DECISION_REGISTER.md); antes se atribuía a los casos especiales). El orden es una ayuda para deliberación, no una selección automática. Las autoridades competentes registran la determinación y el sistema conserva el resultado y su evidencia.
- Se podrán registrar datos geográficos requeridos para estadísticas de cambio de residencia, limitados a lo necesario para ese propósito.
- El flujo campus/CPD se registrará como derivación y respuesta externa, sin atribuir la decisión externa a la Dirección; la asociación exacta entre trámites y unidades sigue pendiente.
- No se habilitará acceso de postulantes o estudiantes al sistema. La recepción y el seguimiento se realizan por personal interno.

### 3.4. Planificación académica

- Mantener por separado el plan de estudios versionado y la oferta académica concreta de cada periodo.
- Registrar versiones históricas de mallas por carrera; cada versión puede contener materias/códigos, ubicación semestral, electivas y relaciones de prerrequisito. Presentar la malla en una vista visual con semestres y dependencias, sin inferir reglas de admisión desde el diagrama.
- Registrar periodos académicos, materias ofertadas, grupos, docentes asignados, horarios, modalidad autorizada y capacidad planificada; preservar el historial de ofertas.
- Representar el horario de un grupo como una o varias sesiones con día y hora de inicio/fin, no como texto libre inseparable. La asignación de un docente a varios grupos o materias debe conservarse por oferta y periodo.
- Usar una planificación/oferta anterior como referencia para crear la siguiente, sin sobrescribir ni modificar retrospectivamente la anterior.
- Mostrar advertencias consultivas de posibles solapamientos horarios y capacidades; no cambiar asignaciones ni abrir/cerrar grupos automáticamente.
- Registrar la modalidad como catálogo extensible. La oferta virtual en Sistemas queda fuera de operación inicial hasta resolver la diferencia entre aclaraciones anteriores y la reunión más reciente: hoy sería gestionada por Ingeniería Informática y se mencionó una posible eliminación hacia 2028.
- Registrar materias compartidas y procesos diferentes de mesa examinadora, curso de verano y mesa extraordinaria.
- Para mesa examinadora, permitir preparar una lista/comunicado revisable de materias y sesiones habilitadas para inscripción. Como referencia no normativa, una sesión puede mostrar sigla y nombre de materia, docente(s) comunicado(s), día/fecha, hora, aula y una observación sobre a quién aplica. Conservar la fuente y el periodo; no generar números oficiales, decidir elegibilidad ni inscribir estudiantes. La inscripción ordinaria se realiza en CPD.
- Mostrar advertencias cuando los datos disponibles indiquen demanda superior a la capacidad o exista un tope autorizado.
- Registrar propuestas de apertura de grupos, cambios y aprobaciones sin ejecutar cambios en el sistema central de forma automática.

La capacidad no es una constante global: puede variar por materia, grupo, horario, docente y periodo. Los valores observados de 100 o 120 estudiantes no serán codificados como límites universales. Se registrará la capacidad planificada y, si aplica, el tope autorizado, junto con su contexto y vigencia.

Como base de diseño provisional para el Incremento 4, el plan curricular (MOD-08), el directorio de docentes activos (capacidad base de MOD-09) y la oferta por periodo (MOD-06) son entidades distintas y versionadas. La Dirección registra/administra la malla; permisos de revisión/publicación y participación de Coordinación deben validarse. La versión histórica no se reemplaza al modificar la vigente. Los detalles de prerrequisitos (por ejemplo, si varias condiciones son simultáneas o alternativas) y de selección/completado de electivas no se fijan hasta contrastarlos con la fuente curricular oficial.

El periodo académico debe seleccionarse como periodo institucional (por ejemplo, el identificador de una oferta como “1-2026”). El sistema podría sugerir un periodo a partir de la fecha usando ventanas configurables, pero no debe tratar enero-junio/julio-diciembre como regla confirmada ni confundir el periodo de recepción de una solicitud con el periodo académico solicitado/ofertado.

El directorio de docentes activos no es una lista de postulantes: debe derivarse de una fuente institucional autorizada, conservar vigencias y no inferir condición laboral vigente desde una oferta histórica. Las campañas de postulantes y la carga manual de CV PDF pertenecen a MOD-10/Incremento 5; el CV completo permanece restringido a Dirección conforme a DEC-F-014. Las asignaciones de oferta son históricas por periodo. El PDF “Maestro de Ofeta 1-2026” sirve para analizar columnas y filas de oferta; el CSV `planificacion de horarios.csv` es una planificación personal y solo orienta la vista/calendario. Ninguno se considera automáticamente un catálogo oficial ni debe importarse sin verificación humana.

Para una mesa examinadora, la Dirección parte de materias previstas, recibe un cronograma oficial, consulta la disponibilidad horaria de los docentes y remite una propuesta a CPD; la inscripción ordinaria de estudiantes se realiza en CPD. La mesa extraordinaria es individual: se presenta carta, se verifica provisionalmente que falten como máximo dos materias y la Dirección remite una lista al CPD. Un curso de verano se solicita al Consejo de Carreras; la decisión sobre docentes, horarios y grupos recae en las autoridades correspondientes. El sistema registra el trabajo y las respuestas, pero no suplanta los procesos externos.

La información de docentes, carga horaria, número de estudiantes y grupos se solicita al CPD cuando se necesita; puede registrarse el informe recibido y su fecha/origen. No se presupone que el sistema académico externo mencionado como “ANSI” sea el origen de una integración disponible.

Para interinatos, suplencias y año sabático se propone registrar la necesidad de cobertura/ausencia, periodo, materia o grupo afectado, docente relacionado, documento de respaldo y respuesta/designación recibida. No se tramitarán derechos laborales ni se decidirá la designación dentro del sistema.

### 3.5. Docentes postulantes, interinatos y suplencias

- Mantener una lista interna de personas interesadas, sus currículums, méritos, áreas de interés, convocatorias y antecedentes de invitaciones o designaciones.
- Registrar convocatoria, periodo, requisitos publicados para esa convocatoria, recepción de postulaciones y resultado comunicado.
- Los currículums llegan por correo oficial, al que accede el Director. En la aplicación inicial, la carga/registro se realiza manualmente y el acceso al CV completo se restringe a Dirección; no se integra automáticamente el buzón.
- La última convocatoria se describió con requisitos de formación y documentos de respaldo; la transcripción mezcla el tipo de maestría requerido. Registrar el texto exacto de cada convocatoria publicada y no fijar esa lista como regla permanente.
- Usar estados iniciales simples y modificables: convocatoria `Preparación`, `Abierta`, `Cerrada`; postulación `Recibida`, `En revisión`, `Observada`, `Seleccionada`, `No seleccionada` o `Retirada`. Son una propuesta inicial, no una regla laboral.
- Guardar requisitos por convocatoria como copia/versionado de la convocatoria; no convertir la lista mencionada en la entrevista en reglas permanentes ni evaluar candidatos automáticamente.
- El sistema organiza información y evidencia; la evaluación y designación son decisiones humanas.

### 3.6. POA, acreditación y otros registros institucionales

- POA: almacenar el documento y los datos aprobados, registrar actividades y estado de ejecución, generar reportes y comparar periodos anteriores. No se plantea reemplazar el cálculo contable ni la elaboración técnico-financiera realizada con apoyo de JAF.
- Titulados y actas: conservar registros y documentos que faciliten estadísticas históricas de graduación y acreditación.
- Investigación, trabajos de grado, pasantías y trabajo dirigido: mantener registros básicos, documentos y estados necesarios para seguimiento y estadísticas.
- Eventos: registrar actividad, fecha, expositor, espacio solicitado y asistentes. El flujo inicial puede cargar una lista recibida mediante formulario/QR con nombre, registro, celular y correo; validar minimización de datos y autorización antes de hacer obligatorios esos campos.
- Certificados: permitir asociar el certificado emitido y preparar listados; la generación y envío automático por correo quedan como propuesta posterior hasta confirmar formato, emisor y autorización.
- Migración de mallas: registrar plan de origen y destino, periodo, equivalencias y observaciones, sin asumir equivalencias no aprobadas.

## 4. Componentes inteligentes y automatización

Los componentes especializados deberán ser auxiliares y desacoplados del flujo administrativo principal. Si un servicio especializado falla, el registro y seguimiento manual debe seguir disponible. Ningún componente tomará decisiones administrativas autónomas.

### 4.1. OCR y búsqueda documental — candidato prioritario

**Uso:** extraer texto de documentos impresos o mecanografiados escaneados para facilitar su consulta y búsqueda histórica.

**Flujo recomendado:**

1. Un usuario autorizado carga un archivo y lo vincula a un oficio, expediente u otro registro.
2. El servicio OCR procesa una copia de trabajo y conserva intacto el original.
3. El sistema muestra el original junto con el texto extraído, destacando segmentos de baja confianza.
4. Un usuario autorizado corrige y valida el texto.
5. Solo el texto validado se indexa para búsqueda; se conserva su relación con el original y con la versión validada.

El OCR no debe garantizar lectura de manuscritos. Deben controlarse formatos, tamaño, acceso a archivos y datos personales. Si falla el procesamiento, el usuario podrá conservar el documento y continuar el trámite sin OCR.

**Mejora respecto al diseño inicial:** el OCR es una función de apoyo para documentos; la extracción de informes del CPD puede reutilizar el mismo principio, pero deberá validar formatos estructurados como hojas de cálculo por medio de importadores específicos. La extracción no se confirmará automáticamente como dato oficial.

### 4.2. Alertas operativas y análisis predictivo

**Primera etapa — alertas basadas en reglas:**

- vencimiento o seguimiento de oficios;
- requisitos faltantes o trámites pendientes;
- capacidad planificada alcanzada o superada según los datos disponibles;
- topes o frenos autorizados vigentes;
- fechas de convocatoria y ventanas de recepción.

Estas alertas deben mostrar el motivo, el registro relacionado y la fecha relevante. Son avisos internos; no ejecutan cambios ni notifican automáticamente a usuarios externos.

**Etapa posterior — predicción de demanda:**

- Estimar posible sobredemanda o déficit de cupos por materia y periodo a partir de datos históricos.
- Mostrar los datos usados, periodo de referencia, factores explicativos, incertidumbre y limitaciones.
- Presentar recomendaciones solo como apoyo al Director y Coordinación.
- No abrir grupos, cambiar cupos ni alterar la oferta académica automáticamente.

No se debe fijar F1 ≥ 0.80 como garantía de validez sin definir datos, clase positiva, método de evaluación y comparación con una referencia sencilla. La evaluación deberá usar periodos futuros separados del entrenamiento y documentar el desempeño por materia cuando la cantidad de datos lo permita. Si no hay datos suficientes o el modelo no supera una evaluación acordada, se mantendrá el análisis descriptivo o por reglas.

### 4.3. Importación asistida de informes del CPD

En una etapa inicial, los usuarios internos podrán cargar informes recibidos del CPD. Según el formato (por ejemplo, hoja de cálculo, PDF digital o escaneado), el sistema podrá extraer o preparar datos para revisión. El flujo será: importar, mostrar datos detectados y advertencias, validar/corregir por un usuario autorizado y confirmar la incorporación.

Los formatos admitidos deberán definirse con muestras reales. Un documento escaneado requerirá OCR y validación visual; un archivo tabular debe usar reglas de columnas y validación de datos. Una integración directa con CPD queda para una fase futura y depende de autorización y disponibilidad técnica.

### 4.4. Automatización robótica de procesos (RPA)

**Usos posibles:** consolidar reportes periódicos, detectar registros pendientes o duplicados, preparar dossiers PDF y generar borradores de correo.

**Salvaguardas y mejoras:**

- Preferir APIs autorizadas del sistema para datos internos; usar automatización de navegador solo cuando sea necesaria para interactuar con una aplicación externa sin API.
- El robot accederá mediante endpoints protegidos y permisos mínimos; no tendrá acceso directo irrestricto a la base de datos.
- Toda ejecución tendrá bitácora, resultado, errores y opción de reintento sin duplicar operaciones.
- La generación de documentos y borradores no equivale a aprobación, firma oficial ni envío. Un funcionario debe revisar y confirmar.
- SHA-256 puede utilizarse para verificar que un archivo no cambió respecto de un hash de referencia; no constituye por sí solo una firma digital ni acredita la identidad del firmante.

### 4.5. Asistente de consulta en lenguaje natural

El asistente podrá ayudar a localizar expedientes, estados, oficios, materias, grupos y reportes mediante operaciones de consulta explícitamente permitidas.

- Todas las peticiones pasarán por el backend y aplicarán los permisos del usuario autenticado.
- No tendrá credenciales directas de base de datos ni ejecutará SQL libre.
- Las respuestas deberán enlazar a los registros fuente y advertir cuando no haya datos suficientes.
- Será de solo consulta en la primera versión; no aprobará, modificará ni creará registros.
- Se recomienda comenzar con texto. La entrada por voz queda para una etapa posterior, tras definir procesamiento, almacenamiento y eliminación de audio.

## 5. Requisitos funcionales propuestos

Los requisitos siguientes consolidan y depuran el catálogo previo. “Primera versión” identifica las capacidades prioritarias para el alcance interno. Las funciones inteligentes avanzadas se dejan para fases posteriores.

| ID | Requisito funcional | Prioridad/fase |
|---|---|---|
| RF-01 | El sistema deberá autenticar a los tres tipos de usuarios internos y permitir el cierre y control de sesiones. | Primera versión |
| RF-02 | El sistema deberá contemplar la administración de cuentas, roles y permisos por Dirección; el alcance exacto y los permisos por acción deben validarse. | Primera versión / validar alcance |
| RF-03 | El sistema deberá registrar auditoría de accesos y operaciones sensibles, incluyendo actor, fecha, acción, entidad y resultado cuando aplique. | Primera versión |
| RF-04 | El sistema deberá permitir registrar una transferencia de autoridad de Dirección con autorización, vigencia e historial. | Posterior / según necesidad institucional |
| RF-05 | El sistema deberá registrar oficios recibidos y emitidos con sus datos de identificación, remitente, destinatario, fechas, estado y adjuntos. | Primera versión |
| RF-06 | El sistema deberá vincular documentos y expedientes con oficios, solicitudes y registros relacionados. | Primera versión |
| RF-07 | El sistema deberá permitir seguimiento de oficios, registrar respuestas y relacionar reiterativas con el oficio original. | Primera versión |
| RF-08 | El sistema deberá permitir establecer fechas de seguimiento por oficio y generar alertas internas al vencerlas sin respuesta registrada. | Primera versión |
| RF-09 | El sistema deberá registrar solicitudes estudiantiles recibidas por el personal interno, sin requerir cuentas de estudiante en la primera versión. | Primera versión |
| RF-10 | El sistema deberá registrar tipos de trámite, requisitos base y locales, su fuente/vigencia, convocatorias y ventanas autorizadas; se propone conservar la versión aplicada a cada expediente, sin sustituirla retroactivamente. | Primera versión |
| RF-11 | El sistema deberá registrar documentos requeridos, observaciones, decisiones humanas, responsables, derivaciones y respuestas externas por proceso. | Primera versión |
| RF-12 | El sistema deberá conservar historial de cambios de estado por proceso y evitar transiciones no autorizadas; los estados iniciales serán simples y configurables, no universales. | Primera versión |
| RF-13 | El sistema deberá permitir registrar decisiones humanas de aprobación, rechazo u observación con el responsable y motivo cuando corresponda. | Primera versión |
| RF-14 | El sistema deberá permitir configurar el límite provisional de cinco materias para solicitudes de casos especiales académicos, conservar su historial y mostrarlo como parámetro vigente. | Primera versión |
| RF-15 | El sistema deberá mostrar el PPA como referencia de análisis y permitir ordenar solicitudes por PPA al cierre junto con los cupos disponibles, sin convertir el orden en decisión automática de admisión. | Primera versión |
| RF-16 | El sistema deberá registrar topes autorizados de cupos asociados a materia, grupo, horario y periodo cuando corresponda, con origen, vigencia y responsable. | Primera versión |
| RF-17 | El sistema deberá registrar la oferta por periodo vinculando materias, grupos, docentes, sesiones de horario, modalidad autorizada y capacidad contextual, y conservar sus versiones históricas. El catálogo de modalidad será extensible; la oferta virtual en Sistemas requiere resolver DEC-F-010. | Primera versión presencial; virtual pendiente |
| RF-18 | El sistema deberá permitir crear una planificación/oferta tomando otra como referencia, sin sobrescribir los registros históricos. | Primera versión |
| RF-19 | El sistema deberá registrar materias compartidas, programar mesas examinadoras y preparar para revisión una lista/comunicado de materias y sesiones habilitadas para inscripción, con sigla, nombre, docente(s) comunicado(s), fecha/hora, aula y observación cuando corresponda; además, registrar por separado solicitudes de curso de verano y solicitudes individuales de mesa extraordinaria. La inscripción ordinaria a mesas se realiza en CPD. Para mesa extraordinaria se usará provisionalmente el criterio de hasta dos materias pendientes. | Primera versión por etapas; publicación, campos y flujos por validar |
| RF-20 | El sistema deberá conservar versiones de planes de estudio por carrera, incluyendo materias, semestre, electivas y prerrequisitos; permitir consultar su estructura en una vista organizada por semestre; y registrar migraciones entre planes y equivalencias aprobadas con periodo y observaciones. | Primera versión por etapas; fuente y reglas curriculares por validar |
| RF-21 | El sistema deberá administrar expedientes restringidos de postulantes docentes, convocatorias, requisitos por convocatoria, currículums y resultados comunicados; el acceso al CV completo será inicialmente exclusivo de Dirección. | Primera versión, acceso restringido |
| RF-22 | El sistema deberá almacenar POA aprobados, actividades y estados de ejecución, y permitir generar comparaciones y reportes sin reemplazar la elaboración contable. | Primera versión |
| RF-23 | El sistema deberá registrar datos de titulados, actas, trabajos de grado, investigación, pasantías, trabajo dirigido, eventos, asistentes y certificados asociados cuando corresponda, para consulta y estadísticas. | Primera versión, por etapas |
| RF-24 | El sistema deberá permitir cargar documentos y conservar su original, metadatos, tipo, procedencia y registro asociado. | Primera versión |
| RF-25 | El sistema deberá procesar documentos admitidos por OCR y almacenar el texto separado del original. | Primera versión / OCR inicial |
| RF-26 | El sistema deberá permitir revisar y corregir el texto OCR, mostrar confianza o segmentos dudosos e indexar para búsqueda solo tras validación humana. | Primera versión / OCR inicial |
| RF-27 | El sistema deberá proporcionar búsqueda estructurada por campos y filtros según permisos del usuario. | Primera versión |
| RF-28 | El sistema deberá permitir cargar informes del CPD y revisar/validar los datos extraídos antes de confirmarlos. | Evolución prioritaria |
| RF-29 | El sistema deberá generar alertas operativas por reglas configuradas y permitir registrar su atención. | Primera versión |
| RF-30 | El sistema podrá analizar datos históricos para estimar déficit de cupos y explicar los factores de la estimación sin modificar la planificación. | Posterior |
| RF-31 | El sistema podrá consolidar datos y preparar reportes o borradores mediante procesos automatizados con bitácora y supervisión humana. | Posterior |
| RF-32 | El sistema podrá ofrecer consultas en lenguaje natural mediante funciones autorizadas de solo lectura y enlaces a los registros fuente. | Posterior |
| RF-33 | El sistema deberá generar reportes y exportaciones autorizadas de datos administrativos y estadísticos. | Primera versión |

## 6. Requisitos no funcionales propuestos

| ID | Requisito no funcional |
|---|---|
| RNF-01 | La aplicación será web adaptable y optimizada para equipos de oficina y laptops. Se verifica según las resoluciones de [FRONTEND_UI_UX_STANDARDS.md](./design/FRONTEND_UI_UX_STANDARDS.md), §6. |
| RNF-02 | La interfaz deberá mantener navegación consistente, etiquetas accesibles, foco visible y uso básico mediante teclado. Se verifica con la lista de revisión visual de [FRONTEND_UI_UX_STANDARDS.md](./design/FRONTEND_UI_UX_STANDARDS.md), §7 (CA-16). |
| RNF-03 | Toda autorización se verificará en el backend en cada operación protegida; ocultar controles en la interfaz no será suficiente. |
| RNF-04 | Las contraseñas se almacenarán mediante un algoritmo de hash adaptativo y sal; nunca en texto claro. El algoritmo y parámetros se documentarán en la configuración técnica. |
| RNF-05 | La comunicación de producción entre cliente y servicios se realizará mediante HTTPS con una configuración TLS segura y mantenida. |
| RNF-06 | Los registros de auditoría no podrán editarse o eliminarse mediante operaciones ordinarias de la aplicación; el acceso administrativo a infraestructura deberá controlarse por separado. |
| RNF-07 | Las transiciones de estado y su evento de auditoría deberán persistirse de manera consistente y atómica. |
| RNF-08 | Los datos sensibles, incluidos currículums y POA, tendrán permisos restringidos y no se incluirán innecesariamente en logs. |
| RNF-09 | Los archivos originales y sus metadatos se conservarán sin alteración por el procesamiento OCR; el texto derivado tendrá vínculo y versión. |
| RNF-10 | La caída de OCR, predicción, RPA o asistente no deberá impedir el registro y la gestión manual de funciones administrativas principales. |
| RNF-11 | Se realizarán respaldos de la base de datos y de los archivos; se documentarán y probarán procedimientos de restauración. |
| RNF-12 | Los servicios especializados recibirán solo los datos necesarios y no tendrán acceso irrestricto a la base de datos. |
| RNF-13 | Los resultados de OCR, importación y predicción se identificarán como resultados derivados y requerirán revisión cuando el proceso lo establezca. |
| RNF-14 | Las consultas comunes y búsqueda deberán cumplir umbrales de respuesta definidos y medidos con un conjunto de datos y condiciones de prueba documentados. |
| RNF-15 | Los trabajos de OCR, importación, generación de reportes y predicción que tarden más que una consulta interactiva se ejecutarán sin bloquear la navegación principal y mostrarán estado o error. |
| RNF-16 | La disponibilidad, concurrencia, retención de datos y recuperación se definirán con métricas y periodos verificables antes de producción. |
| RNF-17 | La aplicación y sus servicios se desplegarán de forma reproducible; las credenciales y configuraciones sensibles se mantendrán fuera del código fuente. |
| RNF-18 | Los formatos admitidos, límites de carga, políticas de conservación y eliminación autorizada de archivos se documentarán antes de habilitar cargas en producción. |

## 7. Casos de uso propuestos

Los casos de uso siguientes identifican la interacción principal. Los casos prioritarios deberán desarrollarse posteriormente con precondiciones, flujo alternativo, errores y criterios de aceptación.

| ID | Caso de uso | Actor(es) principales | Fase |
|---|---|---|---|
| CU-01 | Iniciar y cerrar sesión | Director, Coordinador/a, Auxiliar/Secretario/a | Primera versión |
| CU-02 | Administrar cuentas, roles y permisos | Director; perfiles fijos en V1 | Primera versión; política operativa propuesta |
| CU-03 | Consultar auditoría de operaciones | Director; otros según permiso | Primera versión |
| CU-04 | Registrar transferencia de autoridad de Dirección | Director | Posterior / según necesidad |
| CU-05 | Registrar oficio recibido o emitido | Auxiliar/Secretario/a, Coordinador/a, Director | Primera versión |
| CU-06 | Adjuntar y vincular documentos a un oficio o expediente | Auxiliar/Secretario/a, Coordinador/a, Director | Primera versión |
| CU-07 | Actualizar seguimiento, registrar respuesta y emitir registro de reiterativa | Auxiliar/Secretario/a, Coordinador/a, Director según permisos | Primera versión |
| CU-08 | Consultar y filtrar correspondencia | Los tres actores según permisos | Primera versión |
| CU-09 | Registrar una solicitud estudiantil recibida por personal interno, incluyendo el tipo de trámite | Personal interno según matriz inicial | Primera versión |
| CU-10 | Verificar requisitos aplicables y registrar observaciones de un trámite | Personal interno según matriz inicial | Primera versión |
| CU-11 | Registrar decisión humana interna o resultado recibido de una unidad externa | Personal interno según matriz inicial | Primera versión |
| CU-12 | Consultar historial y estado de un expediente | Los tres actores según permisos | Primera versión |
| CU-13 | Registrar tipos y versiones de requisitos base/locales, convocatorias y ventanas autorizadas | Usuario interno según matriz por validar | Primera versión |
| CU-14 | Configurar y consultar el parámetro provisional de cinco materias para casos especiales académicos | Director configura; Coordinación consulta/aplica según proceso | Primera versión; propuesta revisable |
| CU-15 | Registrar o consultar PPA como referencia y ordenar solicitudes para análisis humano junto con cupos disponibles | Personal interno según matriz inicial | Primera versión |
| CU-16 | Registrar un tope autorizado de cupos y consultar su vigencia | Director configura; Coordinación consulta y registra según proceso | Primera versión; propuesta revisable |
| CU-17 | Crear planificación de oferta de un periodo desde una previa y registrar el cronograma/autorización recibidos | Personal interno según matriz por validar | Primera versión |
| CU-18 | Administrar/consultar la malla curricular versionada, visualizar su estructura por semestre y gestionar materias ofertadas, grupos, docentes, sesiones de horario y capacidades | Personal interno según matriz por validar; Dirección administra la malla como propuesta inicial | Primera versión; oferta virtual pendiente |
| CU-19 | Registrar materias compartidas; programar sesiones de mesa examinadora y preparar su lista/comunicado revisable (materia, docente(s), fecha/hora, aula y observación); gestionar por separado mesa extraordinaria y curso de verano | Personal interno según matriz por validar; estudiantes se inscriben en CPD | Primera versión por etapas; publicación y flujos por validar |
| CU-20 | Consultar versiones de planes de estudio y registrar migración entre planes y equivalencias | Coordinador/a, Director | Primera versión por etapas |
| CU-21 | Registrar convocatoria/postulación docente y documentación con acceso al CV completo restringido a Dirección | Dirección; permisos de datos mínimos por validar | Primera versión, restringido |
| CU-22 | Consultar y actualizar seguimiento de POA | Director; Coordinador/a según permiso | Primera versión |
| CU-23 | Registrar titulados, actas, trabajos, pasantías, eventos, asistentes y certificados asociados | Personal interno según matriz por validar | Primera versión / por etapas |
| CU-24 | Cargar un documento para OCR y revisar su estado de procesamiento | Los tres actores según permisos | Primera versión |
| CU-25 | Corregir y validar texto OCR antes de indexarlo | Los tres actores autorizados | Primera versión |
| CU-26 | Buscar registros mediante campos, filtros y texto OCR validado | Los tres actores según permisos | Primera versión |
| CU-27 | Cargar un informe recibido del CPD y revisar datos detectados antes de confirmarlos | Personal interno autorizado | Evolución prioritaria; formatos por validar |
| CU-28 | Consultar alertas y registrar su atención | Los tres actores según permisos | Primera versión |
| CU-29 | Consultar análisis predictivo de cupos y sus factores explicativos | Director, Coordinador/a | Posterior |
| CU-30 | Generar, revisar y exportar reportes | Los tres actores según permisos | Primera versión |
| CU-31 | Ejecutar y consultar una consolidación o generación automatizada | Director o usuario expresamente autorizado | Posterior |
| CU-32 | Revisar resultado, gestionar incidencia y reintentar una ejecución automatizada | Director o usuario expresamente autorizado | Posterior |
| CU-33 | Consultar registros mediante asistente de texto | Los tres actores según permisos | Posterior |
| CU-34 | Registrar y consultar resultados recibidos del campus u otra unidad externa | Auxiliar/Secretario/a, Coordinador/a, Director según permisos | Primera versión |

Los servicios OCR, RPA, predicción y asistente son componentes internos del sistema, no actores humanos adicionales. Cualquier proceso automático deberá identificarse como tal en la bitácora.

## 8. Prioridades y etapas sugeridas

La planificación ejecutable por entregables, dependencias, criterios de salida y bloqueos se mantiene en [IMPLEMENTATION_ROADMAP.md](./execution/IMPLEMENTATION_ROADMAP.md). La secuencia siguiente es orientativa; no excluye capacidades del alcance objetivo.

### Incremento 0 — decisiones mínimas y esqueleto reproducible

- Validar primera matriz de permisos, arquitectura/stack inicial, mecanismo de sesión y almacenamiento de documentos.
- Crear repositorio y estructura de aplicaciones únicamente después de aprobar las versiones y comandos de desarrollo.
- Acordar convenciones de migración, pruebas, secretos, configuración y CI.

### Incremento 1 — acceso, auditoría y configuración base

- Acceso de los tres actores, autorización de backend y auditoría mínima.
- Catálogos configurables con fuente y vigencia, sin panel dinámico complejo de permisos.
- Acceso completo a currículums restringido a Dirección.

### Incremento 2 — correspondencia y gestión documental

- Registro de oficios recibidos/emitidos, adjuntos, referencias y actuaciones.
- Seguimiento por fecha de cada oficio, respuesta y reiterativa relacionada.
- Almacenamiento manual seguro y búsqueda estructurada inicial.

### Incremento 3 — solicitudes estudiantiles y casos especiales

- Registro interno de solicitudes, versiones de requisitos y ventanas autorizadas.
- Exención de pruebas CUP/PSA como tipo de trámite, tras validar su formulario vigente.
- Recepción de todas las solicitudes. Comparación humana por PPA y cupos en los trámites de ingreso, revisión por normas de los casos especiales, y registro separado del resultado CPD.

### Incremento 4 — planificación y servicios académicos

- Periodos, materias, grupos, horarios, capacidades contextualizadas e historial.
- Programación de mesa examinadora, mesa extraordinaria y curso de verano como flujos distintos.
- Registro de necesidades de cobertura docente con estados iniciales simples y editables.
- Modalidad virtual solo tras resolver el conflicto de alcance DEC-F-010.

### Incremento 5 — postulantes y seguimiento institucional

- Convocatorias y postulaciones docentes, con carga manual y CV visible solo a Dirección en el alcance inicial.
- POA como almacenamiento, comparación y reportes, sin reemplazar cálculo contable.
- Titulados, investigación, eventos, asistencia y registro de certificados, sujeto a validar los datos mínimos.

### Incremento 6 — documentos inteligentes e importación asistida

- OCR con original inalterado, estado/errores y validación humana.
- Importación de informes del CPD solo al disponer de muestras autorizadas y esquema de campos.
- Búsqueda sobre texto/documentos validados, respetando permisos.

### Incremento 7 — alertas y reportes avanzados

- Alertas operativas con motivo, fuente, vencimiento y responsable.
- Reportes descriptivos y exportaciones autorizadas.
- Analítica predictiva únicamente después de evaluar datos y criterios acordados; nunca modifica planificación.

### Incremento 8 — RPA, asistente e integraciones autorizadas

- RPA para procesos específicos con supervisión, permisos mínimos, bitácora e idempotencia.
- Asistente de texto de solo lectura y enlaces a fuentes.
- Voz e integración externa directa como evoluciones sujetas a evaluación de privacidad y autorización.

## 9. Decisiones y aspectos por validar

1. **Arquitectura de arranque:** aprobar stack/versiones, estructura de aplicaciones, base de datos, almacenamiento de archivos, autenticación/sesiones y comandos de desarrollo.
2. **Permisos iniciales:** confirmar las operaciones de cada rol y la restricción del CV completo a Dirección; no trasladar automáticamente permisos del correo o del sistema académico externo.
3. **Exención CUP/PSA:** obtener el formulario vigente y confirmar elegibilidad exacta, documentos obligatorios y autoridad que resuelve.
4. **Requisitos de trámites:** separar requisitos centrales obligatorios de requisitos locales y confirmar quién puede modificarlos.
5. **Casos especiales:** confirmar quiénes participan en la decisión, manejo de empates/excepciones y evidencia de cupos y PPA; no introducir corte mínimo.
6. **Mesa extraordinaria:** confirmar evidencia oficial del límite provisional de dos materias y formato de solicitud/remisión.
7. **Mesas y cursos:** validar cronogramas, campos de docentes, respuestas del CPD y responsabilidades del Consejo de Carreras.
8. **Modalidad virtual:** resolver la discrepancia entre la aclaración anterior y la entrevista del 7-dic-2026; mantener extensibilidad sin activar flujo virtual de Sistemas en la primera versión.
9. **Cobertura docente:** validar qué datos de interinato, suplencia y año sabático registra Dirección y qué pertenece a RR.HH.
10. **Eventos y certificados:** confirmar datos personales mínimos, lista de asistencia, plantilla y autorización para emitir/enviar certificados.
11. **Sistema “ANSI”:** confirmar nombre oficial, propietario, datos, autorización y si existe una interfaz/informe; no integrarlo hasta entonces.
12. **Archivos/CPD:** confirmar proveedor, formatos, tamaño, retención y obtener muestras autorizadas de informes antes de desarrollar importadores.
13. **Alertas, RPA y asistente:** especificar reglas, destinatarios, procesos autorizados, datos y supervisión humana.
14. **Calidad de producción:** fijar objetivos cuantitativos de rendimiento, disponibilidad, recuperación y evaluación ML antes de usarlos como aceptación.

### Aclaraciones registradas

- El PPA de 60 es una referencia de análisis, no una regla automática de aceptación o rechazo.
- El límite provisional de cinco materias corresponde a los casos especiales académicos; no se aplica por defecto a otros trámites.
- La exención aclarada es exención de pruebas de ingreso CUP/PSA; la elegibilidad y los requisitos vigentes aún deben validarse.
- CUP comprende cursos con exámenes; PSA es un examen directo.
- Se reciben todas las solicitudes. En los trámites de ingreso el PPA se considera al cierre junto con los cupos disponibles; los casos especiales se revisan por normas. La decisión final es humana.
- Mesa examinadora, mesa extraordinaria y curso de verano son flujos distintos con dependencias externas.
- Las postulaciones docentes llegan por correo oficial; el correo no se integrará inicialmente y se propone restringir el CV completo a Dirección.
- La oferta virtual en Sistemas está en conflicto de alcance; no se implementa en la primera versión hasta resolverlo.
- Las fechas y ampliaciones se registran con la comunicación/resolución que las autoriza.
- La Dirección recopila información para remitirla al campus, y recibe resultados de aprobados, observados y anulados. La categoría exacta del trámite al que corresponde este flujo aún debe confirmarse.
- Para mesa extraordinaria se considera provisionalmente que al estudiante le falten hasta dos materias para concluir su plan.
- La capacidad de cupos puede variar por materia, grupo, horario y periodo; no existe en esta especificación un límite global fijo.

## 10. Documentos de referencia

- [Análisis de entrevistas con autoridades](./Analisis_Entrevistas_Autoridades_Sistemas.md)
- [Transcripción de la reunión del 7-dic-2026](./Ultima%20reunion%20Taller%20-%207%20de%20dic%202026.txt) (transcripción automática; verificar términos dudosos con la fuente original)
- [Funciones de los componentes inteligentes y de automatización](./funciones_de_los_componentes_inteligentes_y_de_automatizaci_n.md)
- [Catálogo de requisitos y casos de uso inicial](./cat_logo_de_requisitos_y_casos_de_uso.md)

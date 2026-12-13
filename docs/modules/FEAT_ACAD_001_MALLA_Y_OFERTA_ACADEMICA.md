# FEAT-ACAD-001: Malla curricular, directorio docente y oferta académica

**Versión:** 0.1  
**Estado:** Propuesta de alcance del Incremento 4; aún requiere validar fuentes, permisos y reglas académicas. **En implementación desde el 2026-12-09 por instrucción del usuario**, que sustituyó temporalmente la condición original ("no iniciar implementación hasta cerrar el Incremento 3"). El Incremento 3 queda pausado e intacto. Avance: Etapa A (MOD-08) implementada parcialmente; etapas B (MOD-09) y C (MOD-06) implementadas como estructura provisional; etapa D (MOD-07) implementada parcialmente: registro de mesa examinadora, mesa extraordinaria y curso de verano con el mismo formato de sesiones, los dos últimos con documento de autorización; flujos completos (estados, CPD, Consejo) sin implementar. Todo validado en local, sin commit y no apto para producción; ver "Estado de implementación".  
**Módulos:** MOD-08 (planes de estudio), MOD-09 (directorio/cobertura docente), MOD-06 (planificación y oferta) y MOD-07 (mesas y cursos).
**RF relacionados:** RF-17, RF-18, RF-20; RF-19 solo para los flujos MOD-07 incluidos en su alcance.  
**CU relacionados:** CU-17, CU-18, CU-20; CU-19 para MOD-07.  
**Decisiones relacionadas:** DEC-F-001, DEC-F-004, DEC-F-010, DEC-F-011, DEC-F-014, DEC-F-017, DEC-F-020, DEC-F-023 y DEC-F-024 en [DECISION_REGISTER.md](../decisions/DECISION_REGISTER.md).

## Objetivo

Separar el plan curricular de la oferta académica de cada periodo. Mantener el historial de mallas y ofertas, visualizar la secuencia curricular y permitir planificar grupos, docentes y horarios desde catálogos reutilizables, sin tomar decisiones académicas ni modificar automáticamente los sistemas institucionales externos.

## Límite respecto al Incremento 3

- El Incremento 3 continúa como trabajo independiente y no debe modificarse ni reestructurarse como parte de esta ficha.
- No sustituir los nombres/datos libres ya registrados en solicitudes ni realizar migraciones que dependan de una nueva entidad de estudiante.
- El directorio central de estudiantes y la relación de solicitudes existentes con ese directorio se planificarán después de cerrar y revisar el Incremento 3. La identidad del estudiante no es una dependencia de MOD-08 ni de MOD-06.

## Secuencia propuesta del Incremento 4

### Etapa A — MOD-08: malla curricular versionada

- Registrar carrera, plan y versión, fuente documental, vigencia y actor que la incorporó. La Dirección administra la malla como propuesta inicial; permisos de revisión/publicación requieren validación.
- Registrar materias por versión: sigla/código, nombre y semestre al que pertenece. Los campos académicos adicionales (créditos, carga horaria, unidad responsable u otros) se incorporan solo cuando exista fuente autorizada.
- Registrar materias electivas y su agrupación en el plan. No inventar cuántas deben elegirse, créditos requeridos ni equivalencias.
- Registrar las relaciones de prerrequisito representadas en la fuente curricular y visualizarlas con flechas en un diagrama organizado por semestre.
- Conservar versiones anteriores y su representación aunque se cree una versión nueva. Una corrección no debe cambiar retrospectivamente el plan aplicado a periodos anteriores.
- La fuente “Malla curricular de materias FICCT” compartida sirve de ejemplo visual. Confirmar que sea la versión vigente y si el alcance inicial cubre solo Ingeniería en Sistemas o más carreras de FICCT.

### Etapa B — MOD-09: directorio mínimo de docentes activos

- Mantener docentes activos como registros institucionales distintos de las postulaciones y los CV de MOD-10.
- Basar el alta y la vigencia en una fuente confirmada por Dirección/Coordinación y la instancia competente; una asignación en el PDF de oferta no acredita por sí sola el estado laboral vigente.
- Conservar historial de vigencias y correcciones sin borrar asignaciones históricas.
- Definir los atributos mínimos y permisos antes de implementar. Los docentes no reciben cuentas del sistema en el alcance actual.
- No copiar CV ni documentos de postulaciones al directorio activo. El vínculo de una persona postulante con una asignación activa requiere confirmación institucional.

### Etapa C — MOD-06: oferta por periodo y vista horaria

- Registrar un periodo institucional explícito, por ejemplo `1-2026`, y asociarlo a la versión de malla pertinente.
- El sistema puede sugerir un periodo a partir de la fecha únicamente mediante ventanas configurables; la persona usuaria debe confirmar el periodo oficial. Enero-junio y julio-diciembre no se fijan como regla hasta validarlo.
- Seleccionar materias existentes; registrar grupo con el código que corresponda, sin derivar el código del grupo automáticamente.
- Asociar docentes del directorio activo y representar el horario como una o varias sesiones: día de semana, hora de inicio y hora de fin. No guardar un bloque de texto que impida validar/mostrar sesiones.
- Conservar modalidad, capacidad planificada y fuente/vigencia cuando existan datos autorizados. No imponer un cupo global.
- Crear una oferta nueva desde una anterior como copia revisable; conservar ambas y sus asignaciones históricas.
- Mostrar una vista semanal/calendario y advertencias de posibles choques o datos incompletos. No cambiar horarios, docentes, capacidad ni apertura de grupos automáticamente.
- La representación puede extenderse a modalidades distintas, pero no activar oferta virtual de Sistemas hasta resolver DEC-F-010.

### Etapa D — MOD-07: flujos dependientes de la planificación

- Mantener separados mesa examinadora, mesa extraordinaria y curso de verano según DEC-F-017. MOD-07 usa materias de MOD-08; la mesa examinadora puede reutilizar sesiones/docentes de MOD-06/MOD-09 cuando correspondan y la fuente se confirme.
- Para mesa examinadora, registrar el periodo/proceso y las sesiones que Dirección comunica como habilitadas para inscripción. El comunicado compartido por el usuario sirve de referencia visual: encabezado con número/título y fecha; filas con sigla, materia, docente(s) comunicados, día/fecha, hora, aula y observación.
- Permitir preparar una vista previa imprimible de la lista/comunicado para revisión humana. El canal oficial de publicación, plantilla institucional, firmas, numeración y aprobación siguen pendientes; no enviar ni publicar automáticamente ni generar correlativos oficiales.
- Mantener el número de comunicado como referencia ingresada desde una fuente autorizada. El número de fila visible puede ser una posición de presentación, no un correlativo institucional.
- La fecha es el dato de la sesión; el día de semana se puede presentar derivado de ella para evitar inconsistencias.
- Registrar la observación como texto/referencia comunicada por autoridad (p. ej., a quién se dirige la inscripción), sin verificar elegibilidad ni interpretar sus categorías. Los estudiantes siguen inscribiéndose en CPD; el sistema no tiene cuentas de estudiantes.
- No inferir el rol del docente comunicado (docente de la materia, examinador u otro) ni copiarlo automáticamente desde una asignación de MOD-06. Vincular con MOD-09 solo si se selecciona explícitamente y la fuente institucional lo permite.
- Los cambios de horario y nuevos comunicados deben conservar trazabilidad y no borrar datos anteriores; el mecanismo oficial de corrección/reemplazo está pendiente.
- Registrar fuente, autorización y respuesta externa; no atribuir al sistema decisiones de CPD o del Consejo.
- La mesa extraordinaria sigue siendo una solicitud individual por carta y derivación al CPD; el límite de hasta dos materias pendientes es provisional. El curso de verano sigue sujeto al Consejo y a las autoridades competentes.
- No ampliar los procesos de MOD-07 más allá de los flujos descritos en el roadmap y las decisiones aplicables.

## Lectura de los archivos de referencia

- `../documentos cartas/Maestro de Ofeta 1-2026.pdf`: maestro de oferta con filas de materia/grupo/docente y horarios distribuidos por día. La tabla incluye siglas de varias áreas, algunos grupos virtuales, filas sin horario y datos que requieren revisión; confirmar su cobertura (Sistemas o toda FICCT) y vigencia. Es una muestra de estructura, no una importación institucional aprobada.
- `../documentos cartas/planificacion de horarios.csv`: planificación personal del usuario en forma de cuadrícula y listas auxiliares. Sirve para diseñar una experiencia visual de selección de grupos y semana; no representa el maestro oficial ni se debe importar como oferta.
- El comunicado de mesa examinadora compartido en la conversación muestra cómo la Dirección presenta materias habilitadas para inscripción. Solo se toma su estructura visible como referencia; no se copian nombres, fechas, aulas ni números del ejemplo como datos semilla, ni se afirma que su formato sea la plantilla oficial vigente.
- Los documentos originales contienen nombres de personas. No copiarlos a pruebas, fixtures, logs ni commits sin autorización y revisión de privacidad. La importación asistida/OCR pertenece a MOD-13/Incremento 6; no es requisito de esta primera implementación.

## Modelo conceptual (no es esquema de base de datos aprobado)

`Carrera → PlanEstudioVersion → Materia/UbicaciónSemestral → Electiva/Prerrequisito`

`PeriodoAcademico → OfertaVersion → Grupo → SesionHorario`

`Grupo → AsignacionDocente → DocenteActivo`

`Campaña → Postulación → DocumentoCV` permanece en MOD-10/Incremento 5 y separado del directorio activo.

El modelo debe mantener historial y referencias a las versiones utilizadas. Los nombres son conceptos funcionales y no prescriben tablas, claves ni tecnología.

## Criterios de aceptación propuestos

1. Se puede consultar la versión anterior de una malla después de registrar otra; no se alteran ofertas históricas.
2. La vista visual coloca materias en semestres y distingue asignaturas electivas y relaciones de prerrequisito con una leyenda verificable.
3. La oferta de un periodo puede construirse desde una versión de malla y contiene materia, grupo, docente y sesiones horarias estructuradas.
4. Una materia puede tener más de un grupo y un docente puede aparecer en distintas asignaciones, con el periodo y horario correspondiente.
5. Se puede crear una nueva oferta tomando una previa sin sobrescribirla.
6. La vista semanal muestra los grupos elegidos y advierte solapamientos/datos incompletos sin resolverlos automáticamente.
7. El periodo sugerido por fecha es configurable, editable y no reemplaza el periodo institucional confirmado.
8. Los permisos se prueban en el backend. El acceso a CV sigue restringido conforme a DEC-F-014.
9. Ninguna asignación histórica se usa como prueba automática de que una persona mantiene vínculo laboral vigente.
10. Los datos provenientes de documentos de referencia requieren revisión humana y procedencia registrada antes de considerarse oferta vigente.
11. Una mesa examinadora puede guardar varias sesiones en un borrador de lista y mostrar materia, docente(s) comunicado(s), fecha/hora, aula y observación según los datos proporcionados.
12. La vista imprimible distingue los datos del comunicado de cada sesión; no inventa correlativos ni valida automáticamente el texto de elegibilidad.
13. Una modificación conserva la versión/dato previamente registrado y su fuente; la inscripción y validación de elegibilidad siguen fuera del sistema, en CPD.

## Validaciones pendientes antes de dar por lista la ficha

- Fuente oficial, vigencia y carreras incluidas en la malla.
- Semántica de cada flecha/prerrequisito, requisitos simultáneos o alternativos, correquisitos y excepciones.
- Cómo se agrupan y completan materias electivas.
- Identificadores oficiales, fechas y ventanas del calendario académico; reglas para sugerencia automática.
- Alcance exacto del maestro de oferta y cómo registrar materias compartidas entre carreras/unidades.
- Fuente, campos mínimos, permisos y vigencia del directorio de docentes activos.
- Permisos para editar, revisar y publicar mallas/ofertas; responsables de las decisiones institucionales.
- Modalidad virtual según DEC-F-010 y fuente de capacidad según DEC-F-004.
- Reglas de corrección/publicación de ofertas y cuándo una planificación pasa a ser oficial.
- Política DEC-T-002 antes de cargas de documentos en producción.

## Estado de implementación

### Etapa A — MOD-08, primer recorrido (2026-12-09)

**Estado:** listo para desarrollo y validado en local para el alcance descrito, sin commit. **No apto para producción.** Etapa A no completa.

**Trazabilidad:** RF-20 (parcial: versiones, materias, semestre, electivas y prerrequisitos; sin migraciones ni equivalencias); CU-18 (parcial: solo la malla); CU-20 (parcial: consulta de versiones).

**Implementado:**

- **Registro de versiones (solo Director):** una versión de la malla de una carrera se registra completa en una sola operación (`POST /api/mallas`), con:
  - código y nombre de la carrera (texto libre) y código de plan opcional;
  - fuente documental obligatoria;
  - vigencia declarada por la fuente (opcional) y observación;
  - versión base opcional;
  - materias (sigla, nombre, semestre, electiva y grupo electivo opcional);
  - prerrequisitos por sigla, de la materia requerida a la que la requiere, con nota opcional.
- **Numeración y conservación:** la numeración es correlativa por carrera.
- **Inmutabilidad:** la base de datos rechaza UPDATE, DELETE y TRUNCATE. Un cambio se registra como versión nueva, que puede partir de otra copiándola en el formulario; la versión de origen no se modifica.
- **Validaciones técnicas:**
  - sigla única por versión;
  - prerrequisitos solo entre materias de la misma versión;
  - ninguna materia es prerrequisito de sí misma;
  - sin relaciones repetidas;
  - las materias no electivas indican semestre;
  - el grupo electivo solo se admite en electivas.
- **Consulta (tres perfiles):** lista de versiones (filtrable por carrera) y detalle con:
  - una vista por semestre con flechas SVG;
  - leyenda (materia, electiva y prerrequisito según la fuente);
  - resaltado de las relaciones de una materia al enfocarla;
  - una tabla textual de prerrequisitos;
  - un aviso de que el registro no acredita oficialidad y de que el sistema no aplica las relaciones.
- **Auditoría:** `MALLA_VERSION_REGISTRADA`.
- **Archivos:** migración `V5__malla_curricular.sql` y paquete API `malla/`; en el cliente web, `api/malla.ts` y `componentes/malla/`.

**No implementado o bloqueado:**

- Carga de una malla oficial, por la fuente y la vigencia pendientes.
- Catálogo de carreras: el alcance (Sistemas u otras de FICCT) está pendiente.
- Marca de versión "vigente" o "publicada", con sus reglas y permisos de publicación.
- Semántica de las flechas y reglas de electivas: cuántas elegir, créditos y equivalencias.
- Correquisitos u otros tipos de relación.
- Migraciones entre planes y equivalencias (RF-20, CU-20).
- Edición o revisión por Coordinación (DEC-F-023).
- Campos académicos adicionales, como créditos y carga horaria, sin fuente autorizada.

**Siguiente etapa sugerida:** MOD-09, el directorio mínimo de docentes activos. Antes de implementar su comportamiento hay que confirmar con Dirección y Coordinación:
- los atributos mínimos;
- la fuente institucional;
- los permisos;
- la vigencia.

Sin esa confirmación, solo cabe una estructura técnica reversible (DEC-F-024).

### Etapas B (MOD-09) y C (MOD-06), estructura provisional (2026-12-09)

**Estado:** implementadas como estructura técnica reversible y validadas en local, sin commit. **No apto para producción.** Las etapas no están completas.

**Trazabilidad:** RF-17 y RF-18 (parciales); CU-17 (parcial: oferta desde una previa); CU-18 (parcial: grupos, docentes, sesiones y capacidad).

**Directorio de docentes (MOD-09):**

- **Datos:** nombre completo e identificador institucional opcional. No se guardan contacto, CV ni condición laboral.
- **Historial de vigencias (solo inserción):** el alta y cada baja o reactivación se registran con fecha y fuente.
  - Cada evento debe cambiar el estado y no puede fecharse antes del vigente.
  - El estado actual es el del último evento.
- **Asignaciones:** el detalle lista los grupos de ofertas registradas en que figura el docente, como dato histórico.
- **Permisos (provisionales):** consultan los tres perfiles; registran Director y Coordinación.
- **Auditoría:** `DOCENTE_REGISTRADO` y `DOCENTE_VIGENCIA_REGISTRADA`.

**Oferta por periodo (MOD-06):**

- **Versión de oferta:** se registra completa y no se modifica después. Se numera por carrera y periodo y se construye sobre una versión de malla.
  - Puede indicar la oferta en que se basa, que debe ser de la misma carrera; esa oferta no se modifica.
  - El periodo es texto que la persona confirma; no se deduce de la fecha.
- **Grupo:**
  - materia de esa malla;
  - código tomado de la fuente, que no se genera y es único por materia;
  - modalidad del catálogo;
  - capacidad opcional, que exige su origen;
  - docente opcional, que debe estar activo al registrar;
  - sesiones por día ISO, con hora de inicio y fin.
- **Modalidades:** catálogo extensible. "Virtual" existe deshabilitada y se rechaza (DEC-F-010).
- **Advertencias consultivas:**
  - un docente con grupos que se cruzan;
  - sesiones superpuestas de un mismo grupo;
  - grupo sin docente;
  - grupo sin horario.
  
  No se advierten cruces entre grupos de un mismo semestre, porque suelen ser horarios alternativos.
- **Interfaz** (patrón P3 de [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md); V7 resuelto el 2026-12-11: salir del formulario con cambios sin registrar pide confirmación; direcciones `/oferta`, `/oferta/referencia`, `/oferta/nueva?base=`, `/oferta/:id` y `/malla`, `/malla/nueva?base=`, `/malla/:id`):
  - **Centro de planificación (2026-12-11, a pedido del usuario):** el registro y la consulta comparten indicadores, selector de semestre y pestañas: Materias y grupos, Horario, Advertencias, y Cambios (registro con referencia) o Estado y documentos (consulta).
  - **Materias:** una fila por materia, con buscador y filtros. Su estado (Sin grupos, Incompleta, Con cruces, Completa, Fuera de la malla) resume las advertencias existentes; no es una regla nueva.
  - **Grupos:** se editan de a uno en un panel lateral, con advertencias en vivo. «Aplicar» deja el grupo en memoria; la oferta se guarda completa al registrarla.
  - **Horario:** semana, día o lista, por semestre, materia, grupo o docente. Los grupos con el mismo horario comparten un bloque que abre su detalle.
  - **Advertencias:** por tipo, con acceso a cada grupo. Siguen siendo consultivas.
  - "Registrar oferta" ofrece primero elegir una oferta anterior como referencia (o empezar desde cero). También se puede partir del detalle de una oferta.
  - Al usar una referencia se copian sus grupos y se quitan los docentes que ya no están activos. El periodo y la fuente se indican de nuevo, y la referencia no se modifica (RF-17).
  - El formulario señala los grupos nuevos, modificados y quitados respecto de la referencia, y permite restaurar los quitados. Los filtros no afectan lo que se registra: siempre se registran todos los grupos.
- **Permisos (provisionales):** consultan los tres perfiles; registran Director y Coordinación.
- **Auditoría:** `OFERTA_REGISTRADA`.

**Archivos:**

- migración `V7__docentes_y_oferta.sql`;
- paquetes API `docentes/` y `oferta/`;
- en el cliente web, `api/docentes.ts`, `api/oferta.ts`, `componentes/docentes/` y `componentes/oferta/`.

**No implementado o bloqueado:**

- Corrección de datos de un docente, atributos mínimos definitivos, fuente institucional oficial y permisos (DEC-F-024).
- Sugerencia de periodo por fecha (criterio 7): requiere un calendario configurable que no está definido.
- Publicación u oficialización de una oferta, con sus reglas de corrección.
- Materias compartidas, aulas, cronograma y autorizaciones de autoridades superiores (CU-17).
- Oferta virtual de Sistemas (DEC-F-010) y fuente o unidad de la capacidad (DEC-F-004).
- Importación del maestro de oferta: no se realiza ni se usaron sus datos.

### Etapa D — MOD-07: mesas y curso de verano, estructura provisional (2026-12-09)

**Estado:** implementada parcialmente como estructura técnica reversible, validada en local, sin commit. **MOD-07 no está completo** y no es apto para producción. RF-19 y CU-19 quedan cubiertos solo en el registro de sesiones de los tres flujos.

**Formato indicado por el usuario (2026-12-09).** Sustituye al primer diseño del mismo día, que incluía descripción de la lista, datos del comunicado (número, título, fecha, fuente), observación de texto libre y docentes escritos "tal como fueron comunicados". Anotado en DEC-F-017.

**Implementado:**

- **Tres flujos distintos (migración V8, solo aditiva y de solo inserción):** mesa examinadora, mesa extraordinaria y curso de verano se registran, listan y consultan por separado (pestañas en la sección "Mesas y cursos"), con el mismo formato: carrera, periodo escrito por la persona y versión de malla (MOD-08).
- **Sesiones:** materia de la malla, fecha, hora de inicio, hora de fin opcional, aula opcional y "Dirigida a": **Todos** o **Solo repitentes**. Ese dato se muestra tal como se marcó; el sistema no verifica quién puede inscribirse, no inscribe a nadie y no rechaza solicitudes (la inscripción es en CPD; no hay cuentas ni registro de estudiantes).
- **Día de la semana:** no se guarda ni se ingresa; se deriva de la fecha.
- **Docentes:** hasta cinco por sesión, elegidos del directorio activo (MOD-09) con un buscador por nombre (sin distinguir tildes ni mayúsculas, muestra solo coincidencias); sin texto libre. La API exige que existan y estén activos, y que no se repitan. Nada se copia de la oferta (MOD-06) ni se infiere la función del docente.
- **Documento de autorización:** obligatorio al registrar una mesa extraordinaria o un curso de verano; la mesa examinadora no lo admite. Se valida y guarda como el documento fuente de la malla (DEC-T-002: formato real, tamaño, SHA-256, original fuera de la base de datos) y su descarga se audita. Una versión nueva conserva el documento anterior o referencia uno nuevo; los anteriores siguen en el historial. Si la carga de documentos está deshabilitada, esos dos flujos no se pueden registrar y la interfaz lo explica.
- **Historial:** cada cambio es una versión nueva completa con motivo obligatorio; las anteriores siguen consultables; conflicto 409 (`VERSION_DESACTUALIZADA`) si se registró otra versión mientras se editaba; la base de datos rechaza UPDATE, DELETE y TRUNCATE.
- **Vista previa imprimible:** tabla de sesiones (N.º, sigla, materia, docente(s), día, fecha, hora, aula, dirigida a) con la marca "Borrador para revisión — no es un comunicado oficial"; «N.º» es la posición, no un correlativo; sin plantilla institucional. Imprimir no publica ni envía.
- **Permisos (provisionales):** los tres perfiles consultan; Director y Coordinación registran. Endpoints: `GET /api/mesas-cursos?tipo=…`, `GET /api/mesas-cursos/configuracion-documento`, `GET /api/mesas-cursos/{id}?version=n`, `GET /api/mesas-cursos/{id}/documentos/{documentoId}`, `POST /api/mesas-cursos` y `POST /api/mesas-cursos/{id}/versiones` (multipart); sin PUT ni DELETE. Auditoría: `MESA_CURSO_REGISTRADO`, `MESA_CURSO_VERSION_REGISTRADA`, `MESA_CURSO_DOCUMENTO_RECHAZADO` y `MESA_CURSO_DOCUMENTO_DESCARGADO`.

**Criterios de aceptación cubiertos:** 11 (varias sesiones con materia, docente(s), fecha/hora, aula y a quién se dirige), 12 (vista imprimible sin correlativos ni validación de elegibilidad) y 13 (las modificaciones conservan la versión previa; inscripción y elegibilidad fuera del sistema). Criterio 8 (permisos en el backend) para estos flujos.

**Límites y pendientes (DEC-F-017, DEC-F-020, DEC-F-009):**

- **Fuente de la mesa examinadora:** al quitar los datos del comunicado, la mesa examinadora no registra fuente ni número de comunicado; solo queda quién la registró y cuándo. Confirmar si debe conservarse alguna referencia de origen.
- **Mesa extraordinaria:** se registran las materias y sesiones autorizadas con su documento. La solicitud individual por carta, el estudiante, la evidencia del criterio provisional de "hasta dos materias" y la remisión/respuesta de CPD no están implementados (requieren el registro de estudiantes, posterior al Incremento 3).
- **Curso de verano:** se registran las materias, sesiones y docentes que figuran en el documento de autorización; el sistema no decide docentes, grupos ni aprobaciones. La solicitud al Consejo y su resolución como pasos propios no están implementadas.
- **Mesa examinadora:** estados del flujo, cronograma oficial (DEC-F-020), consulta de disponibilidad docente, propuesta y respuesta de CPD, materias compartidas o de otras carreras.
- **Decisiones:** plantilla/firma/canal de publicación, significado institucional de "Solo repitentes", función de los docentes registrados, permisos definitivos y mecanismo oficial de corrección.

### Interfaz del registro de mesas y cursos (2026-12-13)

Rediseño aprobado por el usuario (RF-19, CU-19). Un solo formulario sirve a los tres procesos y a sus versiones nuevas. No cambian la API, las reglas ni el documento.

- **Usuario y tarea principal:** Director y Coordinación arman la lista de sesiones y comprueban cómo quedará el documento.
- **Volumen esperado:** por confirmar; el límite técnico es de 300 sesiones.
- **Patrón:** P1 para los listados y P3 para el registro, con edición de a una sesión.
- **Estructura:**
  - Encabezado con «Borrador sin registrar» e información general (periodo, malla, documento o motivo).
  - Lista de sesiones: cada fila resume materia, fecha, horario, docentes y estado, y se abre para editarla. Solo hay una abierta a la vez.
  - Vista previa al lado desde 1100 px, a escala y con la sesión abierta resaltada. Puede ampliarse u ocultarse; en pantallas menores queda debajo y empieza oculta.
  - Barra fija con el resumen de estados, «Registrar» y «Cancelar».
- **Acción principal:** «Registrar». Secundarias: agregar, quitar y ordenar sesiones. Quitar pide confirmación si la sesión tiene datos.
- **Estados propios:** son ayudas visuales; no se guardan ni se envían.
  - Pendiente: falta un dato obligatorio.
  - Error: hay un dato no válido, o falta uno al intentar registrar. Se señala junto al campo y se abre la primera sesión afectada.
  - Advertencia: no impide registrar. Faltan docentes o aula (salvo en el curso de verano), o un docente o un aula se repiten en el mismo horario.
  - Completa.
- **Choques de horario:** se comparan solo las sesiones del registro en edición, no otras mesas ni la oferta. Sin hora de fin se compara la hora de inicio. El aula se compara por su texto.
- **Componentes comunes:** EncabezadoPagina, Campo (ahora con error), Datos, Etiqueta, BuscadorDocentes, Confirmacion y Notificacion.
- **Excepciones:** ninguna.

### Planes, materias compartidas, cartas y cobertura docente (2026-12-11)

**Estado:** estructura provisional indicada por el usuario el 2026-12-11, validada en local, sin commit. El Incremento 4 **no está completo** ni es apto para producción. Migración V11. Donde difiera de lo descrito arriba para la etapa D, prevalece esta sección.

- **Planes de mesas y cursos de verano (MOD-07, DEC-F-017):** cada versión tiene un estado: Borrador → En espera de aprobación → Aceptado, Observado o Rechazado. Enviada, la versión queda fija hasta la respuesta. Corregir crea una versión nueva en borrador (también desde una aceptada, que se conserva); una rechazada no se corrige: se registra un plan nuevo. Aceptar exige adjuntar la respuesta en PDF; observar o rechazar exige indicar el motivo. El sistema registra la respuesta de las autoridades, no aprueba.
- **Visibilidad:** Secretaría/Auxiliar solo ve las versiones aceptadas y sus documentos; lo aplica el backend.
- **Curso de verano:** se propone sin documento, y fecha, hora y docentes son opcionales, porque los deciden las autoridades. La mesa extraordinaria sigue exigiendo su documento al registrarse.
- **Oferta (MOD-06):** usa los mismos estados y admite adjuntar cronograma y autorización en PDF; los anteriores se conservan. Los tres perfiles siguen consultando todas las ofertas.
- **Materias compartidas:** en cada grupo de la oferta se indica con qué carrera o facultad se comparte y quién lo dicta.
- **Cartas de mesa extraordinaria:** carta en PDF, fecha, nombre y registro del estudiante; búsqueda y lista imprimible para CPD. Los tres perfiles las registran. No es un registro central de estudiantes, no verifica elegibilidad ni se enlaza con solicitudes (Incremento 3).
- **Cobertura docente (MOD-09, DEC-F-018):** interinato, suplencia o año sabático sobre un grupo de una oferta, con estados Por cubrir → Propuesto → Designado (con resolución en PDF) → Finalizado. Advierte grupos sin reemplazo, coberturas por terminar o vencidas y cruces de horario del reemplazo. No designa, no verifica requisitos, no calcula pagos, no usa postulantes y no modifica la oferta.

**Supuestos técnicos revisables:** el aviso de término usa 15 días; los PDF siguen los límites de DEC-T-002. Los plazos de licencias que muestra el formulario son referencia externa sin confirmar en la UAGRM y el sistema no los aplica.

**Pendiente:** migración de malla (por decisión del usuario), validación institucional de los estados y permisos, oferta virtual (DEC-F-010), y retención de documentos (DEC-T-002).

### Decisiones validadas: vigencia, equivalencias, docentes y oficio al CPD (2026-12-11)

**Fuente:** respuestas del usuario tomadas de las entrevistas con la Dirección ([registro de decisiones](../decisions/DECISION_REGISTER.md), §Validación del Incremento 4). Migración V12, no destructiva. Prevalece sobre lo descrito arriba donde difiera. El Incremento 4 **sigue sin estar completo** ni es apto para producción.

- **Malla vigente (MOD-08, RF-20):** solo el Director marca la versión vigente de cada plan o retira la vigencia (plan extinguido), con motivo. Hay una versión vigente por plan; dos planes pueden estar vigentes a la vez durante la migración. Una versión sin código de plan no se puede marcar. Endpoints: `POST /api/mallas/{id}/vigencia` y `/vigencia/retiro`.
- **Prerrequisitos:** las flechas son prerrequisitos estrictos. No hay correquisitos ni reglas especiales de electivas. El sistema no los aplica a inscripciones ni a la oferta; su uso en analítica espera DEC-T-006.
- **Equivalencias (RF-20, CU-20):** el Director registra la equivalencia directa entre una materia de un plan y otra de otro plan de la misma carrera, con la resolución que la respalda. No se repite una equivalencia vigente; una registrada por error se anula con motivo y se conserva. Endpoints: `GET /api/mallas/{id}/equivalencias`, `POST /api/mallas/equivalencias` y `POST /api/mallas/equivalencias/{id}/anulacion`.
- **Docentes (MOD-09):** el alta exige código de docente, nombre, correo institucional, categoría (Titular, Interino, Invitado), fecha de vigencia y fuente. El correo y la categoría se actualizan como historial con su fuente (`POST /api/docentes/{id}/datos`). Los docentes ya registrados quedan sin correo ni categoría hasta que se registren.
- **Oficio al CPD (MOD-07):** en una versión aceptada de mesa examinadora, mesa extraordinaria o curso de verano se registra el código y la fecha del oficio de remisión al CPD; una remisión posterior se agrega. El sistema no genera correlativos ni envía nada (`POST /api/mesas-cursos/{id}/versiones/{n}/oficios`).
- **Interfaz:**
  - Malla: el plan vuelve a mostrarse en la lista y en el detalle, porque la vigencia y las equivalencias son por plan. Esto revierte, solo para el plan, el retiro de campos pedido el 2026-12-09.
  - Malla: etiqueta «Vigente», cajón para marcar o retirar la vigencia, sección de equivalencias con registro y anulación en cajón, e historial de vigencia.
  - Docentes: los campos nuevos y el cajón «Actualizar correo o categoría».
  - Mesas: la sección «Remisión al CPD» en versiones aceptadas.
- **Alcance de carreras:** la malla incluye solo Ingeniería en Sistemas, con los planes 187-3 y 187-4. La restricción se implementó en el cierre (ver abajo).

### Cierre del Incremento 4 (2026-12-11)

**Fuente:** definiciones delegadas por el usuario ([registro de decisiones](../decisions/DECISION_REGISTER.md), §Definiciones delegadas por el usuario para cerrar el Incremento 4). Migración V13, no destructiva. Resuelve los pendientes de la sección anterior.

- **Estados de la oferta (MOD-06):**
  - Tras ACEPTADO, la oferta pasa a EN_CURSO y luego a CERRADO. Lo registran Director o Coordinación, sin documento.
  - Mesas y cursos no usan esos estados: la API responde 400 `ESTADO_NO_APLICA`.
  - Con el periodo en curso, solo el Director registra una versión de corrección. Debe indicar el código del oficio al CPD (`oficioCorreccion`), que se muestra en el detalle. Coordinación recibe 403 `CORRECCION_SOLO_DIRECTOR`, y sin oficio la respuesta es 400 `OFICIO_CPD_REQUERIDO`.
  - Con la última versión del periodo CERRADA no se registran versiones nuevas: 409 `PERIODO_CERRADO`.
  - Permiso nuevo: `CORREGIR_OFERTA_EN_CURSO` (solo Director).
- **Capacidad sobre el freno:**
  - Un grupo con capacidad mayor que `ficct.oferta.capacidad-freno` (100) genera la advertencia `CAPACIDAD_SOBRE_FRENO` mientras la oferta no tenga adjunto un documento `APROBACION_VICEDECANO`.
  - No bloquea el registro.
- **Docente desde su postulación (MOD-09/MOD-10):**
  - Solo el Director registra un docente con `postulacionOrigenId`. En el detalle de la postulación, el botón «Registrar como docente» abre el alta con el nombre ya cargado.
  - El CV no se copia.
  - Una postulación da origen a un solo docente (409 `POSTULACION_YA_USADA`).
  - El origen solo lo ve quien consulta postulantes.
  - Coordinación sigue registrando docentes sin origen.
- **Alcance de la malla:**
  - Configurable con `ficct.malla.carrera-codigo`, `carrera-nombre` y `planes`. Por defecto: SIS, Ingeniería en Sistemas, 187-3 y 187-4.
  - Con la restricción activa, la API rechaza otra carrera (`CARRERA_NO_HABILITADA`) y un plan ausente o no admitido (`PLAN_NO_HABILITADO`).
  - `GET /api/mallas/alcance` informa la restricción. En el formulario, la carrera queda fija y el plan se elige de una lista.
  - Las versiones ya registradas no se modifican.
- **Comunicado:** no hay plantilla PDF firmada. La vista imprimible es la base; la firma y la publicación se hacen fuera del sistema.
- **Conservación y respaldos:**
  - Las demás series documentales se conservan sin plazo de borrado hasta que exista una tabla de disposición aprobada.
  - Procedimiento de respaldo y restauración: [RESPALDOS_Y_RESTAURACION](../operations/RESPALDOS_Y_RESTAURACION.md).
  - La carga de documentos en producción se habilita solo después de la primera prueba de restauración en el servidor real. Es un paso operativo, no de desarrollo.
- **Estado:** Incremento 4 listo para desarrollo. Queda fuera de alcance, y no lo bloquea:
  - la oferta virtual de Sistemas (DEC-F-010), que sigue sin activarse;
  - el directorio central de estudiantes, que depende del Incremento 3.

### Borradores, lectura de archivos y rediseño de la malla (2026-12-12)

**Fuente:** instrucción y propuesta aprobadas por el usuario el 2026-12-12. Migración V21, no destructiva. RF-20, CU-18, CU-24; DEC-F-023. Reemplaza el formulario único de registro descrito en la Etapa A.

- **Borrador:** el Director arma el plan por partes y lo guarda aunque esté incompleto (materias sin sigla, sin semestre o sin duración del plan). Es lo único editable de la malla. Un borrador registrado o descartado ya no cambia ni se borra.
- **Formas de empezar:** en blanco, a partir de una versión registrada (conserva las notas de sus prerrequisitos) o leyendo un archivo XLSX, CSV, PDF, JPG, PNG o TIFF.
- **Lectura de archivos:**
  - No hay un formato oficial. En una hoja se reconocen los títulos de columna Semestre, Sigla, Materia y Prerrequisitos (y, si existen, Electiva, Área y Mención), o un cuadro con un semestre por columna.
  - En un PDF o una imagen se usa el servicio OCR local y la posición del texto: por siglas si el dibujo las tiene, o por recuadros de color en columnas. Las flechas no se leen.
  - Lo leído queda «por comprobar» materia por materia y no se puede registrar hasta que el Director lo confirme. El archivo no se guarda ni se modifica. La bitácora registra el formato y la cantidad de materias, no el contenido.
- **Área y mención:** textos opcionales de cada materia, como los nombra la fuente. El sistema no los interpreta ni aplica reglas por mención.
- **Aprobación:** ocurre fuera del sistema. El borrador se exporta a PDF con la marca «Borrador» para revisarlo; el documento aprobado se adjunta al registrar la versión.
- **Endpoints (solo Director):** `POST /api/mallas/lectura`; `GET` y `POST /api/mallas/borradores`; `GET` y `PUT /api/mallas/borradores/{id}`; `POST /api/mallas/borradores/{id}/descarte` y `/registro`. `PUT` exige la versión que se estaba viendo; si otra ventana guardó antes, responde 409 `BORRADOR_CAMBIADO`. El contrato anterior solo gana `area` y `mencion` opcionales en cada materia.

#### Interfaz

Quién la usa: el Director arma y corrige; Coordinación y Secretaría consultan. Son unas 50 materias en 9 semestres, con más de 60 conexiones. Lo primero que se necesita ver es el diagrama completo.

- **Lista (`/malla`, patrón P1):** los borradores abiertos del Director van antes de las versiones, con quién y cuándo los cambió.
- **Nueva malla (`/malla/nueva`):** tres formas de empezar en una página; al elegir, se crea el borrador y se abre el editor. Reemplaza el formulario con todos los semestres abiertos a la vez.
- **Editor (`/malla/borradores/:id`, patrón P3) y detalle de versión (`/malla/:id`):** comparten las mismas vistas.
  - Encabezado compacto: carrera, plan, duración en años, cantidad de semestres y número de materias. Años y semestres se declaran por separado; no se calcula uno a partir del otro.
  - **Diagrama** (vista inicial, a todo el ancho): zoom, ajustar, tamaño real, centrar, pantalla completa, arrastre, minimapa, leyenda plegable, buscar y resaltar por semestre, área o mención. El panel de la materia aparece solo al elegir una.
  - **Materias:** un semestre a la vez, con una tabla compacta y las acciones de cada fila.
  - **Prerrequisitos:** la misma información de las flechas, en texto.
  - En el detalle de versión se agregan **Equivalencias** y **Datos y vigencia**.
- **Alta y edición de una materia:** en panel lateral, una a la vez. Cada cambio se guarda al confirmarlo; el encabezado indica «Guardado» y la hora.
- **Materias leídas:** etiqueta «Por comprobar» en las dos vistas, con «Dar por comprobada» por materia y por semestre.
- **Registro:** panel lateral que enumera lo que falta y pide el documento aprobado.
- **Exportar a PDF:** hoja horizontal con el diagrama y la lista de materias; se usa «Guardar como PDF» del navegador.
- **Pantallas angostas:** las tablas pasan a tarjetas, el panel de la materia se abre sobre la parte baja del diagrama y el minimapa se oculta.
- **Excepción de desplazamiento:** el diagrama se desplaza dentro de su ventana porque nueve semestres no entran con letra legible. «Ajustar», el minimapa y la pantalla completa lo compensan.
- **Color:** la franja de color indica el área y siempre va acompañada de su nombre en la leyenda, la tabla y el panel. El borde discontinuo sigue indicando electiva.

**Límites:** la lectura de una imagen pequeña produce nombres con errores; por eso se exige comprobarlos. No se comprobó con un Excel real de la Dirección, porque no hay uno disponible.

## Dependencias futuras

- MOD-10 (Incremento 5) administra campañas y CV PDF manuales, sin integración al correo y sin selección automática.
- El registro de estudiantes y el vínculo con MOD-04/MOD-05 se especificarán tras cerrar el Incremento 3; no bloquear la implementación de la malla u oferta ni editar el flujo actual de solicitudes.
- MOD-13 (Incremento 6) podría ayudar con importación después de disponer de archivos autorizados, formatos acordados y revisión humana; no se asume OCR ni una integración externa.

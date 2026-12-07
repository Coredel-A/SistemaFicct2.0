# CONSOLIDADO Y ANÁLISIS DE ENTREVISTAS CON AUTORIDADES
## Levantamiento de Procesos y Reglas de Negocio — Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)

---

## 1. Fuentes Analizadas y Criterio de Depuración

Este documento consolida, depura y estructura toda la información obtenida en las tres grabaciones de entrevistas transcritas ubicadas en `audios/`:

1. **`Charla taller.txt`:** Reunión inicial de alcance general con la Dirección de Carrera y coordinación académica sobre la problemática institucional, acreditación y procesos principales.
2. **`Reunion_Secretaria_y_Director_de_Carrera_de_Sistemas_11_de_sept.txt`:** Entrevista técnica detallada sobre actores, reglas de casos especiales, interacciones con CPD y Vicedecanatura, planificación semestral, POA, modalidad virtual y actas de titulación.
3. **`Reunión con secretaria de Sistemas TALLER.txt`:** Entrevista operativa sobre el flujo físico real de trámites estudiantiles (cambios de carrera, carrera paralela, cambio de residencia, traspasos, exenciones), plazos, criterios de PPA y derivación final a Registro y Trámites.

*Nota de depuración:* Al provenir de transcripción automática de audio, se corrigieron errores fonéticos del transcriptor (por ejemplo: *"excepciones/exención"* $\rightarrow$ **exenciones**; *"poca/point"* $\rightarrow$ **POA**; *"maya/maña"* $\rightarrow$ **malla curricular**; *"cubos"* $\rightarrow$ **cupos**; *"de cano/dice cano/Cánon"* $\rightarrow$ **Decano / Vicedecano**; *"CFD/CPED/7DN"* $\rightarrow$ **CPD**; *"feo"* $\rightarrow$ **Facebook**; *"JAPS"* $\rightarrow$ **JAF**; *"disnomado"* $\rightarrow$ **diplomado**; *"SUV"* $\rightarrow$ **CEUB / SUB**). Asimismo, se omitieron comentarios informales fuera del alcance técnico del proyecto y se resguardó la confidencialidad solicitada por las autoridades.

---

## 2. Contexto Institucional y Motivación Estratégica

1. **Proceso de Acreditación Internacional (MERCOSUR / CEUB):** La carrera se encuentra en proceso de acreditación ante el **MERCOSUR** (y cumplimiento ante el **CEUB / SUB**). Para ello, los pares acreditadores exigen estadísticas históricas respaldadas (por ejemplo, informes de titulados 2021–2026, trazabilidad de eventos, investigaciones, actas y documentación oficial), las cuales actualmente requieren búsquedas manuales extenuantes entre archivos físicos en papel.
2. **Sistematización y Memoria Institucional:** Una vez acreditada la carrera, se consolidará una unidad permanente de seguimiento/acreditación que requerirá consultar estos indicadores de forma continua. Contar con un sistema web propio en la facultad refuerza la evaluación positiva ante los evaluadores externos.
3. **Sobrecarga de Personal y Cuellos de Botella en Inicio/Cierre de Semestre:** Según el organigrama ideal deberían trabajar alrededor de 12 personas considerando las modalidades y planes vigentes, pero en la práctica opera un equipo muy reducido (Director, Coordinación Académica y Secretaría), que debe atender ventanilla y realizar gestiones simultáneas en otras oficinas del campus. Entre el cierre de un semestre y el inicio del siguiente se acumulan casi todos los procesos al mismo tiempo.

---

## 3. Actores, Roles y Unidades Relacionadas

### 3.1. Usuarios Directos del Sistema (Uso Interno de Dirección de Carrera)
* **Director de Carrera:** Máxima autoridad. Tiene control total sobre configuraciones, aprobaciones, dictámenes, revisión del POA, selección de docentes invitados/suplentes y consulta de toda la información y estadísticas.
* **Coordinación Académica (Coordinadores de Carrera/Modalidad):** Apoyan en el registro operativo, seguimiento de flujos detallados, planificación académica, verificación de requisitos y atención de casos por modalidad/plan. **Restricción indicada en entrevista:** No deben poder configurar parámetros críticos globales ni eliminar registros consolidados.
* **Secretaría / Auxiliar Administrativo:** Recibe documentación física y solicitudes en ventanilla, registra correspondencia, verifica recaudos iniciales, ingresa actualizaciones de estado cuando llegan respuestas externas y da respuesta al público.

### 3.2. Actores Externos que Participan en los Flujos (Sin acceso directo obligatorio en v1)
* **Estudiantes:** Inician presencialmente sus solicitudes (casos especiales, cambios de carrera, etc.) entregando documentación física. Actualmente se enteran de resultados mediante comunicados en **Facebook**, grupos oficiales de **WhatsApp** o preguntando en ventanilla. *(Las autoridades sugirieron contemplar a futuro un portal o vista simple de consulta/notificación por registro).*
* **Docentes:** Consultan estados de sus trámites o resoluciones, entregan notas/solicitudes (cambios de horario en mesas o solicitud de tope de alumnos) y postulan dejando su currículum vitae.
* **Unidades Universitarias con las que interactúa la Dirección:**
  * **Decanatura y Vicedecanatura (FICCT):** Otorgan vistos buenos, firman/sellan resoluciones de casos especiales, cambios de carrera y topes de cupos.
  * **CPD (Centro de Procesamiento de Datos):** Emite formularios de casos especiales, procesa inscripciones finales, carga notas de defensa de grado e implementa bloqueos académicos en el sistema central.
  * **JAF (Jefatura Administrativa y Financiera):** A través de personal contable arma la parte técnica-financiera del POA, la cual luego pasa a revisión y firma del Director.
  * **Escalafón Docente, Vicerrectorado y Rectorado:** Destinatarios frecuentes de oficios y trámites institucionales emitidos por la Dirección.
  * **Ventanilla de Registro y Trámites (Campus Universitario):** Instancia final donde se remiten los expedientes aprobados de cambios de carrera, paralelas, residencia y traspasos para su conclusión formal.
  * **Jefatura de Laboratorio / Auditorio:** Autoriza espacios físicos para eventos, seminarios y talleres.
  * **Empresas / Instituciones Externas:** Remiten o responden cartas de convenios, pasantías y trabajos dirigidos.

---

## 4. Procesos Administrativos Detallados y Reglas de Negocio

### Proceso 1: Gestión y Seguimiento de Documentación y Correspondencia (Oficios)
* **Prioridad:** Máxima (señalado explícitamente como el **proceso #1 más importante** por las autoridades).
* **Frecuencia:** Diaria / Constante.
* **Descripción del flujo:**
  1. Recepción y despacho de oficios internos (dentro de la FICCT) y externos (Escalafón, Vicerrectorado, Rectorado, empresas externas, etc.).
  2. Algunos oficios pasan por Decanatura para visto bueno antes de derivarse a la unidad correspondiente.
  3. **Estados identificados en entrevista:** *Enviado / Derivado*, *Recepcionado* (en la unidad destino), *Respondido / Solucionado* (estado final positivo), o *Pendiente / Requiere Reiterativa* (cuando no responden dentro del plazo normativo).
  4. En caso de vencimiento de plazo sin respuesta (por ejemplo, consejo u otras unidades), la Dirección debe emitir una **carta reiterativa**, respaldada por normativa universitaria que obliga a responder.
  5. Búsqueda histórica: actualmente se requiere revisar archivos en papel de años anteriores (incluso de exalumnos); el sistema debe permitir digitalizar/adjuntar y buscar rápidamente por estado, respuesta y remitente/destinatario.

---

### Proceso 2: Gestión de Casos Especiales
* **Frecuencia:** Una vez por semestre (alta concentración en periodo de adiciones/inscripciones).
* **Requisitos documentales presentados por el estudiante:**
  * Carta de solicitud de caso especial especificando las materias solicitadas.
  * Histórico académico.
  * Fotocopia de cédula de identidad.
  * Boleta de inscripción vigente.
* **Flujo paso a paso real (recopilado de Director y Secretaría):**
  1. El estudiante presenta personalmente su solicitud con los requisitos en la Dirección de Carrera.
  2. La Dirección verifica las normas reglamentarias antes de dar curso:
     * **Regla 1 (Límite de materias):** Máximo **5 materias** en caso especial según normativa vigente (anteriormente eran 8 o 7, actualmente reducido a 5).
     * **Regla 2 (No procede si hay cupo normal):** Se rechaza si la materia aún tiene cupos disponibles para inscripción normal.
     * **Regla 3 (No doble levantamiento):** Se rechaza si implica doble levantamiento de prerrequisitos.
     * **Regla 4 (Sin choques / huecos):** Se rechaza si existe incompatibilidad o incumplimiento de estructura reglamentaria. *(Validaciones de bloqueos extra propios del sistema central corresponden al CPD).*
  3. La Dirección envía un **oficio al CPD** solicitando los formularios de caso especial correspondientes.
  4. El **CPD** responde con otro oficio adjuntando los formularios.
  5. La Dirección gestiona las **firmas y sellos** del Director de Carrera y del **Decano / Vicedecano**.
  6. La Dirección remite un **oficio final de ejecución al CPD** adjuntando la lista de registros aceptados y sus números de formulario.
  7. El **CPD** ejecuta la inscripción en las materias (actualizando la lista del estudiante y del docente).
  8. La Dirección publica los resultados aceptados en la página oficial de **Facebook** y grupos de **WhatsApp**; el estudiante tiene un rango de fechas del calendario facultativo para subsanar observaciones o perderá la solicitud (anulación).
* **Regla crítica de "Freno" de Cupos por Docentes:**
  * Si un docente supera los **100 estudiantes** en una materia, puede solicitar por nota al **Vicedecano** que no se inscriban más alumnos.
  * Si el Vicedecano aprueba la restricción, notifica a la Dirección de Carrera para frenar nuevos casos especiales en esa materia/grupo.
  * *Requerimiento derivado:* El sistema debe permitir registrar o alertar ese **"freno" / tope** para impedir que Secretaría o Dirección aprueben casos especiales adicionales sobre una materia cerrada.
* **Necesidad de estadísticas e historial:** Ver qué solicitó cada estudiante históricamente, si fue aceptado o rechazado, y estadísticas por semestre, carrera y materia.

---

### Proceso 3: Trámites Especiales (Cambio de Carrera, Carrera Paralela, Cambio de Residencia, Traspasos y Exenciones)
* **Frecuencia:** Semestral (principios y mediados de año, ~2 veces al año).
* **Definición destacada:** **Exención** corresponde a profesionales ya titulados que solicitan cursar una nueva carrera. **Cambio de residencia** requiere registrar de qué localidad/provincia proviene el estudiante para estadística de incidencia geográfica.
* **Regla general:** Todos estos trámites comparten exactamente **el mismo flujo administrativo**; lo único que varía entre ellos son los requisitos documentales específicos de cada tipo.
* **Flujo paso a paso:**
  1. Las autoridades facultativas habilitan una ventana/rango de fechas de recepción (aproximadamente **1 mes y medio**).
  2. Los estudiantes entregan sus carpetas con requisitos. *(Como criterio referencial en Sistemas se solicita un **PPA mínimo de 60 puntos**, aunque la admisión final depende de los cupos disponibles).*
  3. Durante el rango de recepción **solo se recepciona** (no se aprueban solicitudes individualmente).
  4. Al cierre de la ventana de fechas, se realiza una reunión de análisis entre Directores de Carrera y Decanatura para verificar cuántos **cupos disponibles** tiene cada carrera. *(Nota: Sistemas suele ser la última carrera en cerrar cupos por la alta demanda y espera cupos remanentes cuando aplica).*
  5. Se ordenan las solicitudes de **PPA más alto a PPA más bajo** y se aprueban hasta agotar los cupos disponibles (si sobran cupos o no hay suficientes postulantes con 60, se evalúa según lista ordenada).
  6. Se recaban firmas y sellos del **Director de Carrera**, **Decano y Vicedecano**.
  7. Los expedientes aprobados se envían a la ventanilla de **Registro y Trámites** (en el campus universitario, al lado izquierdo de Cajas) para su procesamiento y cierre final.

---

### Proceso 4: Planificación Académica Semestral (Grupos, Cupos, Materias Compartidas, Mesas y Modalidad Virtual)
* **Frecuencia:** Semestral (con mesas examinadoras ~4 veces por semestre).
* **Flujos incluidos:**
  1. **Grupos, Materias y Cupos:** Se parte copiando la programación del semestre anterior. Si un docente desea cambiar de horario, presenta carta formal de solicitud; si mantiene el horario anterior, se conserva sin cambios. La planificación se envía al **CPD** y pasa por **Consejo de Carrera / Consejo Facultativo**.
  2. **Detección de Déficit y Apertura de Nuevos Grupos:** Cuando hay sobredemanda estudiantil en una materia con un solo grupo o se habilita una materia nueva de la malla curricular, el sistema debe generar **alertas de deficiencia de cupos** para decidir la apertura de un grupo paralelo o contratación de docente invitado.
  3. **Materias Compartidas:** Control de materias que la carrera presta a otras facultades y materias que otras facultades prestan a Sistemas.
  4. **Mesas Examinadoras y Cursos de Verano:** Se recibe la solicitud de los estudiantes, se coordina disponibilidad y rango de fechas con docentes y se remite oficio al CPD para habilitación e inscripción.
  5. **Mesas Extraordinarias:** Aplica específicamente para estudiantes a quienes les faltan alrededor de **2 materias o menos** para concluir su malla completa. Presentan carta y requisitos; se coordina fechas con docentes y CPD; Dirección envía oficio al CPD para su inscripción.
  6. **Modalidad Virtual vs. Presencial:** Sistemas gestiona oferta presencial (y nuevas materias compartidas o transición entre planes), mientras que en la facultad existen asignaturas virtuales soportadas en plataforma propia (con exámenes que pueden ser presenciales o virtuales según cronograma docente y procesos de cambio de modalidad que también requieren registro).

---

### Proceso 5: Gestión de Docentes Interinos, Suplencias, Años Sabáticos y Currículums
* **Frecuencia:** Semestral.
* **Descripción del flujo:**
  1. Administración del banco de **currículums (hojas de vida)** de profesionales postulantes para cubrir materias nuevas, interinatos, suplencias por licencias/autoridades o reemplazos por años sabáticos.
  2. La Dirección evalúa si los postulantes cumplen requisitos reales (como diplomado en educación superior, maestría u otros méritos) para respaldar objetivamente las designaciones ante presiones externas o sesiones de Consejo de Carrera.
  3. **Control temporal de postulaciones:** Se planteó habilitar rangos de fechas específicos de convocatoria/recepción para evitar acumulación indiscriminada fuera de periodo, manteniendo trazabilidad de qué docentes fueron invitados y en qué semestres dictaron clases.
  4. **Confidencialidad:** Información considerada **sensible/restringida** tanto por solicitud de privacidad de los postulantes como por el entorno institucional.

---

### Proceso 6: Seguimiento del Plan Operativo Anual (POA)
* **Frecuencia:** Formulación anual / seguimiento semestral.
* **Descripción real:**
  1. La formulación técnico-contable del POA se realiza con apoyo de una profesional contadora / **JAF**.
  2. La Dirección de Carrera **revisa, aprueba, firma y tiene la responsabilidad de su ejecución**.
  3. **Necesidad puntual para el sistema:** No se busca elaborar cálculos contables complejos desde cero, sino registrar el POA aprobado y permitir al Director visualizar de forma rápida: cuánto presupuesto asignado tiene, qué actividades ya se ejecutaron y qué falta por ejecutar en el semestre (manteniendo esta información bajo acceso reservado).

---

### Proceso 7: Migración entre Planes de Estudio (Mallas Curriculares)
* **Frecuencia:** Semestral / Progresiva.
* **Descripción:**
  1. Registro y control estadístico de estudiantes que migran de la malla antigua hacia el nuevo plan curricular (en implementación progresiva semestre a semestre hasta extinguir la malla antigua).
  2. Manejo de equivalencias entre asignaturas antiguas y nuevas (ejemplo mencionado en entrevista: *Sistemas de Información* $\rightarrow$ *Ingeniería de Requisitos y Modelado*), así como casos de materias nuevas aún no ofertadas.

---

### Proceso 8: Gestión de Titulados, Trabajos de Grado, Investigación y Pasantías
* **Frecuencia:** Semestral (Titulados/Pasantías) y Anual (Investigación).
* **Flujos identificados:**
  1. **Actas de Graduación y Titulados:** Una vez que el estudiante aprueba su modalidad de graduación, la Dirección/CPD registra la nota correspondiente y la Dirección **emite el acta de graduación** (previa entrega física de requisitos). Con esa acta, el estudiante concluye su titulación en campus universitario. Se requiere repositorio estadístico sólido (ej. serie 2021–2026) para acreditación.
  2. **Trabajos de Investigación:** Aunque la unidad de investigación gestiona la parte académica, la Dirección necesita registrar datos básicos con fines estadísticos para acreditación.
  3. **Pasantías y Proyectos/Trabajo Dirigido:** Emisión de carta desde el estudiante al Director, carta del Director hacia la empresa de destino, registro de respuesta y **visto bueno** para formalizar convenios o asignaciones.

---

### Proceso 9: Gestión de Eventos, Talleres, Conferencias y Certificados
* **Frecuencia:** Constante (mínimo **2 eventos al mes**).
* **Descripción del flujo:**
  1. Se diferencia de los eventos propios de Investigación: son actividades organizadas por la Dirección de Carrera.
  2. Flujo administrativo ligero: definir temática, expositor/conferencista (con su currículum) y fecha, y solicitar formalmente el uso de auditorio o laboratorio al jefe correspondiente.
  3. Difusión habitual en redes sociales oficiales (Facebook).
  4. **Necesidad para el sistema:** Control estadístico de expositores frecuentes, asistencia y un **repositorio de certificados digitales** emitidos por la carrera.

---

## 5. Matriz Consolidada de Prioridades y Frecuencia

| Prioridad en Entrevista | Proceso Administrativo | Frecuencia | Alcance en el Sistema |
| :---: | :--- | :--- | :--- |
| **1 (Crítico)** | **Seguimiento de Documentos y Correspondencia (Oficios)** | Diaria / Constante | Digitalización, búsqueda histórica, estados y alertas para cartas reiterativas. |
| **2 (Crítico)** | **Planificación Académica Semestral (Grupos, Cupos, Mesas)** | Semestral (Mesas 4x/sem) | Copiado de horarios base, cupos, alertas de déficit para abrir grupos, control de topes/frenos. |
| **3 (Crítico)** | **Docentes Interinos, Suplencias, Sabáticos y Currículums** | Semestral | Repositorio restringido de hojas de vida, méritos, historial de invitaciones y designaciones. |
| **Alta** | **Casos Especiales y Trámites de Migración/Carrera** | Semestral (Ventana 1.5 meses) | Control de 5 materias max., PPA $\ge$ 60 y ordenamiento por PPA, derivación CPD / Registro y Trámites. |
| **Media** | **Titulados y Actas de Graduación** | Semestral | Emisión de control de actas y reportes estadísticos de graduados (ej. 2021–2026 para MERCOSUR). |
| **Media** | **Seguimiento del Plan Operativo Anual (POA)** | Semestral / Anual | Control ejecutivo de presupuesto disponible, ejecutado y metas pendientes. |
| **Media** | **Migración entre Mallas Curriculares** | Semestral | Registro estadístico y equivalencias plan antiguo vs. plan nuevo. |
| **Baja / Apoyo** | **Eventos, Talleres y Repositorio de Certificados** | Constante ($\ge$ 2/mes) | Registro de expositores, eventos y respaldo de certificados digitales. |
| **Baja / Apoyo** | **Trabajos de Investigación y Pasantías** | Semestral / Anual | Control estadístico básico y cartas de visto bueno empresarial. |

---

## 6. Lineamientos Técnicos, Notificaciones y Seguridad Extraídos

1. **Plataforma Web Responsiva (No App Móvil Obligatoria):**
   * El Director enfatizó que el sistema debe ser **Web** para operar desde las computadoras de oficina de la Dirección y laptops personales, aplicando diseño adaptativo (*responsive*). Una app móvil únicamente tendría sentido como opción futura de consulta rápida/notificaciones para estudiantes, no como herramienta principal administrativa.
2. **Sistema de Alertas y Notificaciones Internas:**
   * Alertar a Dirección y Secretaría cuando **vence el plazo de respuesta de un oficio** para emitir la reiterativa correspondiente.
   * Alertar cuando una asignatura **sobrepasa su capacidad/cupos** (para evaluar apertura de grupo) o cuando un docente cuenta con autorización de **freno por superar 100 alumnos**.
   * Alertar cambios de estado en trámites (recibido, observado, aprobado, rechazado) para evitar que estudiantes o docentes deban consultar presencialmente sin respuesta previa.
   * *(Nota de control humano)*: Las alertas de vencimiento deben notificarse internamente a las autoridades de la carrera, evitando enviar avisos automáticos al estudiante que generen conflictos sin filtro previo.
3. **Confidencialidad y Seguridad:**
   * Acceso restringido a información económica del **POA**, designaciones de **docentes interinos** y archivos de **currículums de postulantes**.
   * Separación clara de permisos: **Director** (control total y auditoría), **Coordinación / Secretaría** (registro y seguimiento, sin permisos de borrado ni alteración de configuraciones críticas).

---

## 7. Glosario de Correcciones de Transcripción (Validación de Audio a Texto)

| Expresión en Transcripción Automática | Interpretación Correcta Verificada | Contexto en las Entrevistas |
| :--- | :--- | :--- |
| *Redirecciones / generir el sistema / FIC* | **Direcciones de Carrera / Ingeniería en Sistemas / FICCT** | Alcance institucional de las entrevistas. |
| *Gestión de poca / mi point* | **Gestión del POA (Plan Operativo Anual)** | Control presupuestario y metas semestrales. |
| *Excepciones / Exención* | **Exención** | Modalidad de ingreso para profesionales titulados que estudian otra carrera. |
| *Nueva mania / maña antigua / Maya* | **Nueva Malla Curricular / Malla antigua** | Transición de planes de estudio (ej. Plan 187-3 / 187-4). |
| *Cubos / cumpleaños* | **Cupos** | Capacidad máxima de estudiantes en materias y asignación de cupos en trámites. |
| *De cano / dice cano / ICD-CAN / de Cánon* | **Decano / Vicedecano** | Firmas de trámites y autorización de "freno" docente (>100 alumnos). |
| *7DN / ACPD / CFD / CPED* | **CPD (Centro de Procesamiento de Datos)** | Emisión de formularios, inscripción en sistema central y registro de notas. |
| *La JAPS* | **La JAF (Jefatura Administrativa y Financiera)** | Unidad con contadora encargada de armar el POA. |
| *SUV* | **CEUB / SUB (Sistema de la Universidad Boliviana)** | Respaldo documental para postulación de acreditación MERCOSUR. |
| *El feo* | **Facebook** | Medio oficial actual donde publican listas de casos especiales y eventos. |
| *Inería de requisitos modelados* | **Ingeniería de Requisitos y Modelado** | Ejemplo de materia equivalente en la nueva malla curricular. |
| *Disnomado* | **Diplomado** | Requisito académico verificado en los currículums de docentes postulantes. |
| *Para hieres* | **"Para ayer"** | Expresión que refleja la urgencia operativa al inicio y fin de semestre. |
| *No cobalteras / reiterativa* | **Nota / Carta reiterativa** | Documento oficial para exigir respuesta ante mora de otra unidad. |


---

## 8. Requisitos Oficiales para Trámites — Ingeniería en Sistemas

### 8.1. Cambio de Modalidad (Virtual a Presencial o Viceversa)
1. Haber vencido dos semestres en su modalidad de origen.
2. Carta de solicitud de visto bueno para proceder al cambio de modalidad, dirigida al Director de Carrera Ing. Leonardo Vargas Peña (dos copias).
3. Carta de solicitud del cambio de plan dirigida al Jefe de Registro y Admisiones UAGRM.
4. Fotocopia de Carnet de Identidad.
5. Histórico académico simple.

### 8.2. Traspaso
1. Tener mínimo 5 materias aprobadas o un semestre de su carrera de origen.
2. Carta de solicitud de plaza de la universidad de origen.
3. Formulario de Traspaso emitido por el Departamento de Registro y Admisiones UAGRM.
4. Carta de solicitud explicando los motivos del proceso de Traspaso, dirigida al Director de Carrera Ing. Leonardo Vargas Peña (dos copias).
5. Fotocopia de Carnet de Identidad.
6. Histórico académico.

### 8.3. Cambio de Residencia
1. Cumplir antigüedad según modalidad de ingreso:
   * a) Ingreso directo: 6 semestres vencidos.
   * b) CUP/PSA: 1 semestre vencido.
   * c) Bachiller destacado: 1 semestre vencido.
2. Solicitud de cambio de residencia al Dpto. de Registro y Trámites.
3. Formulario de solicitud para cambio de residencia (tres copias).
4. Certificado de No Deudor para cambio de residencia.
5. Solicitud de cambio de residencia dirigida al Director Ing. Leonardo Vargas Peña (dos copias).
6. Fotocopia de Carnet de Identidad.
7. Histórico académico simple.

### 8.4. Carrera Paralela
1. Haber vencido 4 semestres de su carrera de origen.
2. Haber aprobado el 70% de sus materias del último periodo académico cursado.
3. No tener otra carrera paralela.
4. Formulario de carrera paralela emitido por el CPD facultativo.
5. Carta explicando el motivo de su solicitud dirigida al Director Ing. Leonardo Vargas Peña, señalando que cumple con los puntos 2 y 3.
6. Fotocopia de Carnet de Identidad.
7. Histórico académico simple.

### 8.5. Cambio de Carrera Interfacultad
1. Haber vencido un semestre en su carrera de origen.
2. Comprar valorado Histórico Académico (40 Bs) y solicitar histórico en sección NOTAS.
3. Comprar valorado Certificado de No Deudor (30 Bs) y dirigirse a Sección Archivo.
4. Comprar Test Vocacional (3 Bs) y dirigirse a Orientación.
5. Con el histórico, el certificado de No Deudor y el test, apersonarse a ventanilla de Registro y Admisiones para solicitar el formulario de Cambio de Carrera.
6. Una vez emitido el formulario de cambio de carrera, dirigirse a Dirección de Sistemas para la firma correspondiente.
7. Carta de Solicitud de Cambio de Carrera dirigida al Director de Sistemas Ing. Leonardo Vargas Peña (dos copias).
8. Fotocopia de Carnet de Identidad.
9. Una vez autorizado el cambio de carrera, cancelar en las entidades financieras o en la caja del campus el valorado de cambio de carrera (300 Bs).

### 8.6. Cambio de Carrera dentro de la Misma Facultad
1. Haber vencido todas las materias hasta el 2do semestre de su carrera de origen.
2. Comprar valorado Histórico Académico (40 Bs) y solicitar histórico en sección NOTAS.
3. Con el histórico académico, apersonarse por su CPD Facultativo para solicitar el formulario de cambio de carrera.
4. Carta de Solicitud de Cambio de Carrera dirigida al Director de Sistemas Ing. Leonardo Vargas Peña (dos copias).
5. Fotocopia de Carnet de Identidad.
6. Una vez aprobado el cambio, cancelar el valorado de Cambio de Carrera (300 Bs).

### 8.7. Exención de Prueba
1. Carta de solicitud explicando el motivo de su trámite, dirigida al Director de Sistemas Ing. Leonardo Vargas Peña (dos copias).
2. Carta de solicitud a Registro y Admisiones de la UAGRM.
3. Formulario de Registro y Admisiones UAGRM (3 copias).
4. Fotocopia de Título Profesional Legalizado.
5. Fotocopia de Carnet de Identidad.
6. Histórico académico simple.

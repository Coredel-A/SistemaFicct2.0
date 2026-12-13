# Registro de decisiones funcionales y de proyecto

Este registro conserva aclaraciones del cliente y separa reglas confirmadas de supuestos provisionales y preguntas abiertas. No sustituye una normativa institucional. Las decisiones técnicas de arquitectura se registran en [ARCHITECTURE_DECISION_RECORDS.md](./ARCHITECTURE_DECISION_RECORDS.md).

**Estados**

- `Confirmada`: aclaración explícita del cliente para el alcance actual.
- `Provisional`: puede guiar el análisis, pero debe ser configurable o revisada; no presentarla como norma.
- `Pendiente`: falta validación; no implementar comportamiento irreversible que dependa de ella.
- `Propuesta`: recomendación del proyecto aún no aprobada por el cliente.

| ID | Tema | Estado | Decisión / aclaración actual | Pendiente o impacto | Responsable de validar |
|---|---|---|---|---|---|
| DEC-F-001 | Actores y acceso externo | Confirmada | Director, Coordinación Académica y Secretaría/Auxiliar son los únicos actores humanos con acceso en el alcance actual. Estudiantes, docentes y otras unidades no tienen cuentas. | Registrar solicitudes y respuestas externas a través del personal interno. | Dirección |
| DEC-F-002 | PPA de 60 | Confirmada | Es una referencia para el análisis, no una condición automática ni una decisión del sistema. | Definir en qué tipos de trámite se captura y muestra. | Dirección |
| DEC-F-003 | Cinco materias en casos especiales | Provisional | No hay normativa explícita identificada. La reunión confirma que se considera en casos especiales; hasta confirmar si abarca más categorías, mantener el alcance actual limitado a casos especiales académicos. Debe ser configurable y conservar quién cambió el valor, cuándo y su vigencia. | Confirmar categorías exactas, valor inicial, responsables de modificación y vigencia. Implementado en desarrollo el 2026-12-08 (FEAT-SOL-001) como parámetro con historial: valor inicial 5, solo casos especiales académicos, cambio por el Director con vigencia no retroactiva, motivo, actor y fecha; cada solicitud conserva el valor aplicado al registrarse; superarlo solo genera advertencia. **2026-12-12:** queda como aviso dentro de la solicitud, sin sección propia. | Dirección |
| DEC-F-004 | Capacidad/cupos | Confirmada; fuente aclarada (2026-12-11, ver §Validación del Incremento 4) | La capacidad varía por materia, grupo, horario y periodo. 100/120 son valores observados, no límites universales. | Definir fuente, unidad y quién valida cada valor. **2026-12-12:** en solicitudes los cupos no se registran: son internos de la Dirección (§Temporadas de recepción). | Coordinación / Dirección |
| DEC-F-005 | Flujo CPD | Confirmada | En una primera forma de trabajo, el personal puede recibir informes y revisar los datos extraídos antes de confirmarlos. La integración directa no se da por disponible. | Obtener muestras autorizadas, formatos y catálogo de campos. Primer candidato: informe de carga horaria (ver §Contraste del Incremento 6). | Dirección / CPD |
| DEC-F-006 | Requisitos oficiales de trámites | Provisional | Los requisitos base provienen de instancias universitarias responsables; la entrevista indica que cada oficina podría añadir o retirar requisitos locales, mientras algunos requisitos centrales no se pueden omitir. | Confirmar qué requisitos son centrales obligatorios, cuáles son locales, quién puede cambiarlos y cómo se conserva la versión aplicable a cada solicitud. Implementado en desarrollo el 2026-12-08 (FEAT-SOL-001): versiones inmutables por tipo de trámite con fuente, vigencia y origen BASE/LOCAL, registradas por el Director (catálogo global en la matriz); cada solicitud guarda la versión vigente a su recepción. No se registra ni exige obligatoriedad. **2026-12-12:** hay listas iniciales por trámite tomadas de las entrevistas y se anota qué cumple cada solicitud; lo que falta avisa, no bloquea (§Contraste de entrevistas para el Incremento 3). | Dirección / instancia responsable |
| DEC-F-007 | Campus y resultados externos | Pendiente | La Dirección recopila información, la remite al campus y recibe resultados (aprobados, observados, anulados), pero no está identificado con certeza el tipo de trámite ni la relación con CPD. | Delimitar flujo, evidencia, responsable de registro y estados externos. **2026-12-12:** cada trámite sugiere una unidad de destino editable; el resultado externo sigue en texto (§Contraste de entrevistas para el Incremento 3). | Dirección |
| DEC-F-008 | Exención de pruebas de ingreso | Provisional | La reunión aclara que se refiere a exención de las pruebas CUP y PSA para profesionales; la persona entrevistada menciona profesionales titulados de UAGRM. CUP comprende cursos con exámenes; PSA es un examen directo. | Confirmar alcance de elegibilidad, documentación vigente, autoridad que resuelve y si hay otros tipos de exención. Los acrónimos se usan según la aclaración del usuario. Discrepancia registrada el 2026-12-08: MODULE_CATALOG la incluye como tipo provisional, mientras la especificación (§8) y el roadmap la condicionan a validar formulario/checklist. En desarrollo el tipo existe **deshabilitado** (no admite solicitudes ni requisitos) hasta validar esta decisión. **2026-12-12:** el trámite queda habilitado en desarrollo (§Contraste de entrevistas para el Incremento 3). | Dirección / unidad responsable de admisiones |
| DEC-F-009 | Mesa extraordinaria | Confirmada (2026-12-11, ver §Validación del Incremento 4) | La solicitud se presenta mediante carta y se considera que pueden faltar como máximo dos materias. La Dirección prepara una lista para remitir/solicitar inscripción al CPD. | Confirmar evidencia para materias pendientes, formato de remisión y norma vigente. | Coordinación / Dirección |
| DEC-F-010 | Oferta virtual | Resuelta (2026-12-11): Sistemas no programa oferta virtual; ver §Validación del Incremento 4 | Una aclaración anterior la incluyó como oferta que Sistemas administraría; la entrevista del 7-dic-2026 indica que actualmente depende de Ingeniería Informática y que podría dejar de ofrecerse en Sistemas hacia 2028. | Mantener el modelo extensible para modalidades, pero no habilitar el flujo de oferta virtual en la primera versión hasta resolver alcance y vigencia. | Dirección / Coordinación |
| DEC-F-011 | Permisos en la aplicación | Parcialmente confirmada; perfiles generales confirmados el 2026-12-11 (ver §Validación del Incremento 4); matriz por acción provisional | El usuario autoriza preparar una matriz inicial revisable y confirma que la administración general de la aplicación corresponde al Director. Propuesta: Dirección administra cuentas, asigna los tres perfiles fijos y supervisa parámetros críticos; los cambios a la matriz de permisos se hacen mediante un cambio controlado, no con un editor dinámico en V1. Coordinación conserva capacidad operativa amplia en su trabajo académico; Secretaría/Auxiliar registra, consulta, da seguimiento y genera reportes permitidos. El CV completo y los respaldos de postulantes quedan restringidos a Dirección. La autoridad para decidir cada trámite sigue el proceso correspondiente y no se deduce del rol técnico. Ningún rol puede borrar el historial de auditoría ni eliminar físicamente registros sin una política aprobada. | Validar la matriz por acción y tipo de dato antes de producción, en especial acceso a datos económicos del POA, decisiones, exportaciones y datos mínimos de postulantes. Incremento 1 (2026-12-07) implementa como base provisional de desarrollo solo los permisos de sesión propia (tres perfiles) y administración de cuentas (Director), en `MatrizPermisos`; el resto se añade en cada incremento. Incremento 3 (2026-12-08): consultar/registrar solicitudes y eventos externos para los tres perfiles; comparación de casos especiales para Director y Coordinación; catálogo de requisitos, límite de materias y cupos solo Director. Registrar determinaciones humanas queda sin implementar hasta definir quién resuelve cada trámite. Incremento 6 (2026-12-11), provisional: procesar, revisar/validar texto OCR y buscar documentos para los tres perfiles, siempre que puedan consultar el registro de origen; falta validar si quien corrige puede también validar (FEAT-DOC-001). | Dirección |
| DEC-F-012 | Roles y permisos configurables | Propuesta | Empezar con los tres perfiles institucionales y una matriz fija y pequeña; no construir todavía un editor dinámico de permisos. Mantener autorización centralizada para poder ampliar/configurar después. | Confirmar la matriz inicial antes de activar accesos en producción. | Dirección |
| DEC-F-013 | POA | Confirmada | El sistema almacena información, genera reportes y compara gestiones anteriores; no sustituye la elaboración técnico-financiera ni el cálculo contable de JAF. | Identificar formatos, datos prioritarios y permisos de consulta. | Dirección / JAF |
| DEC-F-014 | Currículums docentes | Confirmada con diseño inicial provisional | Las postulaciones y currículums llegan por correo; el correo oficial lo consulta el Director. La aplicación no integrará el correo inicialmente: el Director registrará cada campaña con sus fechas y cargará/relacionará manualmente los PDF recibidos. Como protección inicial, solo Dirección verá el CV completo. El registro de postulantes/candidatos es distinto del directorio de docentes activos; un candidato no se convierte automáticamente en docente activo ni el sistema decide su contratación. La entrevista menciona como ejemplos de la convocatoria más reciente título de Ingeniería en Sistemas, provisión nacional, diplomado y maestría relacionada, además de respaldos; el detalle transcrito es contradictorio y no se adopta como regla fija. | Confirmar retención de CV, datos mínimos, si otro rol puede registrar datos no sensibles y consultar cada convocatoria antes de usar sus criterios. Criterios se guardan por campaña, no como reglas permanentes. Alta como docente activo requiere fuente y confirmación institucional; no inferirla de un CV o de una asignación histórica de oferta. Incremento 5 (2026-12-09), estructura provisional de desarrollo ([FEAT-POST-001](../modules/FEAT_POST_001_CONVOCATORIAS_Y_POSTULANTES.md)): convocatoria con fechas y texto de criterios propios, postulación con nombre y fecha de recepción, y CV PDF asociado a mano; todo solo Dirección, de solo inserción y sin relación con el directorio docente. Estados, resultados, datos mínimos adicionales, acceso de otros perfiles y retención siguen pendientes. | Dirección |
| DEC-F-015 | Oficios y reiterativas | Confirmada parcialmente; base operativa provisional | Confirmado: la fecha de seguimiento es específica por oficio cuando corresponda, no se asume un plazo normativo único y la reiterativa se registra relacionada con el oficio original sin enviarse automáticamente. Propuesta provisional autorizada por el usuario para guiar desarrollo: exigir tipo, asunto, fecha correspondiente (recepción para recibidos; emisión para emitidos) y origen/remitente o destino, según corresponda; la fecha de registro la genera el sistema; número oficial y adjunto son opcionales. Mantener fecha del documento separada de fecha de registro. Las correcciones deben dejar trazabilidad de dato anterior/nuevo, motivo, actor y fecha; una anulación debe conservar el registro y su evidencia, sin borrado físico ordinario. La primera versión no usa estados manuales: conserva actuaciones y muestra indicadores derivados (por ejemplo, respuesta registrada o seguimiento vencido). Los avisos se muestran en una bandeja compartida solo a usuarios autorizados; si hay responsable asignado, también se identifican para esa persona. No se proponen envíos por correo ni comunicaciones externas automáticas. | La obligatoriedad y excepciones de los campos, permisos concretos de corrección/anulación, actuaciones que cierran el seguimiento y destinatarios por rol deben validarse con Secretaría/Dirección. Estas propuestas se basan en referencias comparativas de gestión documental (ver FEAT-CORR-001), no son normativa de UAGRM y pueden modificarse cuando se consulte a las autoridades. Implementado en desarrollo el 2026-12-08 (ver FEAT-CORR-001 y el tracker): campos mínimos en registros nuevos, corrección con historial para los perfiles con "modificar" en la matriz inicial, anulación sin perfil autorizado (denegada) e identificación del responsable en la bandeja; no existe todavía la operación de asignar responsable. | Secretaría / Dirección |
| DEC-F-016 | Admisión, CUP/PSA y selección por PPA | Confirmada para el flujo descrito | CUP es una vía que incluye cursos y exámenes; PSA es un examen directo. Para los casos especiales descritos se reciben todas las solicitudes y, al cierre, las autoridades comparan PPA de mayor a menor con los cupos disponibles. El PPA no es un filtro automático; la decisión final es humana. La entrevista menciona reuniones con Dirección, Decanato y Vicedecanato. | Confirmar a qué trámites aplica cada etapa, participantes efectivos, firma/respaldo, registro de excepciones y empates. No automatizar admisión ni rechazo. **2026-12-12:** la comparación por PPA corresponde a los trámites de ingreso, no a los casos especiales; la determinación la registra el Director (§Contraste de entrevistas para el Incremento 3). **Actualizado el mismo día:** el orden por PPA se usa también en casos especiales, sin registrar cupos (§Temporadas de recepción). | Dirección / autoridades que resuelven |
| DEC-F-017 | Programación de mesas y cursos | Parcialmente confirmada (2026-12-11, ver §Validación del Incremento 4) | Separar: (a) mesa examinadora, con materias/sesiones programadas dentro del cronograma oficial y preparación de una lista/comunicado para que la Dirección informe qué materias están habilitadas para inscripción; los estudiantes se inscriben en CPD; (b) mesa extraordinaria, solicitada individualmente por carta y con lista remitida al CPD; y (c) curso de verano, solicitado al Consejo, cuyas decisiones de docentes/grupos corresponden a las autoridades superiores. Como referencia de presentación, el ejemplo de comunicado compartido por el usuario contiene número/título y fecha del comunicado, y filas con sigla, materia, docente(s), día/fecha, hora, aula y observación sobre a quién aplica. Estos campos describen el ejemplo, no un formato institucional obligatorio. | Confirmar formularios, responsables, campos obligatorios, canal/plantilla/firma oficial, fuente del cronograma, qué significa la observación de elegibilidad y quién la determina, significado de docente(s) en una mesa, permisos de edición/publicación y evidencias oficiales. El sistema podrá preparar un borrador revisable; no inscribir estudiantes, determinar elegibilidad, asignar docentes/aulas ni publicar/enviar automáticamente. Mantener el número oficial como dato de la comunicación recibida/asignada, no generar correlativos oficiales. Registrar respuestas externas sin atribuirlas a la Dirección. **Instrucción del usuario (2026-12-09), aplicada como estructura provisional:** el registro de mesa examinadora no incluye descripción ni datos del comunicado (número, título, fecha, fuente); cada sesión indica si se dirige a todos o solo a repitentes (dato mostrado, no verificado); los docentes se eligen del directorio buscándolos por nombre, sin texto libre; la mesa extraordinaria y el curso de verano usan el mismo formato y exigen adjuntar el documento que los autoriza. **Instrucción del usuario (2026-12-11), provisional:** los planes pasan por borrador, en espera de aprobación y aceptado, observado o rechazado; corregir crea otra versión; el curso de verano se propone sin documento ni horario y su autorización se adjunta al aceptarlo; Secretaría solo ve los planes aceptados; se guardan las cartas de mesa extraordinaria con nombre y registro del estudiante, sin registro central. La oferta usa los mismos estados. La validación institucional de estos puntos sigue pendiente. | Dirección / Coordinación / CPD / autoridades competentes |
| DEC-F-018 | Interinato, suplencia y año sabático | Propuesta operativa inicial | Modelarlos inicialmente como registros de cobertura/ausencia relacionados con periodo, materia/grupo, fechas y documentación de respaldo; usar estados simples configurables, sin decidir designaciones ni sustituir a RR.HH. **Aprobado por el usuario (2026-12-11) como base provisional:** Por cubrir → Propuesto → Designado (con resolución) → Finalizado, con advertencias consultivas. | Confirmar qué casos administra la Dirección, qué datos puede conservar y qué autoridad comunica la resolución. La estructura y estados se podrán modificar sin perder historial. | Dirección / Coordinación / RR.HH. |
| DEC-F-019 | Eventos, asistencia y certificados | Propuesta operativa inicial | Registrar evento, participantes y certificados. El flujo observado usa formulario/QR y reúne nombre, registro, celular y correo; el sistema puede importar/registrar la lista y preparar certificados revisables. | Confirmar si todos esos datos son necesarios, quién valida asistencia y si se autoriza enviar certificados desde la aplicación. | Dirección / Coordinación |
| DEC-F-020 | Calendarios y ampliaciones | Confirmada | Las fechas de recepción y procesos se fijan conforme a comunicaciones/resoluciones de autoridades superiores. Una ampliación requiere autorización de autoridad competente. Registrar fuente, vigencia y evidencia. | Definir datos mínimos del documento de autorización y usuarios habilitados para registrar una fecha o ampliación. **2026-12-12:** implementado: fechas y ampliaciones con documento y autoridad, registradas por el Director (§Contraste de entrevistas para el Incremento 3). **Actualizado el mismo día:** las fijan el Director o Coordinación por temporada, y fuera de ellas no se recibe (§Temporadas de recepción). | Dirección |
| DEC-F-021 | Sistema externo llamado “ANSI” en transcripción | Pendiente de identificación | La transcripción menciona “ANSI” como sistema académico con acceso reservado al Director; se desconoce el nombre correcto, alcance y mecanismo de acceso. | No diseñar integración ni importar datos asumiendo qué sistema es. Confirmar nombre oficial, autorización y datos disponibles. | Dirección / CPD |
| DEC-F-022 | Estados iniciales por proceso | Confirmada como criterio; valores provisionales | Empezar con estados cortos y comprensibles por proceso, conservar historial y centralizar etiquetas/códigos para poder modificarlos a futuro. No implementar un motor universal ni inferir permisos desde el estado. | Validar valores por módulo antes de producción; cualquier cambio preserva estados y eventos históricos. **2026-12-12:** en solicitudes la situación se deduce de los hechos registrados; no se edita (§Contraste de entrevistas para el Incremento 3). **Actualizado el mismo día:** estados definidos por el usuario (§Temporadas de recepción). | Dirección / Coordinación |
| DEC-F-023 | Malla curricular versionada y oferta académica | Alcance solicitado por el usuario; mayormente confirmada el 2026-12-11 (ver §Validación del Incremento 4) | Planificar la malla como un plan de estudios versionado por carrera: materias/códigos, ubicación por semestre, electivas y relaciones de prerrequisito; conservar versiones anteriores y visualizar la estructura y dependencias en una vista tipo diagrama. Separar el plan de estudios de la oferta concreta de cada periodo: la oferta contiene materia, grupo, docente asignado y una o varias sesiones de día/hora; puede partir de una oferta anterior sin sobrescribirla. El registro de periodo puede sugerir 1/2 según fecha solo si se define un calendario configurable; el periodo oficial se selecciona/confirma y no se deduce como regla definitiva de enero-junio/julio-diciembre. Las advertencias de solapamiento o capacidad son consultivas, no reorganizan ni autorizan la oferta automáticamente. | Confirmar fuente y vigencia oficial de cada malla; alcance de carreras; interpretación exacta de flechas/prerrequisitos y reglas de electivas; identificadores/fechas oficiales de periodos; datos mínimos y fuente autorizada de docentes activos; permisos de edición/publicación; tratamiento de modalidades y cupos. DEC-F-010 sigue bloqueando activar oferta virtual de Sistemas sin resolver su alcance. El PDF “Maestro de Ofeta 1-2026” y la malla visual son ejemplos de referencia, no catálogos oficialmente validados; el CSV de planificación personal es referencia de interfaz/flujo, no oferta autoritativa. Ver FEAT-ACAD-001. | Dirección / Coordinación / instancia académica competente |
| DEC-F-024 | Directorio de docentes activos y postulantes | Fuente y datos mínimos confirmados el 2026-12-11 (ver §Validación del Incremento 4); alta desde postulantes por aclarar | Mantener por separado (a) el directorio mínimo de docentes activos que pueden asignarse a grupos y (b) postulantes y sus CV asociados a campañas con fechas. La carga de postulaciones es manual por Dirección desde los PDF recibidos por correo; no se integra el buzón. El directorio activo debe basarse en fuente institucional confirmada y mantener vigencia/historial; una persona interesada no es docente activo hasta que su situación se verifique por el proceso institucional. El CV completo conserva la restricción inicial de DEC-F-014. | Confirmar responsable/fuente institucional del directorio, atributos mínimos, permisos de consulta/edición, vigencia de asignaciones y evento autorizado para convertir un candidato en docente activo. No extraer del PDF de oferta la condición laboral vigente. Las políticas de retención/producción de archivos siguen DEC-T-002. | Dirección / Coordinación / RR.HH. o instancia competente |
| DEC-F-025 | Alcance de analítica, dashboard y automatización | Confirmada por instrucción del usuario (2026-12-13) | Mantener el plan del Incremento 7 e incorporar allí la analítica predictiva/alertas predictivas y un dashboard operativo. Como propuesta inicial del sistema, el dashboard muestra agregados de correspondencia/seguimientos, trámites por tipo/situación, oferta por periodo y capacidad planificada, avance agregado del POA, eventos institucionales y alertas pendientes; debe mostrar fuente, periodo y fecha de actualización. | Validar métricas, fuentes, permisos por rol, ventanas de fechas y datos disponibles. No mostrar montos del POA fuera de Dirección, CV/datos personales ni confundir capacidad planificada con matrículas. Predicciones solo con datos suficientes y evaluación temporal documentada; mostrar factores, incertidumbre y limitaciones, sin acción automática. RPA, asistente en lenguaje natural y voz se retiran por completo del alcance: no implementar funciones ni infraestructura para ellas. Los IDs RF/CU existentes se conservan solo para trazabilidad histórica y se marcan fuera de alcance; no renumerar. | Usuario / Dirección |
| DEC-T-001 | Stack y versiones | Aceptada (2026-12-07) | React 19/TypeScript 6.0/Vite 8 sobre Node 24 LTS; Spring Boot 4.2 sobre Java 21 LTS con Maven y Flyway; PostgreSQL 17. Servicio OCR con Python 3.13, FastAPI y Tesseract 5.5 desde el Incremento 6 (2026-12-11). Ver ADR-010 y ADR-015. | Revisar fin de soporte de Node 24. | Responsable técnico (aprobado en sesión de arranque) |
| DEC-T-002 | Almacenamiento y política de archivos | Enfoque aceptado; parámetros iniciales provisionales (2026-12-07); conservación permanente confirmada para algunas series el 2026-12-11 (ver §Validación del Incremento 4) | ADR-012 define `DocumentStorage` y almacenamiento fuera de la base de datos. Propuesta inicial revisable: PDF/PDF-A, DOCX, ODT, XLSX, ODS, CSV, JPG/JPEG, PNG y TIFF; máximo 25 MiB por archivo y 100 MiB por expediente. Rechazar ejecutables, scripts, archivos comprimidos y documentos protegidos con contraseña; validar el contenido real, no solo la extensión. No borrar archivos automáticamente ni habilitar borrado físico ordinario. La conservación documental se definirá mediante inventario/clasificación de series, análisis de necesidades y obligaciones, plazo y evento de inicio por tipo, disposición final autorizada y aprobación institucional. Es una política distinta del respaldo. Como base técnica provisional: respaldos cifrados diarios de base de datos y archivos en ubicación separada, 30 puntos diarios y prueba trimestral de restauración; asignar responsable técnico, acordar objetivos de recuperación (RPO/RTO) y conservar evidencia de pruebas. | No fijar ni ejecutar purga automática de documentos sin política institucional aprobada. Confirmar con Dirección, Archivo/Secretaría General, Asesoría Jurídica y soporte técnico la vigencia/aplicabilidad normativa, formatos, límites, tabla/calendario de conservación, disposición, destino y responsable de respaldos antes de cargas en producción. Los periodos y procedimientos de respaldo también son propuestas revisables, no conservación documental. Se toman como referencias comparativas ISO 15489, el proceso de inventario/calendarios de NARA (EE. UU.; no aplicable como norma UAGRM) y NIST SP 800-34 para continuidad/recuperación (ver FEAT-CORR-001). Incremento 2 (2026-12-07) aplica la lista y los límites como valores iniciales configurables; el límite de 100 MiB se aplica por oficio porque la entidad expediente aún no existe. También rechaza documentos con macros. La carga queda deshabilitada por defecto y solo se habilita en desarrollo. | Dirección / responsable técnico |
| DEC-T-003 | Trabajos largos y cola | Pendiente | OCR, importaciones, reportes y analítica predictiva deben exponer estado/errores si no son interactivos. No hay cola durable elegida. Incremento 6 (2026-12-11): el OCR usa, solo para desarrollo, un ejecutor en memoria de la API con estado en PostgreSQL y sin reintentos automáticos (ADR-015). | Elegir patrón, reintentos, idempotencia y observabilidad. | Responsable técnico |
| DEC-T-004 | Autenticación y alta de cuentas | Mecanismo aceptado; operación inicial provisional (2026-12-07) | ADR-011: sesión del servidor, cookie `HttpOnly`, protección CSRF, hash adaptativo y sin registro abierto. Propuesta revisable: el Director da de alta, asigna uno de los tres perfiles y desactiva cuentas; el primer usuario Director se crea mediante bootstrap seguro, sin credenciales predeterminadas ni secretos versionados. Desactivar conserva registros y auditoría; no hay borrado de cuentas con historial. Duración inicial recomendada: 30 minutos de inactividad y máximo 8 horas por sesión. Recuperación manual por Dirección. | Confirmar procedimiento seguro de bootstrap, operación de alta/baja y tiempos de sesión antes de habilitar cuentas reales en producción. Los tiempos pueden cambiar tras revisión de seguridad. Incremento 1 (2026-12-07) los implementa como valores iniciales configurables (ADR-011); el Director solo crea/desactiva cuentas de Coordinación y Secretaría, y las cuentas Director solo se crean por arranque. Pendiente: restablecimiento de contraseña y cambio de contraseña propia. | Dirección / responsable técnico |
| DEC-T-005 | Máquina de estados | Pendiente | No hay un flujo universal aprobado. Casos especiales académicos, trámites especiales y respuestas externas deben modelarse por separado. | Validar estados, transiciones y permisos por proceso. **2026-12-12:** solicitudes no usa transiciones obligatorias (§Contraste de entrevistas para el Incremento 3). **Actualizado el mismo día:** solo se finaliza lo aprobado o rechazado (§Temporadas de recepción). | Dirección / Coordinación |
| DEC-T-006 | Analítica predictiva | Pendiente | No hay algoritmo, dataset, variable objetivo, métrica, umbral ni semáforo aprobados. Resultados siempre consultivos. | Inventario y calidad evaluados el 2026-12-13 ([evaluación](../ai/EVALUACION_DATOS_PREDICCION.md)): sin matrícula ni historial, no se emiten predicciones. Falta una fuente autorizada de inscritos por materia y periodo, y definir el método y el error aceptable. | Dirección / responsable técnico |
| DEC-T-007 | RPA y voz | Fuera del alcance por DEC-F-025 (2026-12-13) | Se cancela la consideración de RPA, asistente de consulta y voz como capacidades objetivo del sistema; no implementar herramientas, procesos o infraestructura para estas funciones. Se conservan las referencias históricas solo para entender RF/CU retirados. | No aplica mientras permanezcan fuera del alcance. Cualquier reconsideración requiere una nueva decisión explícita y actualización de las fuentes canónicas. | Usuario / Dirección |

Cuando se cierre una decisión, registrar fecha, evidencia o fuente, persona que la validó y documentos que deben actualizarse. No borrar decisiones sustituidas; marcarlas como supersedidas y enlazar la nueva decisión.

## Validación del Incremento 4 (2026-12-11)

**Fuente:** respuestas aportadas por el usuario el 2026-12-11, tomadas de las entrevistas con la Dirección de Carrera. Los nombres de tablas y columnas que aparecen en esas respuestas (`planes_estudio`, `prerrequisitos_materia`, `docentes.codigo_docente`, etc.) describen el concepto, no el esquema: el modelo vigente (V5–V11) se adapta con migraciones aditivas.

### Confirmado

- **Malla (DEC-F-023):**
  - Solo Ingeniería en Sistemas (FICCT–UAGRM), con dos planes: el antiguo (187-3) y el nuevo (187-4).
  - Fuente oficial: resoluciones del CEUB, la SUB o el Consejo Facultativo y el pensum registrado en el CPD.
  - Las flechas son prerrequisitos estrictos: la materia A debe estar aprobada para cursar la B.
  - No hay correquisitos ni reglas especiales de electivas. Basta la relación de prerrequisito y un tipo básico: obligatoria o electiva.
  - Solo el Director marca una versión como vigente.
  - Coordinación no edita la malla: apoya en el registro operativo y el seguimiento, pero no configura parámetros críticos ni elimina registros consolidados. Esto coincide con lo implementado (`ADMINISTRAR_MALLA` solo Director).
- **Migración entre planes (RF-20, CU-20):**
  - Es progresiva, semestre a semestre, hasta extinguir el plan antiguo.
  - Se registran equivalencias directas entre materias con la resolución que las respalda. Ejemplo de la entrevista: Sistemas de Información → Ingeniería de Requisitos y Modelado.
- **Directorio de docentes (DEC-F-024):**
  - Fuente: el plantel docente oficial de la carrera.
  - Datos mínimos: código de docente, nombre completo, correo institucional, categoría (Titular, Interino, Invitado) y vigencia (activo o no).
- **Oferta virtual (DEC-F-010):** Sistemas no programa oferta virtual; solo presencial. Coordina algunas materias compartidas hasta 4.º semestre. La modalidad virtual sigue deshabilitada.
- **Capacidad (DEC-F-004):**
  - La base se copia de la oferta y los horarios del semestre anterior (programación previa o aula).
  - Se ajusta si el docente lo solicita por carta.
- **Oferta oficial y corrección:**
  - La oferta es oficial cuando se envía al CPD y se aprueba en el Consejo de Carrera o el Facultativo.
  - Una corrección posterior requiere autorización del Director y un oficio al CPD.
- **Mesas y curso de verano (DEC-F-017):**
  - Las fechas se coordinan con los docentes dentro del calendario facultativo. Hay unas cuatro mesas examinadoras por semestre.
  - Los comunicados se publican en el Facebook oficial de la carrera y en grupos de WhatsApp. El sistema no publica en esos canales.
  - Los docentes de una mesa son quienes fijan disponibilidad de fecha y hora y toman el examen.
  - «Solo repitentes»: la inscripción se restringe a estudiantes que ya cursaron o reprobaron la materia. El sistema muestra la observación; la elegibilidad la verifica el CPD.
  - La mesa examinadora conserva periodo, materia, docente y el código del oficio remitido al CPD.
  - Curso de verano: solicitud → aprobación o resolución del Consejo → oficio al CPD.
- **Mesa extraordinaria (DEC-F-009):**
  - Solo pueden pedirla estudiantes a quienes les faltan dos materias o menos para concluir la malla.
  - Presentan carta y requisitos; se coordina la fecha con el docente y se envía un oficio al CPD.
  - El sistema no verifica la condición, porque no hay registro de estudiantes (posterior al Incremento 3).
- **Perfiles (DEC-F-011):**
  - Director: control total, aprobaciones, configuración y auditoría.
  - Coordinación: planificación, dictámenes preliminares y seguimiento, sin configurar ni borrar.
  - Secretaría/Auxiliar: ventanilla, correspondencia, OCR y RPA, sin aprobar ni borrar.
  - La matriz por acción y por tipo de dato sigue provisional.
- **Conservación (DEC-T-002):**
  - Conservación permanente para expedientes concluidos, actas de titulación, resoluciones y bitácora de auditoría.
  - Almacenamiento con SHA-256 y respaldo diario.

### Por aclarar antes de implementar

1. **Estados de la oferta (conflicto).** Lo confirmado (Planificación → En curso → Cerrado, oficial tras el envío al CPD y la aprobación del Consejo) difiere de los estados implementados el 2026-12-11 por instrucción del usuario: Borrador → En espera → Aceptado, Observado o Rechazado. Hay que decidir si se reemplazan o si se combinan (aprobación del plan y ciclo del periodo).
2. **Postulantes como fuente del directorio (posible conflicto).** Se menciona el banco de CV de postulantes como fuente para interinos, suplentes e invitados, pero DEC-F-024 y el roadmap prohíben obtener el directorio automáticamente de las postulaciones. Propuesta: alta manual del Director, con referencia opcional a la postulación de origen, sin copiar el CV.
3. **«Freno» de más de 100 estudiantes.** No está definido si limita la inscripción de un grupo, si exige aprobación del Vicedecano para superarlo, o qué registra el sistema (aprobación y documento).
4. **Plantilla del comunicado.** Dirección debe confirmar si quiere una plantilla PDF fija con firma y sello.
5. **Conservación del resto de series.** No hay plazo para correspondencia, CV de postulantes, cartas de estudiantes ni documentos de mesas y oferta. Tampoco están definidos el cifrado y el destino separado del respaldo, la prueba de restauración ni el responsable. La carga en producción sigue bloqueada hasta cubrirlos.
6. **Uso en analítica.** Los prerrequisitos podrán alimentar el modelo predictivo, pero DEC-T-006 sigue pendiente.

### Respuestas del usuario a los puntos por aclarar (2026-12-11)

- **Punto 1, estados de la oferta: combinar.**
  - Se mantiene la aprobación del plan: Borrador → En espera → Aceptado, Observado o Rechazado.
  - Una oferta aceptada sigue el ciclo del periodo: En curso → Cerrado.
  - Nada se sobrescribe: cada cambio es un evento nuevo del historial.
- **Punto 2, postulantes y directorio: alta manual.**
  - El Director da de alta al docente y puede indicar la postulación de origen como referencia.
  - No se copia el CV ni hay alta automática. La separación de DEC-F-024 se mantiene.
- **Punto 3, «freno» de más de 100 estudiantes: solo registrar.**
  - Si la capacidad de un grupo supera 100, el sistema avisa y permite adjuntar la aprobación del Vicedecano.
  - No bloquea el registro.
- **Implementar ahora:**
  - malla vigente y tipo de materia;
  - equivalencias entre planes;
  - datos mínimos de docentes;
  - código del oficio al CPD en mesas y curso de verano.
- **Fuera de este paso:** los puntos 1 a 3 se implementarán después, salvo indicación del usuario.

### Definiciones delegadas por el usuario para cerrar el Incremento 4 (2026-12-11)

El usuario pidió que el proyecto defina los puntos que quedaban abiertos y cerrar el Incremento 4. Son definiciones del proyecto aprobadas por el usuario: reversibles y configurables, sin datos institucionales inventados.

1. **Estados de la oferta (combinados).**
   - Aprobación: Borrador → En espera → Aceptado, Observado o Rechazado.
   - Ciclo del periodo de una oferta aceptada: En curso → Cerrado. Los cambios de ciclo no exigen documento.
   - Solo la oferta tiene ese ciclo; en mesas y cursos, Aceptado sigue siendo el último estado.
   - Corrección de una oferta en curso: una versión nueva de la oferta de ese periodo la registra solo el Director e indica el código del oficio al CPD.
   - Con el periodo cerrado no se registran versiones nuevas.
2. **Alta de un docente desde una postulación.**
   - El Director puede indicar la postulación de origen al registrar un docente. Solo él la ve, porque los datos de postulantes son suyos (DEC-F-014).
   - No se copia el CV ni ningún otro dato: el nombre solo se propone en el formulario.
   - Coordinación sigue registrando docentes, sin referencia a postulaciones.
3. **Capacidad mayor que el «freno».**
   - Si un grupo de la oferta supera 100 estudiantes, la oferta muestra una advertencia mientras no tenga adjunta la aprobación del Vicedecano.
   - Esa aprobación es un tipo nuevo de documento de la oferta.
   - No bloquea el registro. El umbral es configurable (`ficct.oferta.capacidad-freno`).
4. **Comunicado de mesas.**
   - El sistema no genera una plantilla con firma ni sello.
   - La vista imprimible es la base. La firma y el sello se aplican fuera del sistema, y el personal publica el comunicado en los canales oficiales (Facebook y WhatsApp de la carrera).
5. **Conservación de las demás series documentales.**
   - Correspondencia, cartas de estudiantes, documentos de mesas y oferta, mallas y CV de postulantes se conservan sin plazo de eliminación.
   - Nada se borra hasta que exista una tabla de disposición aprobada por la institución.
   - El sistema no purga archivos.
   - Las series confirmadas el 2026-12-11 siguen con conservación permanente.
6. **Respaldos.**
   - Diarios y cifrados, de la base de datos y del directorio de documentos, con una copia fuera del servidor.
   - Se conservan 30 diarios y 12 mensuales.
   - Prueba de restauración trimestral y antes de habilitar la carga de documentos en producción.
   - Responsable: la persona de soporte técnico que designe la Dirección.
   - Procedimiento en `docs/operations/RESPALDOS_Y_RESTAURACION.md`.
   - La carga en producción se habilita después de ejecutar y registrar la primera prueba de restauración en el servidor real. Es un paso operativo, no una decisión pendiente.
7. **Alcance de la malla.**
   - Solo Ingeniería en Sistemas (código `SIS`), planes `187-3` y `187-4`.
   - Configurable: `ficct.malla.carrera-codigo`, `ficct.malla.carrera-nombre` y `ficct.malla.planes`. Vacío significa sin restricción.
   - La API rechaza otra carrera o un plan fuera de la lista, y el código de plan pasa a ser obligatorio.

## Validación del Incremento 5 (2026-12-11)

**Fuente:** respuestas del usuario basadas en las entrevistas con el Director y Secretaría ([análisis](../Analisis_Entrevistas_Autoridades_Sistemas.md)). Prevalecen sobre las propuestas anteriores de DEC-F-014, DEC-F-011 y DEC-F-024 donde difieran.

### Postulantes docentes (MOD-10, RF-21)

- **Estados de la convocatoria:** BORRADOR → ABIERTA → CERRADA → FINALIZADA. Los registra el Director. Las convocatorias anteriores a esta definición, sin estado, se tratan como ABIERTAS.
- **Estados de la postulación:**
  - RECIBIDA → EN_EVALUACION → SELECCIONADA o NO_SELECCIONADA.
  - El resultado comunicado es obligatorio en los dos finales.
- **Datos mínimos:** nombre completo, CI, correo, teléfono, si tiene diplomado en educación superior, si tiene maestría, y área de interés o materias a las que postula.
- **Acceso:**
  - Solo el Director ve los CV, los datos personales, los méritos y la evaluación.
  - Secretaría puede registrar la recepción de una postulación que llega en físico, con su CV, pero después no la consulta ni descarga el CV.
  - Coordinación no tiene acceso.
- **Fuera de fecha:** se eligió la segunda opción propuesta.
  - La postulación se registra con estado FUERA_DE_PLAZO y no pasa a evaluación; no se rechaza el registro.
  - Se registran postulaciones mientras la convocatoria está ABIERTA o CERRADA, nunca en BORRADOR ni FINALIZADA.
- **Reemplazo del CV:** solo mientras la convocatoria está ABIERTA, y queda en la auditoría. El CV anterior se conserva como historial. Con la convocatoria CERRADA el CV no cambia.

### POA (MOD-11, RF-22, CU-22)

- **Origen:** la contadora de la JAF elabora el POA y la Dirección lo revisa y firma. En el sistema se carga a mano la gestión con su presupuesto y actividades, junto con el PDF oficial de respaldo.
- **Comparación entre gestiones:**
  - presupuesto total y asignado frente a monto ejecutado;
  - porcentaje de avance físico;
  - actividades cumplidas y pendientes;
  - estado de las actividades por año de gestión.
- **Acceso:** solo el Director ve montos, presupuestos y el PDF de respaldo. Coordinación y Secretaría ven actividades, metas, avance físico y estados, sin montos.

### Memoria institucional (MOD-12, RF-23, CU-23)

- **Titulados:** estudiante, modalidad de graduación, fecha de defensa, nota final, número de título en provisión y acta de graduación en PDF. Sirve para los reportes 2021–2026 de acreditación.
- **Trabajos de grado e investigaciones:**
  - Campos: título, tipo (TESIS, PROYECTO_GRADO o INVESTIGACION_DOCENTE), estudiante, docente tutor, línea de investigación, estado y fecha de registro.
- **Pasantías y trabajo dirigido:** carta de solicitud, empresa de destino, fecha, estado y visto bueno.
- **Eventos y talleres:**
  - Campos: nombre, tipo, fechas de inicio y fin, lugar o enlace, expositor y participantes estimados.
  - Meta de referencia: 2 eventos por mes.
- **Asistencia:** por minimización de datos, solo nombre completo, registro universitario (si aplica) y correo; el celular es opcional.
- **Certificados:** no se envían de forma automática ni masiva. Se registra la lista de asistencia y se vincula el certificado PDF al evento.

### Ajustes al implementar (2026-12-11)

Resuelven diferencias entre las respuestas y el estado del repositorio, sin crear reglas nuevas de negocio:

1. **Esquema citado:** el `V5__init_seguimiento_alertas_rpa.sql` mencionado no existe en el repositorio (la V5 real es la malla), y tampoco existen las tablas de POA ni de memoria. Se crean tablas nuevas (V14 a V16) con los campos indicados.
2. **Estudiante sin expediente:** no hay registro central de estudiantes (depende del Incremento 3, pausado). Titulados, trabajos y pasantías guardan el nombre y el registro del estudiante como texto, como las cartas de mesa. Cuando exista el registro central se podrán enlazar sin perder datos.
3. **Asistencia registrada por el personal:**
   - El formulario o QR que llenarían los propios asistentes exigiría una página pública sin cuenta. El alcance actual no prevé cuentas ni páginas públicas para estudiantes.
   - Los asistentes los registra el personal. El QR queda pendiente de decidir si se expone una página pública y con qué protección.
4. **Sin catálogo oficial:**
   - La modalidad de graduación y el tipo de evento se registran como texto, con sugerencias tomadas de los valores ya usados. No se inventa un catálogo.
   - El número de título se agrega después, porque se obtiene en el campus luego del acta.
5. **Flujo de pasantías:**
   - Toma los pasos de la entrevista: carta del estudiante, carta del Director a la empresa, respuesta de la empresa y visto bueno.
   - Estados: SOLICITADA → CARTA_ENVIADA → ACEPTADA_POR_EMPRESA o RECHAZADA_POR_EMPRESA → CON_VISTO_BUENO.
   - Solo el Director da el visto bueno.
6. **Estados de un trabajo de grado:** EN_CURSO → CONCLUIDO o CANCELADO.
7. **Evaluación:** una postulación pasa a evaluación cuando la convocatoria está CERRADA. Una convocatoria no se finaliza con postulaciones RECIBIDAS o EN_EVALUACION.
8. **Permisos:**
   - Memoria institucional: los tres perfiles registran y consultan.
   - El POA lo registra el Director, incluidos los avances, porque llevan montos.
9. **Un POA por año de gestión:** la reformulación de un POA no está definida.

## Contraste del Incremento 6 con la reunión del 7-dic-2026 (2026-12-11)

**Fuente:** transcripción automática de la entrevista del 7-dic-2026 con personal de la Dirección. Contiene errores de transcripción. La mayor parte ya estaba recogida en este registro; aquí solo consta lo que afecta al Incremento 6 y las diferencias encontradas.

### Aclarado

1. **Informes del CPD (DEC-F-005):**
   - El informe que la Dirección pide al CPD es la **carga horaria**. Se usa para ver los docentes y qué materias podrían cubrirse con interinos.
   - Contenido descrito: grupo, materia, docente, horarios y aulas, separado por carrera. También se piden al CPD, según la necesidad, números de estudiantes y de docentes.
   - La entrevistada no describió un archivo periódico con la lista de estudiantes.
   - Si se desbloquea el importador, la carga horaria es el primer candidato.
   - **Sigue bloqueado:** no se indicó el tipo de archivo (PDF, Excel u otro) ni hay una muestra autorizada o un destino confirmado para cada dato.
2. **«ANSI» (DEC-F-021):** solo accede el Director y, según la entrevistada, lo usa poco; la información se pide al CPD. Refuerza que no se diseñe una integración.
3. **Permisos de OCR (DEC-F-011):**
   - La entrevista reserva las aprobaciones al Director y describe a la Secretaría con consulta y registro.
   - Validar un texto OCR confirma que la transcripción coincide con el original. No aprueba un trámite. Por eso es compatible con la entrevista, con CU-25 («los tres actores autorizados») y con el perfil de Secretaría confirmado el 2026-12-11 («OCR… sin aprobar»). Se mantienen los permisos implementados.
   - Es una interpretación del proyecto: la entrevista no habló de OCR. Dirección debe confirmarla antes de producción.

### Precisado con este registro, no con la entrevista

- **Conservación del texto OCR (DEC-T-002):** el texto y sus versiones derivan de la correspondencia. Siguen su misma regla: sin plazo de eliminación y sin purga (§Definiciones delegadas, punto 5).

### No tratado en la entrevista

- Si quien corrige un texto puede también validarlo.
- Cómo corregir un texto ya validado.

### Diferencias con otros módulos (sin cambios en el sistema)

- **Recepción física de currículums (DEC-F-014):** la entrevistada dice que en la convocatoria actual todo llega en digital y solo lo ve el Director. La definición del usuario del 2026-12-11 permite a Secretaría registrar postulaciones en físico. Se mantiene por ser posterior; confirmar si sigue siendo necesaria.
- **Exención de pruebas (DEC-F-008):** la entrevistada menciona dos cartas, formulario de admisiones, título profesional legalizado, carnet e histórico académico simple, sin límite de antigüedad del título. Coincide con la lista del análisis de entrevistas. El tipo de trámite se habilitó el 2026-12-12 (§Contraste de entrevistas para el Incremento 3).
- **Carta al Director (DEC-F-006):** en Sistemas, todo trámite exige una carta de solicitud dirigida al Director. Es un requisito local; está en las listas iniciales desde el 2026-12-12 (§Contraste de entrevistas para el Incremento 3).

## Contraste de entrevistas para el Incremento 3 (2026-12-12)

**Fuente:** transcripciones automáticas de las entrevistas con las autoridades y Secretaría, incluida la del 7-dic-2026. Contienen errores de transcripción. El usuario pidió implementar el Incremento 3 con lo que se pudo resolver a partir de ellas.

### Resuelto con las entrevistas

1. **Comparación por PPA (DEC-F-016):** se usa en los trámites de ingreso a la carrera (cambio de carrera, carrera paralela, cambio de residencia y traspaso) frente a sus cupos, al cierre de la recepción. Los **casos especiales** son inscripciones de materias que no se pueden hacer por la vía normal y se revisan según las normas. Esto corrige la especificación §3.2 y §3.3 y lo implementado el 2026-12-08.
2. **Determinación (DEC-F-016):** resuelven el Director, el Decano y el Vicedecano; la resolución es humana y la registra el Director.
3. **Requisitos (DEC-F-006, DEC-F-008):** se pudieron redactar listas iniciales por trámite, también para la exención CUP/PSA. Están sujetas a confirmación y se cambian registrando una lista nueva.
4. **Fechas (DEC-F-020):** la recepción y sus ampliaciones se registran con el documento que las autoriza. El usuario definió el 2026-12-12 que ese documento se adjunta, es opcional, y que la autoridad firmante y la observación no se piden. Lo escrito antes se conserva.

### Reglas provisionales, sin respuesta en las entrevistas

Se eligió la opción más fácil de revertir. **La Dirección debe confirmarlas antes de producción:**

1. Los empates de PPA se señalan y no se resuelven.
2. Los tres perfiles corrigen una solicitud, con motivo e historial; solo el Director la anula.
3. Solo el Director registra los cupos de un trámite (DEC-F-004).
4. La exención CUP/PSA la resuelven las mismas autoridades que los demás trámites (DEC-F-008).

## Temporadas de recepción (2026-12-12)

**Fuente:** definición del usuario tras revisar el Incremento 3. Reemplaza, en lo que se contradigan, el contraste de entrevistas del mismo día. Alcance detallado en [FEAT-SOL-001](../modules/FEAT_SOL_001_SOLICITUDES_Y_CASOS_ESPECIALES.md).

1. **Temporadas (DEC-F-020):** el Director y Coordinación fijan la temporada en que se recibe cada trámite. Fuera de ella no se reciben documentos; para recibir más se amplía el plazo.
2. **Documentos:** un estudiante entrega varios, en hojas sueltas o en un PDF. El sistema los recibe sin un número máximo y llena lo que pueda leer; todo se puede escribir a mano.
3. **PPA (DEC-F-016):** la lista de cualquier trámite se ordena por PPA, de mayor a menor. Se retira la comparación por PPA como sección.
4. **Cupos (DEC-F-004):** son internos de la Dirección y no se registran. Las autoridades recorren la lista, miran si hay cupo en el grupo pedido y aceptan o rechazan.
5. **Estados (DEC-F-022, DEC-T-005):** recibida, en revisión, observada, aprobada, rechazada y finalizada. Revisan el Director y Coordinación; el resultado lo registra el Director.
6. **Casos especiales (DEC-F-003):** se retira su sección. El límite de materias queda como aviso.

Las reglas provisionales 1 y 3 del contraste anterior (empates y registro de cupos) dejan de aplicarse. Las vigentes están en la ficha.

## Borradores y lectura de la malla (2026-12-12)

**Fuente:** propuesta aprobada por el usuario el 2026-12-12 (DEC-F-023, RF-20, CU-18, CU-24). Detalle en [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md).

- Solo el Director trabaja con borradores.
- La aprobación ocurre fuera del sistema: se revisa el PDF del borrador y el documento aprobado se adjunta al registrar la versión. El sistema no tiene estados de aprobación.
- La exportación usa «Guardar como PDF» del navegador.
- No hay un formato oficial de hoja de cálculo. Se reconocen las columnas Semestre, Sigla, Materia y Prerrequisitos.
- El ejemplo de la malla nueva, tomado de la página de la facultad, no muestra siglas y agrupa las materias por área y mención. Por eso un borrador admite materias sin sigla, y área y mención son textos opcionales sin reglas asociadas.

**Pendiente de la Dirección:** código del plan nuevo, siglas de sus materias, si las menciones tienen reglas propias y, cuando exista, un archivo Excel real para comprobar la lectura.

## Análisis del POA (2026-12-12)

**Fuente:** solicitud del usuario del 2026-12-12 (DEC-F-013, RF-22, CU-22). Detalle en [FEAT-INST-001](../modules/FEAT_INST_001_POA_Y_MEMORIA_INSTITUCIONAL.md). Reemplaza la carga manual descrita en §Validación del Incremento 5.

- El Director no elabora el POA: lo recibe, lo firma y lo guarda. El sistema lee el documento y muestra un reporte estadístico que crece con cada gestión.
- Se guardan por separado el documento digital y el firmado.
- Nada de lo leído se guarda sin que el Director lo compruebe.
- El análisis describe lo registrado y no pronostica (DEC-T-006 sigue pendiente).
- La lectura de documentos es solo del Director, igual que los montos.

**Pendiente de la Dirección:**

- Un POA real de la carrera, para comprobar la lectura. El documento disponible es de otra institución y solo sirvió de guía; por eso casi todos los campos son opcionales.
- Confirmar la unidad que lo elabora: la validación del Incremento 5 indica la JAF y el usuario menciona, sin certeza, el departamento de economía. No cambia el funcionamiento.
- Qué hacer cuando un POA se reformula o se registró con un error.

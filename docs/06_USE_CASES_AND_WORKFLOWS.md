# Casos de Uso y Flujos de Trabajo

## 1. Vigencia y actores

Los IDs y nombres de esta tabla reproducen el catálogo canónico de [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md). Si hay una discrepancia, prevalece la especificación consolidada; no crear una numeración paralela.

Los únicos actores humanos con acceso al sistema en el alcance actual son Director, Coordinación Académica y Secretaría/Auxiliar. Estudiantes, CPD, campus y otras unidades pueden participar externamente en un proceso, pero no son usuarios autenticados.

La mención de un actor en esta tabla no resuelve por sí sola el permiso final. La autorización por operación debe ajustarse a la matriz que se valide en [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md), decisión DEC-F-011.

## 2. Catálogo canónico de casos de uso

| Código | Nombre del Caso de Uso | Actor(es) según alcance vigente | Horizonte |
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
| CU-17 | Crear planificación de un periodo desde una previa y registrar el cronograma/autorización recibidos | Personal interno según matriz por validar | Primera versión |
| CU-18 | Gestionar materias, grupos, horarios, docentes y capacidades en modalidades autorizadas | Personal interno según matriz por validar | Primera versión; oferta virtual pendiente |
| CU-19 | Registrar materias compartidas y gestionar por separado mesa examinadora, mesa extraordinaria y curso de verano | Personal interno según matriz por validar | Primera versión / flujos por validar |
| CU-20 | Registrar migración entre planes y equivalencias | Coordinador/a, Director | Primera versión |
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
| CU-31 | Retirado del alcance por DEC-F-025: ejecutar y consultar una consolidación/generación RPA; ID conservado para trazabilidad histórica | — | Fuera del alcance |
| CU-32 | Retirado del alcance por DEC-F-025: revisar y reintentar una ejecución RPA; ID conservado para trazabilidad histórica | — | Fuera del alcance |
| CU-33 | Retirado del alcance por DEC-F-025: consultar registros mediante asistente; ID conservado para trazabilidad histórica | — | Fuera del alcance |
| CU-34 | Registrar y consultar resultados recibidos del campus u otra unidad externa | Auxiliar/Secretario/a, Coordinador/a, Director según permisos | Primera versión |

## 3. Detalle de flujos

La ficha [FEAT-CORR-001: Registro y seguimiento de correspondencia](./modules/FEAT_CORR_001_REGISTRO_Y_SEGUIMIENTO.md) desarrolla inicialmente CU-05 a CU-08. Su estado, supuestos y decisiones bloqueantes están indicados en esa ficha.

Los flujos siguientes recogen la reunión del 7-dic-2026 y las aclaraciones del usuario. Son una base operativa inicial: no reemplazan formularios, resoluciones, requisitos oficiales ni autorizaciones de las unidades externas.

### 3.1 Estados iniciales sencillos

Para solicitudes internas se propone usar estados iniciales comunes: `Recibida`, `En revisión`, `Observada`, `Derivada`, `Respuesta externa recibida`, `Finalizada` y `Cancelada`. No todos aplican a cada proceso. La selección de un estado no representa aprobación automática ni define permisos.

Convocatorias y postulaciones docentes pueden usar estados separados:

- Convocatoria: `Preparación`, `Abierta`, `Cerrada`.
- Postulación: `Recibida`, `En revisión`, `Observada`, `Seleccionada`, `No seleccionada`, `Retirada`.

Los estados se centralizan por proceso y se conserva historial de cambios. No implementar un editor de flujos ni una máquina universal en la primera versión. Si una norma o proceso cambia, actualizar el catálogo del proceso sin reescribir los estados históricos.

### 3.2 Casos especiales académicos y análisis por PPA

1. El personal registra cada solicitud recibida durante la ventana autorizada, sin descartar automáticamente solicitudes por tener PPA inferior a 60.
2. Se registran estudiante, materias, PPA cuando corresponda, documentos, convocatoria/periodo y fecha de recepción.
3. Al cierre, el sistema muestra la lista ordenada por PPA de mayor a menor junto con los cupos disponibles y demás datos capturados.
4. El Director y las autoridades participantes revisan la información y registran la determinación humana, la fecha, el motivo cuando corresponda y evidencia/referencia de la reunión o resolución. La reunión menciona Decanato y Vicedecanato; validar quién participa y firma en cada convocatoria.
5. Si el expediente se remite al CPD, se registra fecha y evidencia de envío; el resultado del CPD se agrega después como respuesta externa separada.
6. La respuesta externa puede confirmar, observar o rechazar la gestión; no se atribuye al usuario interno como si fuera una decisión de la Dirección.

El parámetro provisional de cinco materias es un aviso contextual, no una regla oculta de bloqueo. Cualquier cambio debe conservar valor, vigencia, responsable y fecha.

### 3.3 Exención de pruebas de ingreso CUP/PSA

1. El personal registra la solicitud como tipo `Exención de pruebas de ingreso (CUP/PSA)`.
2. Se registra a qué vía aplica y se compara con la versión vigente de requisitos comunicada por la instancia responsable.
3. El checklist inicial puede incluir carta de solicitud, formulario de remisión, título profesional legalizado, identificación e historial académico, sujeto a contraste con el formulario oficial.
4. El funcionario registra faltantes u observaciones y deriva la solicitud si corresponde.
5. La autoridad responsable registra la decisión y su evidencia. No se asigna automáticamente una exención por profesión, antigüedad o completar documentos.

CUP se describe como cursos con exámenes; PSA como examen directo. La elegibilidad exacta y los nombres oficiales de los requisitos siguen pendientes de verificación.

### 3.4 Programación de mesa examinadora

Estados iniciales propuestos: `Planificada`, `Consultando disponibilidad`, `Propuesta remitida`, `Confirmada por CPD`, `Cerrada` y `Cancelada`.

1. Se registra el cronograma oficial recibido y las materias que la Dirección prevé programar.
2. Se consulta a cada docente de la materia su disponibilidad dentro de las fechas permitidas.
3. Se registra la respuesta y se consolida una propuesta de fecha/hora por materia.
4. Se registra el envío de la propuesta al CPD y la respuesta/confirmación recibida.
5. La inscripción de estudiantes ocurre en el sistema del CPD; este sistema no crea una lista de solicitudes individuales ni simula la inscripción.

### 3.5 Solicitud de mesa extraordinaria

Estados iniciales propuestos: `Recibida`, `En revisión`, `Remitida a CPD`, `Respuesta recibida`, `Finalizada` y `Cancelada`.

1. El personal recibe la carta individual y registra al estudiante, materias solicitadas, periodo y documentos.
2. Se registra provisionalmente la comprobación de que faltan hasta dos materias para concluir el plan, con la evidencia disponible; no se infiere desde datos incompletos.
3. El personal prepara la lista/remisión para CPD y registra su envío.
4. La respuesta del CPD se registra como resultado externo, con su evidencia y fecha.

El criterio de hasta dos materias sigue siendo provisional hasta confirmar la normativa y cómo se acredita.

### 3.6 Solicitud de curso de verano

Estados iniciales propuestos: `Borrador`, `Solicitado al Consejo`, `Resolución recibida`, `Finalizado` y `Cancelado`.

1. La Dirección registra la propuesta/solicitud de curso de verano y la documentación enviada al Consejo de Carreras.
2. Se registra la respuesta de aprobación, observación o rechazo y su fuente.
3. La determinación de docentes, horarios y grupos se registra solo si la Dirección recibe esa información; el sistema no presupone que Secretaría administre esas listas ni que la Dirección tome esas decisiones.

### 3.7 Convocatorias, postulaciones y cobertura docente

1. Se registra cada convocatoria con fechas, requisitos publicados y evidencia de la convocatoria.
2. Se registra cada postulación recibida por el correo institucional mediante carga manual; no se conecta el sistema al correo en esta etapa.
3. En la primera versión, solo Dirección puede consultar el currículum completo y sus respaldos. Las vistas de otros roles no deben exponerlos hasta aprobar permisos distintos.
4. La evaluación se registra con estados iniciales sencillos y cambios auditados. Los requisitos se copian/versionan por convocatoria; no se convierten en reglas permanentes ni se puntúa automáticamente a postulantes. Los requisitos de formación mencionados para la última convocatoria solo son ejemplos; consultar el texto oficial porque la transcripción es contradictoria sobre el tipo de maestría.
5. Para interinato, suplencia o año sabático se registra la necesidad de cobertura/ausencia, periodo, materia/grupo, docente relacionado, documento y resolución/resultado comunicado.
6. El sistema no aprueba licencias, derechos laborales ni designaciones; conserva la gestión y la decisión de la autoridad/RR.HH. correspondiente.

Para necesidades de cobertura/ausencia se proponen inicialmente los estados `Registrada`, `En gestión`, `Resultado recibido`, `Cerrada` y `Cancelada`. Si el resultado informa que la cobertura se concretó, se guarda como dato del resultado y no como decisión automática del sistema.

### 3.8 Eventos, asistencia y certificados

1. Se registra el evento, fecha, expositor y responsable, además de solicitud/respuesta de uso de espacio si aplica.
2. Se importa o registra la lista de participantes recibida mediante formulario/QR. Nombre, registro, celular y correo son campos candidatos; confirmar la necesidad de cada dato antes de hacerlo obligatorio.
3. Se registran asistencia validada y certificado emitido/vinculado cuando corresponda.
4. En la primera versión se prioriza el registro y archivo de certificados. La generación o entrega automática por correo requiere validar formato y autorización.

### 3.9 Fechas autorizadas y ampliaciones

Una convocatoria/ventana conserva inicio, cierre, fuente de la fecha y documento de respaldo. Una ampliación se registra como una nueva vigencia vinculada a la autorización recibida, sin borrar el plazo anterior ni modificar solicitudes ya registradas.

### 3.10 Sistemas y unidades externas

Campus, CPD, Consejo de Carreras, Registro y Trámites y el sistema transcrito como “ANSI” no se consideran usuarios/integraciones aprobados. Se registra el envío o respuesta recibidos por el personal. El nombre, propietario y acceso técnico de “ANSI” requieren confirmación antes de diseñar integración.

## 4. Reglas para diagramas futuros

- Distinguir actores externos de usuarios autenticados.
- No atribuir al sistema decisiones que corresponden a Director, Coordinación, campus, CPD u otra autoridad.
- No asumir una máquina universal de estados: definir estados y transiciones por proceso.
- Mantener estados sencillos, legibles e independientes por proceso; evitar un motor configurable de flujos en la primera versión.
- Registrar la fuente y evidencia de fechas, decisiones externas y autorizaciones de ampliación.
- En casos de OCR, analítica, RPA o asistente, mostrar validación humana, errores y límites de autonomía.
- En diagramas de secuencia, diferenciar comportamiento aprobado de propuestas de API o infraestructura.

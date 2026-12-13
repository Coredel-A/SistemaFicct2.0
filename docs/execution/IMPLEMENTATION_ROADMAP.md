# Plan de Programación e Implementación

## 1. Propósito y alcance del plan

Este plan transforma el catálogo funcional de [MODULE_CATALOG.md](../MODULE_CATALOG.md) en incrementos implementables. Es una secuencia por dependencias, no un calendario ni una aprobación de decisiones pendientes. No convierte los módulos funcionales en microservicios separados.

La fuente de RF/CU es [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](../ESPECIFICACION_CONSOLIDADA_SISTEMA.md); las reglas y decisiones abiertas están en [DECISION_REGISTER.md](../decisions/DECISION_REGISTER.md). Ningún agente debe escoger en silencio tecnología, permisos, normas o integraciones pendientes.

## 2. Criterios de ejecución

1. Implementar un flujo observable de extremo a extremo por vez, no crear todas las tablas o pantallas antes de probar un recorrido.
2. Cada historia identifica RF/CU, decisiones aplicables, criterios de aceptación, prueba y comportamiento de error.
3. Las decisiones provisionales se implementan como parámetros/versiones o estados fácilmente revisables, sin bloquear/seleccionar automáticamente.
4. Los resultados externos se conservan como externos, con origen, fecha y evidencia.
5. Se usan estados sencillos por proceso, centralizados y con historial. No construir un editor genérico de workflows en la primera versión.
6. OCR/importación y analítica descriptiva/predictiva se incorporan después de estabilizar datos, permisos y supervisión humana. RPA y asistente de consulta quedan fuera del alcance por DEC-F-025.
7. El backend aplica autorización; el frontend no es control de acceso.
8. No usar datos personales reales en fixtures, pruebas o logs.
9. Todo trabajo de interfaz sigue el flujo de [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md) y cierra con CA-16. Se suma a los criterios de salida de cada incremento.

## 3. Fase previa obligatoria: decisiones de arranque

**Objetivo:** habilitar desarrollo reproducible sin codificar supuestos incompatibles.

### Tareas

- [ ] Revisar la matriz inicial propuesta en [05_USER_ROLES_AND_PERMISSIONS.md](../05_USER_ROLES_AND_PERMISSIONS.md); usarla como base de desarrollo y obtener validación de Dirección antes de producción.
- [X] Aprobar stack y versiones de frontend, API, base de datos, runtime Python opcional, herramientas de build y versiones soportadas (ADR-010 a ADR-013, 2026-12-07).
- [ ] Aplicar en desarrollo la propuesta DEC-T-004 para bootstrap, alta/baja y sesiones; validar el procedimiento y los tiempos antes de crear cuentas reales.
- [ ] Aplicar en desarrollo la propuesta DEC-T-002 de formatos/límites; confirmar retención, destino de respaldos y restauración antes de cargas en producción.
- [ ] Confirmar estructura de repositorio, comandos de desarrollo, pruebas, formato/lint y CI.
- [ ] Confirmar si el servicio Python es necesario en la primera iteración o se incorpora junto con OCR.

### Salida verificable

- ADRs con decisión, estado, responsable y consecuencias.
- Repositorio Git inicializado con cambios documentales preservados.
- Documento de arranque con versiones y comandos exactos.
- Ninguna credencial real ni dato personal incorporado.

**Bloqueo:** hasta resolver stack no crear manifiestos de producción, Dockerfiles ni estructura atada a versiones; sí se puede seguir afinando fichas funcionales.

## 4. Incrementos de producto

### Incremento 0 — esqueleto técnico reproducible

**Módulos:** infraestructura compartida; sin módulo de negocio todavía.

- Crear frontend, API transaccional, persistencia y configuración conforme al ADR aprobado.
- Configurar manejo de secretos, perfiles locales y documentación de ejecución.
- Implementar health checks y pipeline mínimo de build/lint/test.
- Verificar instalación limpia y arranque reproducible.

**Aceptación:** una persona desarrolladora puede clonar y ejecutar los comandos documentados; pruebas automáticas pasan; ningún secreto está en el repositorio.

### Incremento 1 — acceso, roles mínimos y auditoría

**Módulos:** MOD-01 y capacidades transversales de autorización/auditoría.

- Alta inicial controlada de usuarios internos; sin cuentas externas.
- Login, cierre de sesión y protección backend.
- Aplicar la matriz fija inicial propuesta en `05_USER_ROLES_AND_PERMISSIONS.md`; Director administra cuentas y configuración crítica, Coordinación conserva capacidad operativa amplia y Secretaría/Auxiliar registra/consulta/da seguimiento/reportes autorizados.
- No incluir invitación temporal, editor dinámico de permisos ni transferencia de autoridad.
- Registrar actor, fecha, acción, objeto y resultado para operaciones sensibles.
- Aplicar restricción de currículum completo a Dirección desde la primera operación que maneje postulantes.

**Aceptación:** cada acción protegida se prueba con usuario permitido y no permitido; CV completo y POA económico solo son accesibles a Dirección; ninguna cuenta operativa administra permisos globales; auditoría conserva cambios críticos; errores de sesión/permisos son claros. La validación de Dirección es requisito antes de producción.

### Incremento 2 — documentos y correspondencia

**Módulos:** MOD-02 y MOD-03; FEAT-CORR-001.

- Registrar oficios recibidos/emitidos, referencias, metadatos y adjuntos.
- Vincular documentos a un oficio o expediente.
- Aplicar la lista y los límites iniciales propuestos en DEC-T-002, validar contenido y no ejecutar archivos. No habilitar carga en producción hasta aprobar retención y respaldos.
- Registrar actuaciones, respuesta externa y reiterativa relacionada.
- Fecha de seguimiento individual; alerta interna sin envío automático.
- Búsqueda estructurada básica.

**Aceptación:** el oficio conserva historial y adjunto accesible solo con permiso; se rechazan tipos no admitidos y archivos sobre el límite; una reiterativa se relaciona con el original; no se inventan correlativos ni plazos; respaldos y restauración se prueban antes de producción.

### Incremento 3 — solicitudes de estudiantes y casos especiales

**Módulos:** MOD-04 y MOD-05.

- Captura interna de solicitud con tipo, persona, periodo, requisitos/versiones y evidencia.
- Catálogo inicial de requisitos: diferenciar base universitario y requisito local, registrar fuente/versión y no sobrescribir expedientes.
- Temporadas de recepción por trámite y periodo, con ampliaciones y documento autorizante; fuera de ellas no se recibe.
- Varios documentos por solicitud y lectura OCR que sugiere los datos.
- Registrar exención de pruebas CUP/PSA con la lista de requisitos de las entrevistas, por confirmar.
- Lista de cada temporada ordenable por PPA y filtrable; decisión humana, sin registrar cupos.
- Casos especiales: materias y grupo pedidos, y configuración provisional de cinco materias con historial.
- Registrar derivación y respuesta externa del CPD/campus.
- Estados iniciales sencillos, propios del proceso; historial inalterable por operaciones ordinarias.

**Aceptación:** PPA menor a 60 no causa rechazo automático; el sistema no decide admisión; la respuesta del CPD está claramente distinguida de la decisión interna.

**Estado (2026-12-12):** reanudado e implementado por instrucción del usuario, con lo que resolvieron las entrevistas (estuvo pausado desde el 2026-12-09). Rediseñado el mismo día con las temporadas de recepción que definió el usuario. Listo para desarrollo con cinco reglas provisionales por confirmar (FEAT-SOL-001). No apto para producción.

### Incremento 4 — planificación y servicios académicos

**Módulos:** MOD-06, MOD-07, MOD-08 y MOD-09.

**Cambio de secuencia (2026-12-09):** el plan original condicionaba el inicio del código de este incremento al cierre del Incremento 3. Por instrucción expresa del usuario, esa condición queda sustituida temporalmente: el Incremento 4 pasa a ser el trabajo activo mientras el Incremento 3 permanece pausado. El cambio no modifica el Incremento 3 ni sus datos/procesos, ni adelanta el directorio central de estudiantes (que sigue planificado tras retomar y cerrar el Incremento 3). El Incremento 3 se reanudó el 2026-12-12.

**Estado (2026-12-11):** listo para desarrollo, con los criterios de aceptación cubiertos (ver el tracker y FEAT-ACAD-001, §Cierre del Incremento 4). Para producción falta la primera prueba de restauración en el servidor real.

- **Orden interno propuesto (originalmente "no iniciar código hasta cerrar el Incremento 3"; ver cambio de secuencia):**
  1. MOD-08: registrar versiones históricas de la malla por carrera, materias/códigos y ubicación por semestre; mantener prerrequisitos y electivas como relaciones explícitas; mostrar la malla en una vista visual por semestres. No inferir reglas no confirmadas desde colores o flechas.
  2. MOD-09: preparar el directorio mínimo de docentes activos desde una fuente institucional validada, con vigencia e historial; mantenerlo separado de los postulantes y sus CV de MOD-10.
  3. MOD-06: crear la oferta de un periodo (p. ej., 1-2026) a partir de una versión de malla; registrar grupos, docentes asignados y sesiones por día/hora, permitiendo varios grupos por materia y un docente en distintos grupos/horarios. Crear desde una oferta anterior sin sobrescribirla.
  4. MOD-07: tras disponer de catálogos de materias y calendario, registrar por separado mesa examinadora, mesa extraordinaria y curso de verano. Para mesa examinadora, preparar una lista/comunicado revisable de materias y sesiones para inscripción, sin confundirlo con la inscripción de estudiantes que realiza CPD.
- Registrar el identificador del periodo oficial. La fecha puede sugerir una opción mediante un calendario configurable, pero la regla enero-junio/julio-diciembre no es normativa confirmada ni sustituye la selección/validación del periodo.
- Capacidad contextual, con origen y vigencia; no hay tope universal. Mostrar posibles choques y anomalías como advertencias revisables, sin ajustar horarios ni aprobar grupos automáticamente.
- Modalidad como catálogo extensible. No activar oferta virtual de Sistemas hasta resolver DEC-F-010.
- Registrar materias compartidas y solicitudes de mesa examinadora, mesa extraordinaria y curso de verano como flujos distintos.
- En la lista de mesa examinadora, usar como referencia adaptable los campos visibles en el ejemplo compartido: número/título y fecha del comunicado; sigla/nombre de materia; docente(s) comunicado(s); día/fecha, hora, aula y observación. El borrador debe ser revisado por personal autorizado antes de publicarse; el canal, la plantilla oficial, las firmas y los campos obligatorios están pendientes. No generar correlativos oficiales, verificar elegibilidad ni inscribir estudiantes automáticamente.
- Registrar calendario y autorizaciones de autoridades superiores.
- Registrar migraciones entre planes y equivalencias aprobadas con evidencia.
- Registrar interinato, suplencia y año sabático inicialmente como eventos/solicitudes de cobertura y ausencias vinculados a materia/grupo y periodo; no administrar decisiones laborales.
- Tomar el PDF de oferta 1-2026 como ejemplo de campos/estructura sujeto a verificación, no como carga oficial automática. El CSV `planificacion de horarios.csv` es un ejemplo de planificación personal para diseñar una vista semanal, no una fuente de asignaciones institucionales.
- No modificar ni sustituir el recorrido del Incremento 3 en curso. El directorio central de estudiantes y su enlace a solicitudes se planificarán como dependencia posterior, una vez cerrado y revisado el Incremento 3.

**Aceptación:** la malla anterior sigue consultable tras crear una nueva versión; su visualización distingue semestre, materia, electiva y prerrequisito con leyenda; la oferta por periodo conserva grupo, docente y cada sesión horaria; una nueva oferta no modifica la anterior; avisos de conflicto no resuelven ni reescriben asignaciones; el borrador/lista de mesa examinadora presenta los campos capturados y conserva fuente/periodo; su revisión/publicación queda en manos humanas y la inscripción sigue en CPD; cada dato registrado tiene fuente y revisión humana; cada flujo conserva su origen. El directorio activo no se obtiene automáticamente de postulaciones ni de ofertas históricas. La carga de CV y su confidencialidad se implementan en MOD-10/Incremento 5.

### Incremento 5 — postulantes y memoria institucional

**Módulos:** MOD-10, MOD-11 y MOD-12.

- Convocatorias y postulaciones; criterios guardados por convocatoria, carga manual de CV y acceso completo solo Dirección.
- Registrar campañas de postulantes con fechas y conservar los CV PDF cargados manualmente por Dirección, separados del directorio de docentes activos. La selección y el alta como docente activo siguen siendo decisiones externas/humanas con fuente verificable.
- No conectar el buzón de correo ni automatizar selección en esta etapa.
- POA como archivo/datos disponibles, comparación histórica y reportes; sin cálculo contable.
- Titulados, actas, investigación, pasantías y trabajo dirigido.
- Eventos, asistencia y registro de certificados; comenzar con carga/archivo de lista de participantes, validar campos mínimos y no enviar certificados automáticamente.

**Aceptación:** datos sensibles restringidos; convocatorias conservan versión de criterios; no se automatizan calificaciones ni designaciones; certificados y listas quedan vinculados al evento.

**Estado (2026-12-11):** listo para desarrollo con las definiciones del usuario (V14–V16; FEAT-POST-001 y FEAT-INST-001). No apto para producción hasta la primera prueba de restauración. Pendiente sin bloquear: formulario público de asistencia por QR.

### Incremento 6 — OCR, importación y búsqueda de contenido

**Módulos:** MOD-13 y MOD-14 (búsqueda estructurada/documental).

- Procesar copia de trabajo y conservar original.
- Mostrar estado y errores de procesamiento; permitir continuar manualmente.
- Revisión/corrección humana antes de considerar texto confirmado/indexable.
- Importadores por formato solo después de disponer de muestras autorizadas del CPD y esquema de campos.
- Búsqueda respeta permisos y distingue texto OCR pendiente de validado.
- No integrar el sistema denominado “ANSI” hasta confirmar identidad, API y autorización.

**Aceptación:** original intacto; texto no validado no aparece en búsqueda oficial; fallas no bloquean la gestión manual; importación requiere confirmación humana.

### Incremento 7 — alertas, analítica predictiva, reportes y dashboard

**Módulos:** MOD-15 y MOD-16.

- Alertas basadas en reglas aprobadas: vencimiento individual, trámites pendientes y capacidad/topes cuando haya datos confiables.
- Alertas predictivas consultivas sobre posible sobredemanda o déficit de capacidad por materia/periodo, solo si los datos históricos tienen calidad y volumen suficientes y el método supera una evaluación temporal documentada. Si no se cumplen esos requisitos, no emitir alertas predictivas ni simular certeza.
- Cada alerta debe mostrar motivo, fuente, periodo, fecha de cálculo, factores utilizados y limitaciones; las alertas predictivas incluirán incertidumbre/cobertura de datos. El personal autorizado revisa y atiende; no se ejecutan cambios ni notificaciones externas automáticas.
- Reportes descriptivos y exportaciones autorizadas.
- Incorporar un dashboard interno y adaptable, con filtros por periodos/fechas pertinentes y métricas agregadas:
  - correspondencia registrada, pendientes de respuesta y seguimientos vencidos;
  - trámites/casos por tipo y situación registrada, solo donde haya datos consistentes y permisos;
  - oferta académica por periodo: cantidad de grupos y capacidad planificada; no presentar capacidad como matrícula/demanda real sin una fuente autorizada de inscripciones;
  - avance agregado de actividades del POA y eventos institucionales, mostrando solo datos autorizados; los montos del POA permanecen restringidos a Dirección;
  - alertas operativas y predictivas pendientes de atención, con acceso al registro fuente según permisos.
- Mostrar en cada indicador su periodo, fuente y fecha de actualización; incluir estados vacíos, datos incompletos y errores de carga sin sustituirlos por valores que parezcan reales. No exponer CV, nombres ni datos personales en agregados.
- Definir métricas/perfiles de carga antes de fijar objetivos cuantitativos de rendimiento.

**Aceptación:** alertas operativas y predictivas son revisables por usuarios autorizados y nunca cambian decisiones/datos ni notifican externamente; predicciones solo se muestran tras evaluación documentada y con limitaciones; si faltan datos suficientes, no se presenta predicción como resultado fiable; el dashboard respeta permisos backend, identifica fuente/periodo/actualización y presenta solo datos agregados permitidos; cada cifra de reporte tiene periodo y fuente identificables.

### Incremento 8 — endurecimiento y operación

- Pruebas de integración y E2E de flujos priorizados.
- Accesibilidad, seguridad, respaldo/restauración y control de retención.
- Manuales, monitoreo, gestión de incidentes y despliegue reproducible.

**Aceptación:** flujos de aceptación aprobados, restauración probada y criterios operativos acordados.

**Fuera del alcance:** por instrucción del usuario del 2026-12-13, RPA, asistente de consulta en lenguaje natural y voz no se implementarán. Se conservan RF/CU históricos con estado explícito de fuera de alcance, sin trabajo de producto ni infraestructura para esas funciones.

## 5. Orden sugerido para el backlog inicial

1. Resolver decisiones de arranque y preservar documentos en Git.
2. Elaborar matriz inicial de permisos y aprobar acceso a CV.
3. Acordar stack/versiones y crear el esqueleto reproducible.
4. Convertir FEAT-CORR-001 en ficha lista: campos, permisos, estados, archivos y alertas.
5. Implementar un recorrido de correspondencia completo (crear, adjuntar, hacer seguimiento y registrar respuesta).
6. Validar ese recorrido con los tres actores antes de expandir a trámites o planificación.
7. Continuar con incrementos 3–8 usando criterios de salida; mantener decisiones abiertas en el registro.

### Adecuación de las pantallas existentes

Orden acordado el 2026-12-11 para llevarlas a los estándares de interfaz, sin cambiar reglas ni contratos:

1. Base común: tokens, componentes y, si se confirma ADR-014, navegación con direcciones propias.
2. Correspondencia e Inicio.
3. Mesas y cursos, Docentes y Cobertura.
4. Malla, Postulantes y Cuentas.
5. Solicitudes (hecho el 2026-12-12).

## 6. Gestión de cambios

Si una entrevista, formulario o resolución modifica el proceso:

1. Registrar fuente, fecha, responsable y decisión en `DECISION_REGISTER.md`.
2. Actualizar requisitos/RF/CU en la especificación consolidada si cambia comportamiento.
3. Actualizar el módulo y ficha de función afectados.
4. Ajustar pruebas de aceptación y la matriz de dependencias.
5. Conservar estados/evidencias históricas; no reescribir datos como si la regla nueva siempre hubiera existido.

Los incrementos son planes revisables. Una ficha que dependa de una decisión de alto impacto permanece bloqueada; las demás tareas independientes pueden continuar.

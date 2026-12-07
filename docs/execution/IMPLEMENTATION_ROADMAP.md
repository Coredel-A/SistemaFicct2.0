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
6. OCR, importación, analítica, RPA y asistente permanecen en alcance objetivo y se incorporan después de estabilizar datos, permisos y supervisión humana.
7. El backend aplica autorización; el frontend no es control de acceso.
8. No usar datos personales reales en fixtures, pruebas o logs.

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
- Ventanas y ampliaciones con documento autorizante.
- Registrar exención de pruebas CUP/PSA conforme al checklist confirmado.
- Casos especiales: recepción de todas las solicitudes, tabla ordenable por PPA, cupos disponibles y decisión humana; configuración provisional de cinco materias con historial.
- Registrar derivación y respuesta externa del CPD/campus.
- Estados iniciales sencillos, propios del proceso; historial inalterable por operaciones ordinarias.

**Aceptación:** PPA menor a 60 no causa rechazo automático; el sistema no decide admisión; la respuesta del CPD está claramente distinguida de la decisión interna.

### Incremento 4 — planificación y servicios académicos

**Módulos:** MOD-06, MOD-07, MOD-08 y MOD-09.

- Planificación por periodo, materia, grupo, horario, capacidad y docente; crear desde periodo anterior sin sobreescribir historia.
- Capacidad contextual, con origen y vigencia; no hay tope universal.
- Modalidad como catálogo extensible. No activar oferta virtual de Sistemas hasta resolver DEC-F-010.
- Registrar materias compartidas y solicitudes de mesa examinadora, mesa extraordinaria y curso de verano como flujos distintos.
- Registrar calendario y autorizaciones de autoridades superiores.
- Registrar migraciones entre planes y equivalencias aprobadas con evidencia.
- Registrar interinato, suplencia y año sabático inicialmente como eventos/solicitudes de cobertura y ausencias vinculados a materia/grupo y periodo; no administrar decisiones laborales.

**Aceptación:** cada flujo conserva su origen (Dirección/CPD/Consejo u otra autoridad); un flujo no hereda estados/criterios de otro sin aprobación; cambios de capacidad no reescriben periodos pasados.

### Incremento 5 — postulantes y memoria institucional

**Módulos:** MOD-10, MOD-11 y MOD-12.

- Convocatorias y postulaciones; criterios guardados por convocatoria, carga manual de CV y acceso completo solo Dirección.
- No conectar el buzón de correo ni automatizar selección en esta etapa.
- POA como archivo/datos disponibles, comparación histórica y reportes; sin cálculo contable.
- Titulados, actas, investigación, pasantías y trabajo dirigido.
- Eventos, asistencia y registro de certificados; comenzar con carga/archivo de lista de participantes, validar campos mínimos y no enviar certificados automáticamente.

**Aceptación:** datos sensibles restringidos; convocatorias conservan versión de criterios; no se automatizan calificaciones ni designaciones; certificados y listas quedan vinculados al evento.

### Incremento 6 — OCR, importación y búsqueda de contenido

**Módulos:** MOD-13 y MOD-14 (búsqueda estructurada/documental).

- Procesar copia de trabajo y conservar original.
- Mostrar estado y errores de procesamiento; permitir continuar manualmente.
- Revisión/corrección humana antes de considerar texto confirmado/indexable.
- Importadores por formato solo después de disponer de muestras autorizadas del CPD y esquema de campos.
- Búsqueda respeta permisos y distingue texto OCR pendiente de validado.
- No integrar el sistema denominado “ANSI” hasta confirmar identidad, API y autorización.

**Aceptación:** original intacto; texto no validado no aparece en búsqueda oficial; fallas no bloquean la gestión manual; importación requiere confirmación humana.

### Incremento 7 — alertas y reportes

**Módulos:** MOD-15 y MOD-16 (descriptivo primero).

- Alertas basadas en reglas aprobadas: vencimiento individual, trámites pendientes y capacidad/topes cuando haya datos confiables.
- Vista de motivo, registro, fecha relevante y atención humana.
- Reportes descriptivos y exportaciones autorizadas.
- Definir métricas/perfiles de carga antes de fijar objetivos cuantitativos de rendimiento.

**Aceptación:** alerta no realiza cambios administrativos ni envía comunicaciones externas; cada cifra de reporte tiene periodo y fuente identificables.

### Incremento 8 — predicción, RPA y asistente

**Módulos:** MOD-16 (predictivo), MOD-17 y MOD-14 (asistente).

- Evaluar viabilidad y calidad de datos antes de seleccionar modelos; comparación con línea base descriptiva/reglas.
- Mostrar incertidumbre, factores y periodo de datos; ninguna predicción cambia cupos, abre grupos o resuelve trámites.
- Aprobar cada tarea RPA por separado; mínimo privilegio, bitácora, revisión humana e idempotencia.
- Asistente de texto de solo lectura, con funciones autorizadas y enlace a registros fuente.
- Voz e integración externa directa requieren decisión y evaluación de privacidad independientes.

**Aceptación:** pruebas de autorización y fallas; todas las salidas automáticas son identificables y revisables; criterios de modelo documentados antes de producción.

### Incremento 9 — endurecimiento y operación

- Pruebas de integración y E2E de flujos priorizados.
- Accesibilidad, seguridad, respaldo/restauración y control de retención.
- Manuales, monitoreo, gestión de incidentes y despliegue reproducible.

**Aceptación:** flujos de aceptación aprobados, restauración probada y criterios operativos acordados.

## 5. Orden sugerido para el backlog inicial

1. Resolver decisiones de arranque y preservar documentos en Git.
2. Elaborar matriz inicial de permisos y aprobar acceso a CV.
3. Acordar stack/versiones y crear el esqueleto reproducible.
4. Convertir FEAT-CORR-001 en ficha lista: campos, permisos, estados, archivos y alertas.
5. Implementar un recorrido de correspondencia completo (crear, adjuntar, hacer seguimiento y registrar respuesta).
6. Validar ese recorrido con los tres actores antes de expandir a trámites o planificación.
7. Continuar con incrementos 3–9 usando criterios de salida; mantener decisiones abiertas en el registro.

## 6. Gestión de cambios

Si una entrevista, formulario o resolución modifica el proceso:

1. Registrar fuente, fecha, responsable y decisión en `DECISION_REGISTER.md`.
2. Actualizar requisitos/RF/CU en la especificación consolidada si cambia comportamiento.
3. Actualizar el módulo y ficha de función afectados.
4. Ajustar pruebas de aceptación y la matriz de dependencias.
5. Conservar estados/evidencias históricas; no reescribir datos como si la regla nueva siempre hubiera existido.

Los incrementos son planes revisables. Una ficha que dependa de una decisión de alto impacto permanece bloqueada; las demás tareas independientes pueden continuar.

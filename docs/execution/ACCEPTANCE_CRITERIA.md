# ACCEPTANCE_CRITERIA.md
# Criterios de Aceptación Propuestos (pendientes de validación)

## 1. Propósito
Este documento contiene criterios candidatos, no criterios formalmente aprobados por el tribunal o el cliente. La referencia funcional es [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](../ESPECIFICACION_CONSOLIDADA_SISTEMA.md). Los requisitos de rol exclusivo, transferencia, máquina universal de estados, F1 ≥ 0.80, umbral 0.75, reintentos fijos y despliegue específico deben reemplazarse por criterios derivados de decisiones validadas.

---

## 2. Catálogo preliminar de Criterios de Aceptación

### CA-01: Acceso y auditoría (criterios por definir)
* Confirmar actores, matriz de permisos, datos auditables, acceso a bitácora y política de retención antes de fijar casos verificables.

---

### CA-02: Seguimiento de trámites (criterios por proceso)
* Definir estados, transiciones, actores, resultados externos y evidencia requerida por cada tipo de proceso; probar esos flujos una vez validados.

---

### CA-03: Extracción y validación humana de documentos
* **CA-03.1:** El texto extraído se conserva como resultado candidato y no se considera validado al completar la extracción.
* **CA-03.2:** El texto extraído **no aparece en búsquedas documentales** mientras esté pendiente de validación.
* **CA-03.3:** La interfaz permite comparar el documento original con el texto extraído, corregirlo y confirmar su validación.
* **CA-03.4:** Solo después de validar se podrá encontrar el texto en búsquedas documentales; la tecnología de indexación se definirá en arquitectura.

---

### CA-04: Analítica y alertas
* Los análisis no deben cambiar cupos ni decisiones administrativas automáticamente.
* Los criterios cuantitativos, método de evaluación y visualización se definirán con datos representativos antes de aceptar un modelo.

---

### CA-05: Automatización Robótica de Procesos (RPA)
* Definir procesos autorizados, archivos/resultados esperados y nivel de supervisión para cada flujo.
* Los errores y reintentos deberán ser visibles y no producir duplicados; la herramienta y política concreta están por definir.

---

### CA-06: Entorno reproducible (después de aprobar arquitectura)
* **CA-06.1:** Una instalación limpia puede seguir los comandos versionados del proyecto y completar build, pruebas y arranque local sin pasos secretos no documentados.
* **CA-06.2:** El motor de base de datos y la herramienta de migraciones serán los aprobados en ADR; no se exige Flyway ni Docker Compose antes de esa decisión.

---

## 3. Criterios iniciales derivados de la reunión del 7-dic-2026

Estos criterios guían el diseño y deben validarse con la autoridad responsable antes de convertirse en aceptación final. Los valores provisionales deben ser sencillos de revisar y no activar reglas automáticas.

### CA-07: Casos especiales y uso del PPA

- Registrar todas las solicitudes recibidas dentro de la ventana autorizada, incluyendo aquellas con PPA menor a 60.
- Al cierre, permitir ordenar/visualizar las solicitudes por PPA y mostrar cupos disponibles.
- La ordenación no aprueba ni rechaza; la decisión final debe ser registrada por personas autorizadas y conservar su fuente/evidencia.
- Registrar separadamente una respuesta posterior de CPD/campus.
- El parámetro provisional de cinco materias debe mostrar su vigencia e historial y no aplicarse a otros trámites por defecto.

### CA-08: Exención de pruebas CUP/PSA

- Permitir registrar la exención como tipo de trámite diferenciado de otros cambios de carrera.
- Asociar la versión del checklist vigente a la solicitud.
- No conceder automáticamente la exención por profesión, años desde graduación ni mera completitud documental.
- Requisitos y elegibilidad concretos se probarán cuando se validen con el formulario oficial.

### CA-09: Programación de procesos académicos

- Mesa examinadora, mesa extraordinaria y curso de verano deben registrarse como flujos distintos.
- En mesa examinadora, registrar cronograma oficial, consulta/respuesta docente, propuesta y respuesta CPD; no crear inscripciones estudiantiles locales si ocurren en CPD.
- En mesa extraordinaria, registrar carta, materias solicitadas, evidencia del criterio provisional de hasta dos materias y remisión/respuesta CPD.
- En curso de verano, registrar solicitud al Consejo de Carreras y resolución; no inferir que la Dirección administra docentes/grupos si no recibió esa decisión.

### CA-10: Convocatorias y currículums

- Cada convocatoria conserva sus propios requisitos y vigencia; no se usan como reglas permanentes del sistema.
- El CV y respaldos completos no son visibles para roles distintos de Dirección en la política inicial.
- La postulación se registra manualmente; la aplicación no accede al buzón ni envía/contesta correos.
- Selección y designación son decisiones humanas, sin puntuación automática.

### CA-11: Cobertura docente

- Registrar interinato, suplencia o año sabático como necesidades/eventos de cobertura con periodo, materia/grupo, documento de respaldo y resultado comunicado.
- Los estados iniciales son simples y específicos del proceso; su cambio futuro conserva historial.
- El sistema no aprueba licencias, determina derechos laborales ni reemplaza a RR.HH.

### CA-12: Fechas y autorizaciones

- Una ventana conserva fecha de inicio/cierre, origen y documento autorizante.
- Una ampliación requiere autorización registrada y no borra la vigencia anterior.
- No generar plazos automáticamente si no existe un plazo validado.

### CA-13: Eventos y certificados

- Registrar el evento y los asistentes desde una lista/formulario recibidos; nombre, registro, celular y correo se vuelven obligatorios solo tras validar necesidad.
- Vincular certificados archivados/emitidos a asistentes con trazabilidad.
- No enviar certificados automáticamente hasta aprobar la plantilla, el remitente y la autorización.

### CA-14: Modalidad virtual

- El modelo de datos no debe impedir agregar modalidades en el futuro.
- No liberar gestión de oferta virtual de Sistemas en la primera versión mientras DEC-F-010 permanezca en conflicto.

### CA-15: Estados simples por proceso

- Los estados se definen por proceso, se presentan con etiquetas entendibles y conservan historial.
- El estado no concede permisos ni ejecuta una decisión automáticamente.
- No se crea un motor genérico de workflows para la primera versión.

### CA-16: Calidad de interfaz

Vigente desde el 2026-12-11 por instrucción del responsable del proyecto; no depende de la validación institucional. Aplica a toda tarea que cambie lo que la persona ve o usa (RNF-01, RNF-02).

- La ficha define la sección «Interfaz» antes de programar.
- La pantalla se recorre en un navegador con los perfiles que la usan.
- Los puntos V1 a V14 de [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md), §7, cumplen o no aplican.
- El resultado consta en el tracker. Con puntos pendientes, la tarea no está `Lista`.

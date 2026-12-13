# 04_BUSINESS_RULES.md
# Reglas de Negocio: Confirmadas, Provisionales y Pendientes

## 1. Propósito y estado vigente
Este documento separa las aclaraciones confirmadas de los parámetros provisionales y las reglas aún no validadas. No se debe tratar como norma institucional una regla que no tenga respaldo o confirmación. La referencia funcional es [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md).

| Tema | Estado y tratamiento |
|---|---|
| Actores | Confirmados para el alcance actual: Director, Coordinación Académica y Secretaría/Auxiliar. No hay acceso directo de estudiantes o docentes. |
| PPA de 60 | Referencia para apoyar el análisis; nunca determina automáticamente una aceptación o rechazo. |
| Cinco materias | Tope provisional para casos especiales académicos solamente. Debe ser configurable, guardar historial de cambios y no extenderse a otros trámites. No se identificó normativa explícita que lo respalde. |
| Cupos | Capacidad contextual por materia, grupo, horario y periodo; no existe un máximo global confirmado. Un valor observado de 120 no es límite universal. |
| Selección de casos especiales | Se reciben las solicitudes; al cierre se comparan PPA de mayor a menor junto con cupos disponibles. El PPA no filtra automáticamente y la decisión final es humana. |
| CUP y PSA | CUP incluye cursos con exámenes; PSA es un examen directo. La exención aclarada es de estas pruebas para profesionales; elegibilidad y formulario vigente se deben confirmar. |
| Mesas y cursos | Mesa examinadora, extraordinaria y curso de verano son flujos separados con intervenciones de CPD/Consejo. Hasta dos materias para mesa extraordinaria es provisional. |
| Resultados externos | Se registran envíos y respuestas del campus/CPD/Consejo como externos, con fecha y evidencia; no se atribuyen como decisión propia. |
| Requisitos de trámites | Requisitos universitarios base y requisitos locales pueden coexistir. Su autoridad, obligatoriedad y versionado deben registrarse; las solicitudes conservan la versión aplicada. |
| Oficios | Registrar fechas de seguimiento cuando correspondan; no asumir plazo normativo único para reiterativas. |
| POA | Almacenar información, producir reportes y comparar gestiones; no sustituir la elaboración/cálculo contable de JAF. |
| Currículums | Llegan por correo oficial, al que accede Dirección. En la aplicación inicial, CV completo solo visible a Dirección; no integrar buzón automáticamente. |
| Modalidad virtual | Hay conflicto de alcance sobre si Sistemas administra oferta virtual. Mantener modalidad extensible, pero no activar flujo virtual de Sistemas en V1 hasta resolver DEC-F-010. |
| Calendarios | Fechas y ampliaciones se basan en comunicaciones/resoluciones autorizadas; conservar vigencia y evidencia. |
| Estados | Empezar simple y por proceso, conservar historial y centralizar códigos/etiquetas para cambios futuros; sin máquina universal ni motor de workflows en V1. |
| Decisiones humanas | OCR, importación y analítica predictiva apoyan al personal; no aprueban trámites ni cambian cupos por sí solos. RPA, asistente y voz están fuera del alcance por DEC-F-025. |
| Permisos y estados | Hay una matriz inicial propuesta y revisable en `05_USER_ROLES_AND_PERMISSIONS.md`: el Director administra cuentas y configuración crítica; Coordinación mantiene capacidad operativa amplia; Secretaría/Auxiliar registra, consulta, da seguimiento y reporta según autorización. Validar por operación antes de producción. No hay máquina universal de estados aprobada. |

## 2. Reglas técnicas propuestas, sujetas a validación

Las reglas RN-01 a RN-16 que siguen son propuestas heredadas y no son normas confirmadas. En particular, los índices que exigen un único Director activo, la transferencia atómica, las invitaciones de 48 horas, las exclusividades de aprobación, la máquina universal de estados, el umbral F1, los rangos de semáforo y las restricciones presupuestarias no deben implementarse como reglas institucionales sin validación expresa.

---

## 3. Catálogo heredado de reglas propuestas

### RN-01: Asignación del rol de Dirección (por validar)
* **Estado:** No se confirmó la regla de un único usuario activo con ese rol ni el mecanismo técnico. No crear una restricción de base de datos hasta validar el procedimiento institucional.

### RN-02: Transferencia de autoridad de Dirección (por validar)
* **Estado:** Necesidad, participantes, respaldo documental y controles del proceso pendientes de confirmación. La transacción descrita en la versión anterior es una propuesta técnica, no un flujo aprobado.

### RN-03: Soberanía Humana sobre el OCR
* **Descripción:** Ningún texto extraído por visión artificial e inteligencia artificial se indexa de forma automática en el motor de búsqueda institucional.
* **Flujo Obligatorio:**
  1. Todo documento procesado nace con `estado_validacion = 'PENDIENTE_VALIDACION'` y `vector_busqueda = NULL`.
  2. Un funcionario con permiso por definir debe revisar el texto, corregir discrepancias y confirmar la validación.
  3. Solo después de validar se podrá incorporar el texto a la búsqueda oficial; motor e indexación se decidirán en arquitectura.

### RN-04: Supervisión humana de análisis predictivo
* **Descripción:** Las alertas predictivas generadas por el método que se evalúe son **consultivas**.
* **Límite:** Una predicción no debe modificar oferta, cupos ni decisiones administrativas automáticamente. El rol autorizado para cada actuación debe validarse.

### RN-05: Evaluación de Machine Learning (criterios por definir)
* **Estado:** Algoritmo, métricas, partición temporal, suficiencia de datos y umbral de activación deben acordarse después de evaluar datos reales. No existe un F1 mínimo aprobado.

### RN-06: Clasificación de alertas predictivas (por definir)
* **Estado:** No se aprobaron colores, rangos de probabilidad ni acciones obligatorias. Cualquier visualización debe presentar la estimación y sus límites sin convertirla en regla de decisión.

### RN-07: Estados y actuaciones de trámites (por proceso)
* **Estado:** No existe una máquina universal aprobada. Como base inicial, usar estados simples por proceso, conservar historial y etiquetar como externo el resultado del CPD/campus/Consejo. No inferir permisos desde el estado.

### RN-08: Roles en las actuaciones (por validar)
* **Estado:** La entrevista describe responsabilidades generales y funciones compartidas; no determina estas exclusividades. Confirmar la matriz antes de restringir acciones por rol.

### RN-09: Revisión de requisitos (por tipo de trámite)
* **Estado:** Los requisitos y verificaciones dependen de la instancia responsable y del tipo de trámite; no se asume una condición única de dictamen.

### RN-10: Inmutabilidad del Historial de Transiciones
* **Descripción:** Cada vez que un trámite cambia de estado, el sistema genera obligatoriamente un registro en `historial_estados_tramite` indicando: `tramite_id`, `estado_anterior`, `estado_nuevo`, `usuario_id`, `rol_en_momento`, `comentario_o_dictamen` y `fecha_transicion`.

### RN-11: Protección de la Bitácora de Auditoría
* **Propuesta técnica:** Registrar cambios relevantes y proteger el historial contra modificación no autorizada. Eventos, retención y controles administrativos deben definirse en la política de auditoría.

### RN-12: Alta de usuarios internos (mecanismo por definir)
* **Estado:** No se confirmó el uso de invitaciones, su responsable ni su vencimiento.

### RN-13: Acyclicidad de la Malla de Prerrequisitos
* **Descripción:** La relación de prerrequisitos entre asignaturas modela un Grafo Acíclico Dirigido (DAG). No se permiten dependencias circulares (ej. Asignatura A exige B, y B exige A).

### RN-14: Consistencia de datos de cierre (propuesta)
* **Descripción:** La siguiente comprobación es una propuesta que debe contrastarse con el significado de los datos institucionales antes de usarla:
  $$\text{aprobados} + \text{reprobados} + \text{abandonos} \le \text{inscritos\_finales}$$

### RN-15: Alerta por cobertura docente (propuesta)
* **Estado:** La detección puede evaluarse como alerta operativa; momento, datos requeridos y responsables están pendientes.

### RN-16: Registro de POA
* **Estado:** El sistema almacena la información disponible, genera reportes y compara gestiones anteriores. No se plantea reemplazar cálculos contables ni establecer restricciones presupuestarias automáticas.

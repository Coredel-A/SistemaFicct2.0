# 00_PROJECT_CONSTITUTION.md
# Bases Técnicas y Reglas Globales del Proyecto

## 1. Propósito, vigencia y jerarquía documental

Este documento reúne principios generales para el **Sistema Web de Gestión Administrativa de la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)**. No es una fuente superior a los requisitos validados ni convierte decisiones técnicas pendientes en compromisos.

El orden de lectura y la jerarquía documental se definen en [SDD_INDEX.md](./SDD_INDEX.md). La referencia funcional vigente es [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md); las decisiones funcionales se registran en [DECISION_REGISTER.md](./decisions/DECISION_REGISTER.md). Las decisiones técnicas se registran en [ARCHITECTURE_DECISION_RECORDS.md](./decisions/ARCHITECTURE_DECISION_RECORDS.md) y solo son vinculantes cuando su estado sea **Aceptado**.

Los detalles concretos de versiones, librerías, almacenamiento, autenticación, permisos por acción, estados de trámite y métricas que aparecen más abajo son propuestas preliminares, no reglas aprobadas. En caso de contradicción, prevalecen los requisitos y aclaraciones consolidados; no se debe implementar un detalle provisional como regla de negocio.

### Principios confirmados

- La aplicación es interna en su alcance actual y contempla tres actores humanos: Director, Coordinación Académica y Secretaría/Auxiliar.
- Estudiantes, docentes y unidades externas no tienen cuentas en el alcance actual; el personal interno registra sus solicitudes, documentos y respuestas.
- OCR, importación asistida, analítica predictiva, RPA y asistente (incluida voz como capacidad objetivo) forman parte del alcance del proyecto. Su orden de construcción puede ser incremental, sin excluirlos del diseño.
- Los componentes automatizados apoyan el trabajo y no sustituyen decisiones administrativas humanas.
- La calidad de la interfaz es un requisito: una función con pantallas solo está terminada si, además de funcionar, cumple [FRONTEND_UI_UX_STANDARDS.md](./design/FRONTEND_UI_UX_STANDARDS.md).
- El backend es responsable de aplicar autorización y registrar las operaciones sensibles; la interfaz no constituye un control de seguridad.

Los roles, permisos detallados, tecnologías y mecanismos operativos se precisarán en sus documentos especializados y se validarán antes de considerarlos definitivos.

---

## 2. Arquitectura objetivo y patrón de comunicación

La arquitectura objetivo contempla una aplicación web interna, un backend transaccional, persistencia relacional PostgreSQL y servicios especializados para OCR, importación asistida, analítica, RPA y asistente. React/TypeScript, Spring Boot/Java y Python/FastAPI son tecnologías de referencia; versiones, despliegue y dependencias concretas se confirmarán en ADRs.

### Frontera de comunicación (principio)
* **`web-client` utiliza `core-api`** para las operaciones de negocio; el mecanismo de sesión y autenticación se definirá en seguridad.
* **`web-client` NUNCA llama directamente a `ai-worker-api`**.
* **`core-api` controla las operaciones y autorización:** valida permisos, registra las acciones sensibles y coordina servicios especializados mediante contratos internos protegidos.
* El enfoque de almacenamiento fuera de la base de datos detrás de `DocumentStorage` está aceptado en ADR-012; el destino/responsable de respaldos y la retención siguen pendientes. La cola durable, transferencia de binarios y autenticación entre servicios están por decidir. No se presupone volumen compartido entre servicios ni credencial compartida específica.

---

## 3. Stack Tecnológico de Referencia (pendiente de fijar)

> **Candidatos no aprobados:** Todas las versiones, herramientas y dependencias enumeradas en esta sección son opciones heredadas de diseño. No constituyen un stack aprobado, no deben copiarse a manifiestos y no autorizan la inicialización de servicios. La selección y sus versiones deben validarse y registrarse en un ADR antes de generar la base del software.

### 3.1. Frontend (`web-client`)

> **Sustituido:** la lista siguiente se conserva como antecedente. Lo vigente está en [ARCHITECTURE_REACT_TS.md](./architecture/ARCHITECTURE_REACT_TS.md) (ADR-010, ADR-011 y ADR-014).

* **Core:** React 18, TypeScript 5.x, Vite.
* **Estilos y Componentes UI:** Tailwind CSS + `shadcn/ui` (Radix UI) + `lucide-react` (iconografía limpia e institucional).
* **Gestión de Estado y Caché:**
  * Estado del servidor (fetching, caché, mutaciones): `@tanstack/react-query`.
  * Estado global del cliente (sesión JWT, rol activo, preferencias UI): `zustand`.
* **Formularios y Validación:** `react-hook-form` + `zod`.
* **Tablas, Gráficos y Visor OCR:**
  * Tablas avanzadas y filtros: `@tanstack/react-table`.
  * Dashboards y semaforización predictiva: `recharts`.
  * Visor comparativo dual OCR (PDF/Imágenes con zoom): `react-pdf` + `react-zoom-pan-pinch`.
* **Cliente HTTP:** `axios` configurado con interceptores automáticos para inyectar `Authorization: Bearer <token>` y manejar expiración de sesión (HTTP 401/403).

### 3.2. Backend Transaccional (`core-api`)
* **Core:** Java 17 (JDK), Spring Boot 3.2+.
* **Dependencias candidatas (no aprobadas):**
  * `Spring Web` (REST Controllers).
  * `Spring Security` + `jjwt` (Autenticación Stateless con JWT y RBAC).
  * `Spring Data JPA` / `Hibernate` (ORM).
  * `Flyway` (Migraciones versionadas de base de datos SQL).
  * `Bean Validation` (`jakarta.validation` para DTOs).
  * `Lombok` y `MapStruct` (Reducción de boilerplate y mapeo Entidad <-> DTO).
  * `Spring WebFlux` (`WebClient` exclusivamente para llamadas HTTP síncronas/asíncronas hacia `ai-worker-api`).
* **Estructura de Paquetes (Modular por Dominio):**
  ```text
  bo.edu.uagrm.ficct.sistemas.gestion
  ├── config/          (Seguridad, CORS, WebClient, Swagger/OpenAPI)
  ├── common/          (ApiResponse, PageResponse, Excepciones Globales, Auditoría AOP)
  └── modules/
      ├── auth/        (Usuarios, Roles, Invitaciones, Transferencia Dirección, Bitácora)
      ├── documental/  (Correspondencia, Documentos Digitales, Expedientes, Trámites/StateMachine)
      ├── academico/   (Periodos, Materias, Grupos, Cupos, Migración Planes, Carga Docente)
      ├── institucional/(Titulados, Investigaciones, POA, Eventos)
      ├── inteligencia/(Orquestación OCR, Búsqueda Avanzada/Semántica, Asistente)
      ├── analitica/   (Dashboard, Reportes, Alertas Administrativas y Predictivas)
      └── rpa/         (Orquestación de tareas RPA, validación e incidencias)
  ```

### 3.3. Microservicio Especializado (`ai-worker-api`)
* **Core:** Python 3.10+, FastAPI, Uvicorn, Pydantic v2.
* **Visión Artificial y OCR:** `opencv-python-headless` (escala de grises, filtro Gaussiano, binarización Otsu, deskewing/corrección de inclinación), `pytesseract` (Tesseract OCR configurado en idioma español `spa`), `pdf2image` / `PyMuPDF` (`fitz`).
* **Machine Learning y Datos:** `scikit-learn` (Random Forest Classifier + Logistic Regression), `pandas`, `numpy`, `joblib` (persistencia de modelos entrenados).
* **Automatización RPA y PDF:** `playwright` (ejecución headless desatendida), `WeasyPrint` o `ReportLab` (generación de informes PDF institucionales).
* **Búsqueda Semántica y Asistente NLP:** `sentence-transformers` o pipeline NLP ligero conectado a consultas parametrizadas seguras.

---

## 4. Guardarraíles y reglas por validar

Esta sección contiene propuestas heredadas. No se consideran reglas inmutables hasta que se contrasten con la especificación consolidada y se validen con la Dirección. En particular:

- Hay una matriz inicial propuesta en `05_USER_ROLES_AND_PERMISSIONS.md`: Dirección administra cuentas y configuración crítica, Coordinación mantiene capacidad operativa amplia y Secretaría/Auxiliar registra/consulta/da seguimiento según autorización. No es una política final ni asigna autoridad legal por proceso.
- No existe una máquina de estados universal aprobada para todos los trámites; los flujos deben diferenciar casos especiales académicos, trámites especiales y respuestas externas.
- El PPA de 60 es referencial, no una regla automática.
- El límite provisional de cinco materias solo corresponde a casos especiales académicos y debe ser configurable con historial.
- No hay umbral de producción aprobado para modelos predictivos ni límites universales para cupos.
- No se ha decidido un plazo único para reiterativas ni un proveedor/volumen definitivo para archivos.

Los puntos siguientes se conservan como propuestas de diseño, no como políticas confirmadas.

### 4.1. Control de Acceso Basado en Roles (RBAC)
La matriz de `05_USER_ROLES_AND_PERMISSIONS.md` es la base inicial propuesta, no una política inmutable. El Director controla las cuentas y la configuración crítica; Coordinación conserva acceso operativo amplio, y Secretaría/Auxiliar apoya el registro, consulta, seguimiento y reportes autorizados. No inferir autoridad para aprobar trámites desde el rol técnico. Validar permisos por acción/dato antes de producción y probarlos en el backend.

### 4.2. Supervisión humana de componentes inteligentes
Ningún componente inteligente o automatizado puede alterar estados críticos de negocio por cuenta propia:
* **OCR e importación:** Los datos extraídos son resultados candidatos y requieren revisión antes de confirmarse como información oficial. Los permisos y formatos se definirán por proceso.
* **Analítica predictiva:** Sus resultados son apoyo para la decisión humana; no abren grupos, cambian cupos ni aprueban trámites automáticamente. Algoritmos y umbrales aún no están aprobados.
* **RPA y asistente:** Sus resultados deben tener trazabilidad y permisos mínimos. La automatización no equivale a aprobación, firma oficial o envío; el alcance de acciones del asistente se definirá en contratos autorizados.

### 4.3. Historial de actuaciones
Los cambios y decisiones relevantes deben conservar actor, fecha, objeto y motivo cuando corresponda. Los estados y transiciones se definirán por tipo de proceso; no se impone una máquina universal ni un conjunto global de roles autorizados.

### 4.4. Bitácora de Auditoría
* Las operaciones sensibles y los cambios relevantes deben registrarse con trazabilidad. El mecanismo de implementación y el detalle de eventos se decidirán en el diseño técnico.
* La bitácora deberá tener controles contra modificación no autorizada; el alcance de inmutabilidad y controles administrativos se definirá en el diseño de auditoría.

---

## 5. Estándares de Código y Contratos API (propuesta)

Las librerías, formato de respuesta y versiones de este apartado son ejemplos que deberán concretarse después de aprobar el stack y los contratos.

1. **Separación de modelos:** La API no deberá exponer directamente modelos de persistencia; la herramienta concreta de DTO dependerá de la versión de Java aprobada.
2. **Envoltorio Estándar de Respuesta (`ApiResponse<T>`):**
   ```json
   {
     "success": true,
     "message": "Operación ejecutada correctamente",
     "data": { ... },
     "timestamp": "2026-08-15T10:30:00Z",
     "errors": null
   }
   ```
3. **Convenciones de Nomenclatura:**
   * **Base de datos (PostgreSQL):** `snake_case` en plural para tablas (`tramites_estudiantiles`), `snake_case` en singular para columnas (`fecha_registro`). Llaves primarias `id` (BIGSERIAL o UUID según entidad).
   * **Backend (Java):** `CamelCase` para clases, `camelCase` para métodos y propiedades JSON.
   * **Microservicio (Python):** `snake_case` siguiendo PEP-8.
   * **Frontend (React/TS):** `PascalCase` para componentes (`.tsx`), `camelCase` para hooks (`useTramites.ts`) y utilidades.
4. **Idioma del Dominio:** Todo el código de dominio (nombres de tablas, entidades, variables de negocio, endpoints y mensajes de error) debe escribirse en **español técnico claro** (ej. `/api/v1/tramites`, `TramiteEstudiantil`, `AlertaPredictiva`) para mantener trazabilidad 1:1 con la documentación IEEE 830 y los diagramas UML del proyecto de grado.
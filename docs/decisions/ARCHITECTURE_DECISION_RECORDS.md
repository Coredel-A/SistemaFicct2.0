# ARCHITECTURE_DECISION_RECORDS.md
# Registro de Decisiones de Arquitectura (ADRs)

Este documento registra formalmente las decisiones de arquitectura de software adoptadas para el **Sistema Web de Gestión Administrativa con Alertas Predictivas y OCR para la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)**.

## Estado de las decisiones

Los ADR existentes son borradores heredados, excepto los que tienen aprobación explícita. La etiqueta **Aceptado** se conserva solo si la decisión sigue vigente y fue validada. El enfoque de almacenamiento local detrás de `DocumentStorage` está aceptado; el destino/responsable de respaldo y la política de retención siguen abiertos. También siguen abiertos la cola durable, autenticación servicio-a-servicio, librerías frontend/backend, algoritmo y umbrales ML, y ejecución técnica de RPA. No implementar una decisión técnica únicamente porque tenga ese estado en una versión antigua de este archivo.

---

## Índice de Decisiones (ADRs)

* [ADR-001: Frontera entre cliente, API central y servicios especializados](#adr-001-frontera-entre-cliente-api-central-y-servicios-especializados)
* [ADR-002: Ejecución de tareas especializadas sin bloquear solicitudes](#adr-002-ejecución-de-tareas-especializadas-sin-bloquear-solicitudes)
* [ADR-003: Auditoría de operaciones sensibles](#adr-003-auditoría-de-operaciones-sensibles)
* [ADR-004: Separación de modelos internos y contratos API](#adr-004-separación-de-modelos-internos-y-contratos-api)
* [ADR-005: Búsqueda documental](#adr-005-búsqueda-documental)
* [ADR-006: Almacenamiento y acceso a documentos](#adr-006-almacenamiento-y-acceso-a-documentos)
* [ADR-007: Evaluación de análisis predictivo de cupos](#adr-007-evaluación-de-análisis-predictivo-de-cupos)
* [ADR-008: Gestión de datos y estado en frontend](#adr-008-gestión-de-datos-y-estado-en-frontend)
* [ADR-009: Automatización de tareas (RPA)](#adr-009-automatización-de-tareas-rpa)
* [ADR-010: Stack y versiones del arranque](#adr-010-stack-y-versiones-del-arranque)
* [ADR-011: Autenticación por sesión en servidor](#adr-011-autenticación-por-sesión-en-servidor)
* [ADR-012: Almacenamiento de archivos detrás de una interfaz](#adr-012-almacenamiento-de-archivos-detrás-de-una-interfaz)
* [ADR-013: Estructura del repositorio, calidad y CI](#adr-013-estructura-del-repositorio-calidad-y-ci)
* [ADR-014: Tecnología y calidad del cliente web](#adr-014-tecnología-y-calidad-del-cliente-web)
* [ADR-015: Servicio OCR local](#adr-015-servicio-ocr-local)

---

### ADR-001: Frontera entre cliente, API central y servicios especializados
* **Estado:** Aceptado como principio; detalles de autenticación y transporte pendientes.
* **Contexto:** Se requería definir el esquema de comunicación entre el frontend web, el backend transaccional y el microservicio de IA/OCR.
* **Decisión:** El cliente web solicita operaciones al backend central. Los servicios especializados no exponen al cliente operaciones privilegiadas. La autenticación interna y el despliegue concreto se decidirán en una revisión técnica.
* **Consecuencias:** Reduce la exposición de operaciones privilegiadas. La autenticación, auditoría y despliegue aún deben concretarse.

---

### ADR-002: Ejecución de tareas especializadas sin bloquear solicitudes
* **Estado:** Propuesto; mecanismo por decidir.
* **Contexto:** OpenCV, PyTesseract y Scikit-Learn consumen intensamente la CPU. En Python, si estas librerías corren dentro del `event loop` asíncrono de FastAPI, congelan todas las peticiones entrantes.
* **Decisión:** Las tareas largas o intensivas no deben bloquear la navegación ni las operaciones transaccionales. El mecanismo (proceso worker, cola, pool u otro) se elegirá según carga y operación; no se exige `asyncio.to_thread` para todos los casos.
* **Consecuencias:** La implementación deberá probar que trabajos intensivos no bloqueen las operaciones interactivas.

---

### ADR-003: Auditoría de operaciones sensibles
* **Estado:** Principio aceptado; mecanismo de implementación pendiente.
* **Contexto:** Se requiere trazabilidad de operaciones relevantes; las políticas institucionales de retención y acceso deben confirmarse.
* **Decisión:** Registrar las acciones sensibles y cambios relevantes con actor, fecha, objeto y resultado cuando corresponda. AOP, listeners, transacciones y política de retención se decidirán durante el diseño detallado.
* **Consecuencias:** Facilita seguimiento y revisión. La protección contra alteración y el acceso administrativo deberán especificarse.

---

### ADR-004: Separación de modelos internos y contratos API
* **Estado:** Principio aceptado; versión y herramientas pendientes.
* **Contexto:** Exponer entidades JPA directamente en controladores REST acopla la base de datos con la API y genera problemas de serialización recursiva con Jackson.
* **Decisión:** La API no expondrá directamente modelos de persistencia. El mecanismo de DTO, versión de Java y librerías de mapeo se definirán al fijar el stack.
* **Consecuencias:** Reduce acoplamiento entre persistencia y API; el patrón concreto se evaluará con el stack elegido.

---

### ADR-005: Búsqueda documental
* **Estado:** Propuesto; evaluar contra formatos, volumen y recursos disponibles.
* **Contexto:** El sistema requiere búsqueda avanzada de texto completo sobre los documentos validados por OCR.
* **Decisión:** La búsqueda debe limitarse a documentos autorizados y a texto validado. La tecnología de indexación se seleccionará al conocer volumen, necesidad semántica y capacidad operativa.
* **Consecuencias:** La opción se evaluará por volumen, idioma, precisión de búsqueda y recursos operativos.

---

### ADR-006: Almacenamiento y acceso a documentos
* **Estado:** Principio aceptado; enfoque concretado en ADR-012. Límites, retención y respaldo siguen pendientes.
* **Contexto:** La base de datos relacional no debe saturarse almacenando archivos binarios pesados (PDFs e imágenes escaneadas).
* **Decisión:** Mantener metadatos y referencias a documentos en el modelo transaccional, y limitar el acceso a través del backend. Proveedor, estructura de almacenamiento, transferencia y retención deben compararse antes de elegir una opción.
* **Consecuencias:** Alta eficiencia, escalabilidad de almacenamiento y reducción del tráfico de red interna.

---

### ADR-007: Evaluación de análisis predictivo de cupos
* **Estado:** Pendiente de datos y evaluación.
* **Contexto:** La predicción de sobredemanda de cupos combina múltiples variables históricas no lineales (demanda insatisfecha, reprobación y prerrequisitos).
* **Decisión:** Comparar enfoques descriptivos, basados en reglas y predictivos con datos representativos. No hay algoritmo, métrica ni umbral mínimo aprobados.
* **Consecuencias:** El método elegido deberá documentar incertidumbre y limitaciones, evitando presentar estimaciones como decisiones.

---

### ADR-008: Gestión de datos y estado en frontend
* **Estado:** No adoptado por ahora; ver ADR-014.
* **Contexto:** Redux genera boilerplate excesivo y mezclar caché del servidor con estado de la interfaz provoca inconsistencias de datos.
* **Decisión propuesta:** Separar responsabilidades:
  * `@tanstack/react-query` para fetching, caché reactiva e invalidación de mutaciones.
  * `zustand` para el estado global del cliente (sesión JWT, rol activo y controles del Visor Dual).
* **Consecuencias:** Separar estado remoto y estado de interfaz puede facilitar mantenimiento; validar con una prueba de concepto.

---

### ADR-009: Automatización de tareas (RPA)
* **Estado:** Capacidad objetivo aceptada; tecnología y nivel de autonomía por definir.
* **Contexto:** Se requiere consolidar correspondencia y generar reportes oficiales en PDF con formato facultativo idéntico al emitido manualmente.
* **Decisión:** La automatización debe operar con permisos mínimos, registrar ejecuciones y requerir revisión humana en los resultados que puedan tener efecto administrativo. La herramienta se seleccionará para el flujo autorizado.
* **Consecuencias:** La automatización puede reducir tareas repetitivas; la fidelidad, los reintentos y la autonomía dependerán de cada flujo aprobado.

---

### ADR-010: Stack y versiones del arranque
* **Estado:** Aceptado — aprobado por el responsable del proyecto el 2026-12-07 (sesión de arranque del Incremento 0). Resuelve DEC-T-001.
* **Contexto:** El Incremento 0 necesita un stack fijado para crear manifiestos reproducibles. Las tecnologías de referencia ya estaban documentadas (React/TS, Spring Boot/Java, PostgreSQL, Python).
* **Decisión:**
  * Frontend: React 19 + TypeScript 6.0 + Vite 8, sobre Node.js 24 LTS. Pruebas con Vitest y Testing Library.
  * API central: Spring Boot 4.2 sobre Java 21 LTS, con Maven (wrapper), Spring Data JPA y Flyway.
  * Base de datos: PostgreSQL 17; en desarrollo, mediante Docker Compose; en pruebas, mediante Testcontainers.
  * Servicio Python: no se crea en el Incremento 0; se incorpora en el Incremento 6 (OCR), con versión a fijar entonces.
  * Las versiones exactas (patch) están fijadas en `apps/api/pom.xml`, `apps/web/package.json`/`package-lock.json` y el `README.md` raíz.
* **Consecuencias:** Respeta las referencias documentadas y aprovecha el JDK ya disponible. Mantener dos cadenas de build (Maven y npm). Node 24 está en mantenimiento LTS; revisar la migración a una LTS posterior antes de su fin de soporte. Sustituye las versiones candidatas de `00_PROJECT_CONSTITUTION.md` (Java 17, React 18, etc.).

---

### ADR-011: Autenticación por sesión en servidor
* **Estado:** Mecanismo aceptado; política operativa inicial propuesta el 2026-12-07 y pendiente de validación de Dirección antes de habilitar cuentas reales. Implementación en el Incremento 1.
* **Contexto:** Solo tres perfiles internos usan la aplicación (DEC-F-001); no hay clientes externos ni móviles en el alcance.
* **Decisión:** Spring Security con sesión del lado del servidor, cookie `HttpOnly` y protección CSRF; sin JWT. Contraseñas con hash adaptativo (BCrypt o Argon2, a documentar en configuración, RNF-04). Sin registro abierto. Propuesta DEC-T-004: el primer usuario Director se crea mediante bootstrap seguro y el Director da de alta/desactiva las otras cuentas; no se versionan credenciales ni se borran cuentas con historial. Duración inicial recomendada: 30 minutos de inactividad y máximo 8 horas por sesión. Recuperación manual a cargo de Dirección. En el Incremento 0 todas las rutas, salvo el health check, se deniegan y no existe ninguna cuenta.
* **Implementación (Incremento 1, 2026-12-07; valores iniciales revisables):**
  * Contraseñas: `DelegatingPasswordEncoder` con BCrypt de coste 12 (hash con prefijo `{bcrypt}` para poder migrar de algoritmo); mínimo 12 caracteres, máximo 72 bytes (límite de BCrypt) y sin contener el nombre de usuario. Configurable con `ficct.contrasena.*`.
  * Sesión: en memoria del servidor; cookie `FICCT_SESION` `HttpOnly`, `Secure` y `SameSite=Strict`; nueva sesión en cada inicio (contra fijación). Un filtro aplica 30 min de inactividad, 8 h de duración máxima y el cierre inmediato si la cuenta se desactiva (`ficct.sesion.*`). Al reiniciar la API las sesiones se pierden.
  * CSRF: modo SPA de Spring Security (cookie `XSRF-TOKEN` + cabecera `X-XSRF-TOKEN`), también para el inicio de sesión; el token se rota al iniciar y cerrar sesión.
  * Autorización: matriz fija `MatrizPermisos` (perfil → permisos), aplicada en reglas de URL y en los métodos de servicio (`@PreAuthorize`); todo lo no declarado se deniega.
  * Arranque: comando `--arranque-director` sin servidor web, de un solo uso (bloqueo consultivo de PostgreSQL), contraseña leída por consola sin eco.
  * Auditoría: tabla `bitacora_auditoria` de solo inserción (triggers que rechazan `UPDATE`, `DELETE` y `TRUNCATE`).
* **Consecuencias:** Más simple que JWT para usuarios internos y permite cerrar una sesión de inmediato. El bootstrap y los tiempos de sesión deben validarse antes de producción y pueden revisarse. Un futuro cliente móvil o externo, o un SSO institucional, requeriría una nueva decisión. Sustituye la mención a `jjwt`/"sesión JWT" en la Constitución y en ADR-008.

---

### ADR-012: Almacenamiento de archivos detrás de una interfaz
* **Estado:** Abstracción aceptada; política operativa inicial propuesta el 2026-12-07. Concreta ADR-006 y resuelve parcialmente DEC-T-002.
* **Decisión:** La API define el puerto `DocumentStorage` (Incremento 0: solo la interfaz, sin implementación). En el Incremento 2 se conecta una implementación sobre un directorio local o volumen, fuera de la base de datos, con metadatos y clave en PostgreSQL y acceso solo a través del backend. La propuesta inicial de formatos, límites, respaldo y tratamiento de eliminación está en DEC-T-002; los formatos y valores son revisables.
* **Pendiente:** Confirmar con Dirección/soporte técnico la lista final de formatos, tamaño, política institucional de retención, destino y responsable de respaldos y restauración (RNF-11, RNF-18). No habilitar cargas en producción hasta aprobar esos controles.
* **Implementación (Incremento 2, 2026-12-07):** `AlmacenamientoLocal` implementa `DocumentStorage` sobre `FICCT_ALMACENAMIENTO_DIRECTORIO` con claves aleatorias (sin nombre original ni ruta controlada por la persona usuaria), escritura atómica y comprobación de que la ruta no sale del directorio. Los metadatos (nombre original, formato, tamaño, SHA-256, autor y fecha) están en `correspondencia_adjunto`. La carga está deshabilitada por defecto (`FICCT_ADJUNTOS_CARGA_HABILITADA=false`); solo se habilita en desarrollo. No hay borrado de archivos.
* **Consecuencias:** Simple y sin costos externos; permite cambiar a otro proveedor sin reescribir el dominio. Un directorio local concentra los archivos en un servidor y exige respaldos cifrados fuera de ese volumen y pruebas periódicas de restauración.

---

### ADR-013: Estructura del repositorio, calidad y CI
* **Estado:** Aceptado — aprobado por el responsable del proyecto el 2026-12-07.
* **Decisión:** Un único repositorio Git (rama `main`) con `apps/api`, `apps/web` y `docs/`. Formato y lint: Spotless con google-java-format (falla `mvn verify`) en la API; ESLint y Prettier en la web. Pruebas: JUnit 5 + Testcontainers en la API; Vitest en la web. CI con GitHub Actions (`.github/workflows/ci.yml`). Secretos solo en `.env` (no versionado) o variables de entorno; `.env.example` contiene valores de ejemplo.
* **Consecuencias:** Un solo lugar para código y especificación, con trazabilidad conjunta. La CI solo se ejecuta cuando el repositorio se publique en GitHub; si se usa otra plataforma, el workflow debe adaptarse.

---

### ADR-014: Tecnología y calidad del cliente web
* **Estado:** Aceptado el 2026-12-11 (base, estándares y navegación con direcciones propias).
* **Contexto:** Los documentos describían Tailwind, shadcn/ui, Zustand, React Query, Axios y JWT, pero el cliente se construyó con React y CSS propio. Los documentos de diseño no estaban en el índice SDD y ningún criterio evaluaba la interfaz, por lo que las pantallas quedaron desiguales.
* **Decisión:**
  * Mantener React, TypeScript, CSS con tokens y `fetch`. Zustand y React Query no se instalan mientras el estado local alcance; pueden reconsiderarse si el proyecto de grado los exige o si crece la necesidad de caché.
  * [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md) es obligatorio y CA-16 es condición de cierre.
  * Adoptar React Router (`react-router`, versión exacta en `package.json`; aceptado por el usuario el 2026-12-11) para que cada módulo y registro tenga su dirección, funcionen recargar y volver, los filtros queden en la dirección y se avise de cambios sin registrar. Solo cambia la navegación del cliente: la API sigue autorizando cada operación.
* **Consecuencias:** documentación y código coinciden. Los componentes comunes se mantienen en el proyecto, con más trabajo propio que una librería. Sustituye la propuesta de ADR-008.

---

### ADR-015: Servicio OCR local
* **Estado:** Creación del servicio Python aceptada por el usuario el 2026-12-11. La cola, la autenticación interna y la indexación son **provisionales, solo para desarrollo**.
* **Contexto:** El Incremento 6 necesita OCR y no había un procesador aprobado. Los documentos no pueden enviarse a servicios externos sin autorización y revisión de privacidad. Concreta ADR-001, ADR-002, ADR-005 y ADR-010.
* **Decisión:**
  * `apps/ocr`: Python 3.13, FastAPI y Tesseract 5.5 (español) en un contenedor, sin estado ni base de datos. Versiones exactas en `requirements.txt`; Tesseract proviene de los paquetes de Debian de la imagen.
  * La API envía una copia del documento, nunca la ruta ni acceso al almacenamiento, y comprueba antes su SHA-256.
  * Provisional: token compartido (`OCR_TOKEN_SERVICIO`) y puerto publicado solo en `127.0.0.1`.
  * Provisional: ejecutor en memoria de la API con estado en PostgreSQL, sin reintentos automáticos. Un reinicio marca como fallidos los trabajos pendientes.
  * Provisional: índice de texto completo de PostgreSQL solo sobre texto validado.
  * Deshabilitado por defecto (`FICCT_OCR_HABILITADO=false`).
* **Consecuencias:** Los documentos se procesan en la propia máquina y el motor puede cambiarse detrás de `MotorOcr`. El servicio no llama a sistemas externos, pero `compose.yaml` no bloquea la salida a Internet del contenedor; debe decidirse para producción. Con más de una instancia de la API, el ejecutor en memoria no sirve: el arranque de una marcaría como interrumpidos los trabajos de otra.
* **Pendiente:** cola durable, reintentos e idempotencia (DEC-T-003), autenticación entre servicios, aislamiento de red, despliegue y medición de calidad con documentos autorizados.

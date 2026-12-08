# Estado y Backlog de Implementación

**Última actualización:** 2026-12-08
**Estado global:** Incrementos 0 y 1 listos para desarrollo. Incremento 2 (correspondencia y documentos) listo para desarrollo con alcance parcial: base validada en local y con commit; la base provisional del 2026-12-08 (campos mínimos, corrección, anulación, bandeja) está implementada y validada en local, sin commit. **No apto para producción.** CI pendiente hasta el push. Existe una base operativa provisional para orientar cambios futuros; la validación institucional y la política de conservación/respaldos antes de producción siguen pendientes.
**Plan:** [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)  
**Catálogo funcional:** [MODULE_CATALOG.md](../MODULE_CATALOG.md)  
**Fuente de requisitos:** [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](../ESPECIFICACION_CONSOLIDADA_SISTEMA.md)

Las casillas `[X]` en la sección documental significan que existe el documento; no significan aprobación final. Las fases de software solo avanzan cuando pasan sus criterios de salida.

## 1. Estado actual

- El repositorio contiene `apps/api` (Spring Boot), `apps/web` (React/Vite), `docs/` y la configuración raíz (`compose.yaml`, `.env.example`, CI). Versiones y comandos en el [README](../../README.md).
- Git inicializado (rama `main`) el 2026-12-07 con los documentos preservados. Repositorio remoto **privado**: `https://github.com/Coredel-A/SistemaFicct2.0`.
- Stack (ADR-010), mecanismo de autenticación (ADR-011), enfoque de almacenamiento (ADR-012) y estructura/CI (ADR-013) aprobados el 2026-12-07.
- La división funcional propuesta comprende 17 módulos y está trazada a RF-01–RF-33 y CU-01–CU-34.
- Hay estados iniciales simples propuestos por proceso. Correspondencia usa actuaciones e indicadores derivados como base provisional; validar con las autoridades si requiere estados manuales.
- Se documentaron propuestas revisables para la matriz de permisos (DEC-F-011), operación de cuentas/sesiones (DEC-T-004) y formatos/límites/retención/respaldo (DEC-T-002). Dirección debe validar la matriz y el procedimiento de cuentas antes de producción; soporte técnico/Dirección deben confirmar retención y respaldos antes de habilitar cargas en producción.

## 2. Próximo trabajo (orden de ejecución)

### A. Preparar decisiones de arranque

- [ ] Revisar la matriz propuesta de DEC-F-011 y confirmar permisos por operación antes de producción.
- [X] Restricción inicial de CV completo a Dirección documentada; validar permisos de datos mínimos de postulaciones antes de habilitarlos.
- [X] Aprobar stack/versiones, runtime, estructura de aplicaciones y comandos de desarrollo/pruebas (ADR-010, ADR-013; 2026-12-07).
- [ ] Validar operación de cuentas y duración de sesión propuesta. *Mecanismo aprobado (ADR-011); Director administra altas/bajas en la propuesta DEC-T-004; bootstrap y tiempos de sesión deben confirmarse antes de producción.*
- [ ] Validar la política de archivos propuesta. *Abstracción aprobada (ADR-012); formatos/límites propuestos; retención, destino/responsable de respaldos y restauración deben confirmarse antes de producción (DEC-T-002).*
- [X] Verificar/inicializar Git conservando los cambios documentales existentes (commit inicial `a835257`, publicado en GitHub).

### B. Crear esqueleto técnico

- [X] Documentar comandos reproducibles para instalar, ejecutar y probar ([README](../../README.md)).
- [X] Añadir health checks y manejo de secretos (`.env` no versionado, `.env.example` sin credenciales reales).
- [ ] Validación de configuración: la API no tiene valores por defecto para `DB_URL`/`DB_USERNAME`/`DB_PASSWORD`; el comportamiento ante su ausencia no tiene prueba automatizada.
- [X] Crear CI mínimo para formato/lint, build y pruebas disponibles (`.github/workflows/ci.yml`; run 47944414686 en verde).

### C. Implementar primer flujo de extremo a extremo

- [X] Documentar en FEAT-CORR-001 una base provisional para campos, corrección/anulación, indicadores y bandeja de avisos, con referencias comparativas. Validación de autoridades y ajuste del comportamiento implementado siguen pendientes.
- [X] Implementar registro de correspondencia recibida/emitida.
- [X] Implementar asociación y lectura autorizada de adjuntos (a un oficio; la vinculación a expediente espera esa entidad).
- [X] Implementar historial de actuaciones y respuesta externa.
- [X] Implementar fecha de seguimiento individual; sin plazo general ni reiterativa automática.
- [X] Probar autorización backend, errores, persistencia e historial con datos ficticios.

**Criterio para declarar el primer flujo listo:** usuarios autorizados pueden registrar, adjuntar, consultar y dar seguimiento; usuarios no autorizados son rechazados; respuestas externas quedan diferenciadas; pruebas automatizadas disponibles pasan.

## 3. Estado por incremento

| Incremento | Alcance | Estado |
|---|---|---|
| 0 | Decisiones de arranque y esqueleto reproducible | Listo (2026-12-07): validado en local y en CI |
| 1 | MOD-01 acceso, permisos iniciales y auditoría | Listo para desarrollo (2026-12-07): criterios del roadmap verificados en local y commit creado; CI pendiente hasta el push; validación de Dirección requerida antes de producción |
| 2 | MOD-02 correspondencia y MOD-03 documentos | Listo para desarrollo con alcance parcial (2026-12-07): criterios del roadmap verificados en local y commit creado; CI pendiente hasta el push. Base provisional documentada el 2026-12-08 para campos, corrección/anulación, indicadores y avisos; falta validación de autoridades y adaptar/probar el comportamiento si se decide implementarla. Sigue pendiente la vinculación a expediente. Carga en producción bloqueada por conservación, respaldos y prueba de restauración aprobados. |
| 3 | MOD-04 trámites estudiantiles y MOD-05 casos especiales | Pendiente |
| 4 | MOD-06 planificación, MOD-07 mesas/cursos, MOD-08 migraciones y MOD-09 cobertura docente | Pendiente |
| 5 | MOD-10 postulantes, MOD-11 POA y MOD-12 memoria institucional | Pendiente |
| 6 | MOD-13 OCR/importación y MOD-14 búsqueda | Pendiente |
| 7 | MOD-15 alertas y MOD-16 reportes/analítica descriptiva | Pendiente |
| 8 | MOD-16 predicción, MOD-17 RPA y MOD-14 asistente | Pendiente |
| 9 | Endurecimiento, aceptación y operación | Pendiente |

El detalle de entregables y criterios de salida está en [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md).

## 4. Decisiones que pueden avanzar en paralelo

- [ ] Verificar requisitos y documentación oficial de exención CUP/PSA.
- [ ] Confirmar el alcance de oferta virtual en Sistemas frente a DEC-F-010.
- [ ] Obtener formularios vigentes para mesa extraordinaria y validar criterio de dos materias.
- [ ] Confirmar los nombres oficiales y fuentes de requisitos base/locales de trámites.
- [ ] Confirmar qué significa “ANSI”; no planificar integración hasta identificarlo.
- [ ] Reunir muestras anonimizadas/autorizadas de informes CPD, currículums de ejemplo ficticios y listas de eventos sin datos reales.
- [ ] Validar datos mínimos de asistentes y el proceso de certificados.

## 5. Registro de trabajo por sesión

Al finalizar una tarea de desarrollo, actualizar este archivo con:

- incremento y tarea afectada;
- archivos o módulos modificados;
- RF/CU cubiertos;
- pruebas y comandos realmente ejecutados con resultado;
- decisiones nuevas o bloqueos;
- estado de salida (`Pendiente`, `En progreso`, `Bloqueado`, `Listo`).

No usar “Listo” para un módulo completo si hay criterios bloqueantes o decisiones críticas sin resolver.

### Sesión 2026-12-07 — Incremento 0: esqueleto técnico

- **Incremento y tarea:** Incremento 0 completo (fase previa de decisiones técnicas + esqueleto). Sin módulos de negocio.
- **RF/RNF cubiertos parcialmente:** RNF-03 (autorización en backend: todo denegado salvo health), RNF-17 (despliegue reproducible y secretos fuera del código). RF-01 no se implementa todavía (Incremento 1).
- **Archivos:** `apps/api/` (Spring Boot 4.2.0, Java 21: `SecurityConfiguration`, puerto `DocumentStorage` sin implementación, `application.properties`, pruebas), `apps/web/` (React 19.3.1, TypeScript 6.0.3, Vite 8.4.1: pantalla con estado de la API, pruebas), `compose.yaml`, `.env.example`, `.gitignore`, `.gitattributes`, `.editorconfig`, `.nvmrc`, `.github/workflows/ci.yml`, `README.md`; documentación: ADR-010 a ADR-013, DEC-T-001/002/004, este tracker y `SDD_INDEX.md`.
- **Validaciones ejecutadas (todas en esta máquina, Windows 11):**
  - `apps/api`: `./mvnw -B verify` con JDK 21.0.7 y Docker 29.4.2 → BUILD SUCCESS; Spotless check OK; 6 pruebas, 0 fallos (5 en `HealthAndSecurityTests` contra PostgreSQL 17.12 en Testcontainers: health `UP`, sin detalles de componentes, readiness 200, `/actuator/env` y `/actuator/beans` no accesibles, cualquier otra ruta denegada; 1 de carga de contexto).
  - `apps/web` con Node 24.23.0 / npm 11.21.3 (portable, para no alterar el Node 22 del sistema): instalación limpia `npm install`; `npm run lint`, `npm run format:check`, `npm run typecheck` sin errores; `npm test` → 4 pruebas, 0 fallos; `npm run build` OK.
  - Node del sistema actualizado de 22.15.1 a 24.22.3 (npm 11.19.1) con `winget install OpenJS.NodeJS.24`; repetido en `apps/web`: `npm ci` sin avisos de motor, lint, formato, typecheck, 4 pruebas y build OK.
  - Recorrido manual: `docker compose up -d --wait` (PostgreSQL saludable) → `./mvnw spring-boot:run` (arranca en ~6 s, Flyway crea su tabla de historial) → `GET /actuator/health` = 200 `{"status":"UP"}`; `GET /api/x` = 403; `GET /actuator/env` = 403 → `npm run dev` y `GET http://localhost:5173/actuator/health` vía proxy = 200 `UP`.
- **Hallazgos:** en esta máquina el puerto 5432 lo ocupa un servicio PostgreSQL 17 instalado localmente (`postgresql-x64-17`, ajeno al proyecto); se usó `POSTGRES_PORT=5433` en el `.env` local (documentado en el README). Flyway avisa "No migrations found": esperado, el Incremento 0 no crea tablas.
- **CI en GitHub:** el primer run (47944285258) falló en el job de la API con `./mvnw: Permission denied` porque `mvnw` se registró sin permiso de ejecución; corregido en `82b166f` (`git update-index --chmod=+x`). El run 47944414686 sobre `82b166f` terminó en verde: job web (npm ci, lint, formato, typecheck, pruebas, build) y job API (`./mvnw -B verify`: Spotless OK, 6 pruebas, 0 fallos, contra PostgreSQL 17.12 en Testcontainers). Ambos jobs parten de un checkout limpio del repositorio.
- **No verificado:** prueba automatizada del arranque sin variables de base de datos; recorrido manual completo desde un clonado nuevo en otra máquina.
- **Decisiones pendientes al cierre de la validación del Incremento 0 (antes de la propuesta siguiente):** DEC-F-011 (matriz de permisos), DEC-T-004 (alta/baja de cuentas, cuentas iniciales, duración de sesión), DEC-T-002 (formatos, límites, retención y respaldo de archivos).
- **Estado de salida:** `Listo` para el Incremento 0 — criterios del roadmap cumplidos: comandos documentados, pruebas automáticas en verde en local y en CI desde checkout limpio, sin secretos en el repositorio. Las decisiones pendientes listadas bloquean el Incremento 1/2, no este.

### Sesión 2026-12-07 — propuestas iniciales de permisos y archivos

- **Decisiones/documentos:** se documentó una matriz fija y revisable con administración general del Director, capacidad operativa amplia de Coordinación y registro/consulta/seguimiento/reportes autorizados para Secretaría/Auxiliar. Se propusieron límites de archivos y sesiones como valores iniciales modificables.
- **Trazabilidad:** DEC-F-011, DEC-T-002, DEC-T-004; [05_USER_ROLES_AND_PERMISSIONS.md](../05_USER_ROLES_AND_PERMISSIONS.md), ADR-011/012 y roadmap.
- **Estado:** propuestas de diseño registradas; validar permisos y cuentas con Dirección, y retención/respaldo con soporte técnico antes de producción. No se modificó ni validó código en esta tarea.

### Sesión 2026-12-07 — Incremento 1: acceso, perfiles fijos y auditoría

- **Incremento y tarea:** Incremento 1 (MOD-01 y capacidades transversales de autorización/auditoría). Sin módulos de negocio, sin editor de permisos.
- **RF/CU/RNF:** RF-01/CU-01 (inicio y cierre de sesión de los tres perfiles), RF-02/CU-02 (alta y desactivación de cuentas por el Director, sin autorregistro), RF-03 (auditoría de accesos y cambios sensibles), RNF-03 (autorización en backend), RNF-04 (BCrypt), RNF-06 (bitácora no modificable), RNF-07 (cambio y evento de auditoría en la misma transacción), RNF-08 (sin secretos en logs ni bitácora).
- **Decisiones aplicadas como base provisional (no definitivas):** DEC-F-011 y DEC-F-012 (matriz fija `MatrizPermisos`, denegación por defecto), DEC-T-004 (Director crea/desactiva cuentas de Coordinación y Secretaría; Director solo por arranque de un solo uso; 30 min de inactividad, 8 h máximo), ADR-011 (sesión en servidor, cookie HttpOnly, CSRF).
- **Implementado:**
  - Migración `V1__cuentas_y_bitacora_auditoria.sql`: tabla `usuarios` (sin borrado: trigger) y `bitacora_auditoria` (triggers que rechazan `UPDATE`, `DELETE` y `TRUNCATE`).
  - API: `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/sesion`, `GET /api/auth/csrf`, `GET/POST /api/cuentas`, `POST /api/cuentas/{id}/desactivacion`. Autorización por URL y por método (`@PreAuthorize`); todo lo no declarado se deniega. Errores JSON con código (`NO_AUTENTICADO`, `SESION_EXPIRADA`, `ACCESO_DENEGADO`, `CSRF_INVALIDO`, `CREDENCIALES_INVALIDAS`, etc.).
  - Filtro de política de sesión: inactividad, duración máxima y cierre si la cuenta se desactiva; nueva sesión en cada inicio (contra fijación); rotación del token CSRF.
  - Auditoría de: inicio de sesión (éxito/fallo), cierre, sesión finalizada (con motivo), acceso denegado, cuenta creada, cuenta desactivada y arranque del Director. En fallos de inicio solo se guarda el usuario si la cuenta existe; nunca contraseñas, hashes ni tokens (el detalle rechaza claves sensibles).
  - Comando `--arranque-director` (sin servidor web, de un solo uso, contraseña por consola sin eco; variable de entorno solo sin consola).
  - Web: pantalla de inicio de sesión, panel con cierre de sesión, administración de cuentas visible solo con `ADMINISTRAR_CUENTAS`, aviso al expirar la sesión; cliente con token CSRF y reintento único si el token rotó. Nueva dependencia de desarrollo: `@testing-library/user-event` 14.6.14.
- **Validaciones ejecutadas (Windows 11, JDK 21.0.7, Node 24.22.3, Docker 29.4.2):**
  - `apps/api`: `./mvnw -B verify` → BUILD SUCCESS; Spotless OK; **60 pruebas, 0 fallos** contra PostgreSQL 17.12 (Testcontainers): `AutenticacionTests` 14, `AdministracionCuentasTests` 16, `PoliticaSesionTests` 9, `BitacoraAuditoriaTests` 9, `SesionHttpRealTests` 2, `ArranqueDirectorTests` 1, `PoliticaContrasenaTests` 3, `HealthAndSecurityTests` 5, `SistemaFicctApiApplicationTests` 1. Incluyen casos positivos y negativos para los tres perfiles, expiración a los 30 min de inactividad y a las 8 h con actividad (reloj simulado), cierre de sesión al desactivar la cuenta, CSRF, cookie `Secure; HttpOnly; SameSite=Strict` sobre HTTP real, rechazo de `UPDATE`/`DELETE`/`TRUNCATE` en la bitácora y de `DELETE` en cuentas.
  - `apps/web`: `npm run lint`, `npm run format:check`, `npm run typecheck` sin errores; `npm test` → **10 pruebas, 0 fallos**; `npm run build` OK.
  - Recorrido manual sobre un PostgreSQL 17 temporal (contenedor eliminado al terminar; la base de desarrollo no se tocó): arranque sin contraseña ni consola → salida 2; contraseña débil → salida 1; creación → salida 0; repetición → salida 1 ("ya existe una cuenta Director"). Luego API + Vite: CSRF 204 → login Director 200 con cookie `Secure; HttpOnly; SameSite=Strict` a través del proxy → alta de Coordinación 201 → login de Coordinación 200 → `GET /api/cuentas` 403 `ACCESO_DENEGADO`. La bitácora registró los 5 eventos; ninguna contraseña apareció en base de datos, bitácora ni logs.
- **No verificado:** ejecución en CI (sin commit ni push, por indicación); interfaz en un navegador real (solo pruebas con jsdom y llamadas HTTP por el proxy); el comando de arranque en una consola interactiva (se probó la vía sin consola).
- **Límites conocidos y pendientes:**
  - Validación de Dirección de la matriz (DEC-F-011) y de cuentas/tiempos de sesión (DEC-T-004) antes de producción.
  - Sin restablecimiento de contraseña por el Director ni cambio de contraseña propia (la recuperación manual por Dirección está propuesta, pero no se pidió implementarla en esta tarea).
  - Sin consulta de la bitácora en la interfaz/API (CU-03); hoy solo se consulta en la base de datos.
  - Sin límite de intentos ni bloqueo temporal ante inicios fallidos (solo se auditan).
  - Sesiones en memoria: se pierden al reiniciar la API y no sirven para varias instancias.
  - En Windows, los acentos del comando de arranque pueden verse mal si la salida se redirige a un archivo.
  - Criterios de CV completo y POA económico: no hay aún operaciones de postulantes ni POA; se aplicarán al implementarlas.
- **Estado de salida:** `En progreso` — implementado y validado en local; falta commit, ejecución en CI y validación de Dirección antes de producción.

### Sesión 2026-12-07 — Incremento 1: arranque local en Windows y diseño de la interfaz

- **Incremento y tarea:** Incremento 1. Diagnóstico del arranque de la API en Windows/PowerShell y rediseño visual de las pantallas existentes (inicio de sesión, panel, administración de cuentas). Sin módulos ni funciones nuevas.
- **Diagnóstico del arranque:** con la configuración de `.env` (PostgreSQL en 5433) `mvnw.cmd spring-boot:run` desde `apps/api` arranca, conecta, aplica `V1` y responde 200 en `/actuator/health`. El fallo se reprodujo con el contenedor de PostgreSQL detenido: `FlywaySqlUnableToConnectToDbException ... Connection to localhost:5433 refused` → `BUILD FAILURE`. Los logs del contenedor muestran que estuvo detenido y que `V1` no se había aplicado antes en la base de desarrollo (ningún arranque previo llegó a conectarse). Durante la sesión el contenedor volvió a recibir una orden de detención externa (no ejecutada por Claude); se levantó con `docker compose up -d --wait` sin borrar datos. Causa: base de datos no iniciada; no es un defecto del código. Java 21.0.7, variables de `.env`, lectura de `../../.env` y puerto 8080 verificados sin problemas.
- **Cambios:**
  - README: sección de solución para `Connection to localhost:<puerto> refused` y comandos de PowerShell para el arranque del Director.
  - Web: nuevo diseño (paleta azul marino/azul, tipografía del sistema, marca solo textual, sin dependencias nuevas); inicio de sesión compacto y centrado con indicador de carga y estado de la API; barra superior con sesión y cierre; administración de cuentas con tabla y formulario lado a lado (apilados y en bloques en móvil); foco visible, enlace "Saltar al contenido", ayudas de campos alineadas con la validación del backend.
  - Web: el estado de la API se vuelve a consultar cada 30 s y al volver a la pestaña; los errores sin cuerpo JSON muestran el código HTTP real; la falta de conexión al pedir el token CSRF ya no se presenta como error genérico; "Cargando cuentas…" en vez de "No hay cuentas" mientras se cargan; ícono vacío para evitar el 404 de `/favicon.ico`.
- **Validaciones ejecutadas:**
  - `apps/api`: `mvnw.cmd -B verify` → BUILD SUCCESS, Spotless OK, **60 pruebas, 0 fallos**.
  - `apps/web`: `npm ci`, `npm run lint`, `npm run format:check`, `npm run typecheck` sin errores; `npm test` → **12 pruebas, 0 fallos** (2 nuevas: código HTTP real ante respuestas sin cuerpo; actualización del indicador de la API); `npm run build` OK.
  - Navegador real (Chrome sin interfaz, con Playwright desde una carpeta temporal, fuera del repositorio) contra un entorno desechable (PostgreSQL temporal, API 8081, Vite en `127.0.0.1:5174`; eliminado al terminar; Director de prueba con contraseña aleatoria no guardada): 20 comprobaciones correctas. Incluyen estado "Disponible", orden de tabulación, credenciales incorrectas, cookie `FICCT_SESION` `HttpOnly; Secure; SameSite=Strict` aceptada en `http://127.0.0.1`, Director crea Coordinación y Secretaría, error de política visible, cierre de sesión, Coordinación y Secretaría sin administración en la interfaz y con 403 en `GET /api/cuentas` (y `POST` de desactivación), Director desactiva Secretaría y esta ya no puede ingresar, y sin desbordamiento horizontal a 1440 px ni a 390 px. En consola solo quedan respuestas esperadas (401 de "sin sesión" al cargar, 401/400/403 de los casos negativos) y la cancelación del primer health check por el doble montaje de React StrictMode en desarrollo.
- **No verificado:** CI (sin commit ni push); arranque del Director en consola interactiva; lector de pantalla real; Safari/Firefox.
- **Pendiente para la persona usuaria:** la base de desarrollo no tiene cuenta Director; se crea una sola vez con el procedimiento del README (la contraseña la elige quien lo ejecuta).
- **Estado de salida:** `En progreso` — sin cambios en los criterios pendientes del Incremento 1.

### Sesión 2026-12-07 — cierre del Incremento 1

- Revalidado antes del commit: `mvnw.cmd -B verify` → 60 pruebas, 0 fallos, BUILD SUCCESS; web: `lint`, `format:check`, `typecheck`, `test` (12 pruebas) y `build` con salida 0.
- Criterios del roadmap: cada acción protegida probada con perfil permitido y no permitido; ninguna cuenta operativa administra permisos; la auditoría conserva cambios críticos y no se puede alterar; errores de sesión/permisos con código y mensaje claros. El criterio de CV completo/POA económico no aplica todavía (no existen esas operaciones; se aplicará al implementarlas).
- `.vscode/tasks.json` (tarea local para el arranque del Director) queda fuera del repositorio: `.vscode/` está en `.gitignore`.
- **Estado de salida:** `Listo` para desarrollo. Pendiente fuera del criterio de salida: CI tras el push y validación de Dirección (DEC-F-011, DEC-T-004) antes de producción.

### Sesión 2026-12-07 — Incremento 2: correspondencia y documentos

- **Alcance (FEAT-CORR-001; RF-05–RF-08, RF-24; CU-06–CU-08):** registro y consulta de oficios recibidos/emitidos; adjuntos vinculados al oficio mediante `DocumentStorage` (`AlmacenamientoLocal`); historial de actuaciones; respuesta externa diferenciada (origen externo, evidencia opcional, relación opcional con el oficio de respuesta); reiterativa registrada como oficio emitido relacionado con el original (`REITERATIVA_DE`) y no enviada; relaciones entre oficios; fecha de seguimiento individual con alerta interna; búsqueda estructurada básica paginada. Migración `V2__correspondencia_y_adjuntos.sql`.
- **Permisos:** `CONSULTAR_CORRESPONDENCIA` y `REGISTRAR_CORRESPONDENCIA` para los tres perfiles, según la fila "Correspondencia y documentos" de la matriz inicial (§3 y §4.1 de `05_USER_ROLES_AND_PERMISSIONS.md`). La API autoriza cada operación (filtro de rutas y `@PreAuthorize`).
- **Archivos (DEC-T-002, valores revisables):** formatos y límites iniciales; validación por contenido (firmas, estructura ZIP de OOXML/ODF, texto para CSV); rechazo de ejecutables, scripts, comprimidos, macros, documentos protegidos y extensiones que no coinciden; 25 MiB por archivo y 100 MiB por oficio; SHA-256; descarga solo por la API, como adjunto, con `no-store` y auditada. **Carga deshabilitada por defecto** (`FICCT_ADJUNTOS_CARGA_HABILITADA=false`); el `.env` local de desarrollo la habilita.
- **Integridad:** correspondencia, historial, adjuntos y relaciones no se borran; historial, adjuntos y relaciones son de solo inserción y los metadatos del oficio no se modifican (disparadores en PostgreSQL). Cada operación queda en la auditoría del Incremento 1.
- **Bloqueado o no implementado por decisiones pendientes:** edición/anulación de metadatos (reglas de corrección); vocabulario de estados (DEC-F-015, DEC-F-022, DEC-T-005), por lo que solo se derivan hechos (respuesta registrada, seguimiento alcanzado); campos obligatorios por tipo (solo `tipo` es obligatorio); destinatarios de alertas (la alerta es visible para quien consulta, sin notificaciones); vinculación a expediente (la entidad aún no existe); clasificación de documentos sensibles; carga en producción mientras falten retención, respaldos y prueba de restauración. No hay correlativos oficiales ni plazos generales.
- **Corrección durante la sesión:** la ruta de almacenamiento se recibía como `Path` y Spring rechazaba el valor por defecto relativo (`../../storage/documentos`), lo que impedía iniciar el contexto fuera de las pruebas que fijan otra ruta. Se recibe como texto y se convierte con `Path.of`. También se corrigió un carácter de control en el README (`appspi` en la sección de PowerShell).
- **Validaciones ejecutadas:** `mvnw -B verify` → 119 pruebas, 0 fallos, 0 errores (Spotless incluido); 59 nuevas: `ValidadorContenidoTests` (30), `CorrespondenciaTests` (18), `AdjuntosTests` (10) y `AdjuntosDeshabilitadosTests` (1). Cubren permisos, persistencia, adjuntos, errores y relaciones. Web: `lint`, `format:check`, `typecheck`, `test` (23 pruebas, 11 nuevas) y `build` con salida 0.
- **Navegador (Chrome, entorno local con datos ficticios `[PRUEBA]`):** a 1440 px, registro con seguimiento vencido y alerta visible; PDF adjuntado y descargado (200, `attachment`, `no-store`); archivo falso rechazado con 415; actuación; reiterativa relacionada; respuesta externa que retira la alerta; búsqueda por texto. A 1440 y 390 px, sin desbordamiento horizontal. La migración V2 se aplicó a la base de desarrollo al reiniciar la API.
- **No verificado:** CI (pendiente del push); respaldo y restauración del directorio de documentos; lector de pantalla real; Safari/Firefox; archivos reales de la institución.
- **Estado de salida:** `Listo` para desarrollo con alcance parcial. Antes de producción: decisiones bloqueantes listadas arriba, validación de la matriz (DEC-F-011) y política de archivos (DEC-T-002).

### Sesión 2026-12-08 — base provisional para correspondencia

- **Alcance documental:** se registró en DEC-F-015 y FEAT-CORR-001 una propuesta para campos mínimos por dirección del oficio, fecha de registro automática, número/adjunto opcionales, corrección trazable, anulación sin borrado ordinario, actuaciones con indicadores derivados y bandeja de avisos para usuarios autorizados.
- **Conservación/recuperación:** DEC-T-002 distingue calendario de conservación documental de retención de respaldos y documenta inventario, aprobación institucional, responsable técnico, objetivos de recuperación y restauraciones verificables. Los valores técnicos existentes permanecen provisionales.
- **Referencias:** ISO 15489, NARA y NIST como orientación comparativa; referencias bolivianas se deben comprobar en fuente oficial y validar su alcance jurídico para UAGRM. No se presenta ninguna como aprobación o mandato institucional.
- **Estado:** el usuario autorizó usar las propuestas para guiar desarrollo, sujetas a cambios según indiquen las autoridades. No se modificó código ni se validó normativa institucional; no habilitar cargas en producción ni purgar documentos sin aprobación aplicable.

### Sesión 2026-12-08 — implementación de la base provisional (Incremento 2)

- **Alcance (FEAT-CORR-001 §Estado de implementación; DEC-F-015 y DEC-T-002 como propuestas; RF-05–RF-08, RF-24; CU-06–CU-08):** campos mínimos por dirección (recibido: tipo, asunto, fecha de recepción, origen/remitente; emitido y reiterativa: tipo, asunto, fecha de emisión, destino) exigidos solo en registros nuevos; fecha de registro automática separada de las fechas del documento; número oficial y adjunto opcionales, sin correlativos; corrección con historial (valor anterior/nuevo, motivo, actor, fecha); anulación que conserva registro y evidencia; indicadores derivados sin estados manuales; bandeja compartida que identifica al responsable si existe y filtro "asignados a mí". Sin correos ni comunicaciones externas.
- **Migración:** `V3__correspondencia_correccion_anulacion_responsable.sql`, no destructiva. Los registros anteriores siguen consultables aunque no cumplan los campos mínimos (indicador `camposMinimosFaltantes`). La base de desarrollo la aplicará en el próximo arranque de la API.
- **Permisos (sin inventar):** `CORREGIR_CORRESPONDENCIA` para los tres perfiles, por la fila "Correspondencia y documentos — modificar" de la matriz inicial (§3 de `05_USER_ROLES_AND_PERMISSIONS.md`). `ANULAR_CORRESPONDENCIA` existe pero **no se asigna a ningún perfil**: la matriz no autoriza explícitamente anular, así que la operación queda denegada (403) hasta validación de Dirección/Secretaría.
- **Integridad:** disparadores en PostgreSQL: los metadatos solo cambian dentro de una corrección o anulación registrada; la anulación no se revierte; el historial de correcciones es de solo inserción; nada se borra.
- **Validaciones ejecutadas:** API `mvnw -B -q verify` → 138 pruebas, 0 fallos, 0 errores (Spotless incluido). Nuevas: `CorrespondenciaBaseProvisionalTests` (18) y `MigracionV3Tests` (1, V2→V3 con datos previos); pruebas existentes adaptadas a los campos mínimos. Web: `lint`, `format:check`, `typecheck`, `test` (29 pruebas, 6 nuevas) y `build` con salida 0.
- **No verificado:** CI (sin commit ni push); prueba manual en navegador de esta versión; lector de pantalla real.
- **Bloqueos pendientes:** permiso de anulación; operación y responsable de asignar oficios; excepciones a los campos mínimos; actuaciones que cierran el seguimiento; destinatarios por rol; aprobación de conservación documental, respaldos y prueba de restauración (DEC-T-002); vinculación a expediente; validación de la matriz (DEC-F-011).
- **Estado de salida:** `Listo en desarrollo` con alcance parcial. **No apto para producción**: faltan permisos aprobados, la política de archivos y la validación institucional de la base provisional. Incremento 2 no queda cerrado.

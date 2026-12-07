# Estado y Backlog de Implementación

**Última actualización:** 2026-12-07  
**Estado global:** Incremento 0 (esqueleto técnico) listo: validado en local y en CI; sin funciones de negocio.  
**Plan:** [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)  
**Catálogo funcional:** [MODULE_CATALOG.md](../MODULE_CATALOG.md)  
**Fuente de requisitos:** [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](../ESPECIFICACION_CONSOLIDADA_SISTEMA.md)

Las casillas `[X]` en la sección documental significan que existe el documento; no significan aprobación final. Las fases de software solo avanzan cuando pasan sus criterios de salida.

## 1. Estado actual

- El repositorio contiene `apps/api` (Spring Boot), `apps/web` (React/Vite), `docs/` y la configuración raíz (`compose.yaml`, `.env.example`, CI). Versiones y comandos en el [README](../../README.md).
- Git inicializado (rama `main`) el 2026-12-07 con los documentos preservados. Repositorio remoto **privado**: `https://github.com/Coredel-A/SistemaFicct2.0`.
- Stack (ADR-010), mecanismo de autenticación (ADR-011), enfoque de almacenamiento (ADR-012) y estructura/CI (ADR-013) aprobados el 2026-12-07.
- La división funcional propuesta comprende 17 módulos y está trazada a RF-01–RF-33 y CU-01–CU-34.
- Hay estados iniciales simples propuestos; sus nombres y permisos finales deben validarse por proceso.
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

- [ ] Completar ficha FEAT-CORR-001 con campos obligatorios, permisos, datos de archivo y destinatarios de alertas.
- [ ] Implementar registro de correspondencia recibida/emitida.
- [ ] Implementar asociación y lectura autorizada de adjuntos.
- [ ] Implementar historial de actuaciones y respuesta externa.
- [ ] Implementar fecha de seguimiento individual; sin plazo general ni reiterativa automática.
- [ ] Probar autorización backend, errores, persistencia e historial con datos ficticios.

**Criterio para declarar el primer flujo listo:** usuarios autorizados pueden registrar, adjuntar, consultar y dar seguimiento; usuarios no autorizados son rechazados; respuestas externas quedan diferenciadas; pruebas automatizadas disponibles pasan.

## 3. Estado por incremento

| Incremento | Alcance | Estado |
|---|---|---|
| 0 | Decisiones de arranque y esqueleto reproducible | Listo (2026-12-07): validado en local y en CI |
| 1 | MOD-01 acceso, permisos iniciales y auditoría | Pendiente |
| 2 | MOD-02 correspondencia y MOD-03 documentos | Pendiente |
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

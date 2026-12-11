# SistemaFicct 2.0

Sistema web interno de apoyo a la gestión administrativa, documental y académica de la Dirección de Carrera de Ingeniería en Sistemas (FICCT-UAGRM).

**Estado:** Incremento 1 (acceso, perfiles fijos y auditoría) en desarrollo sobre el esqueleto del Incremento 0. Hay inicio/cierre de sesión, administración de cuentas por el Director y bitácora de auditoría; todavía no hay módulos de negocio. La matriz de permisos y los tiempos de sesión son **valores iniciales revisables** (DEC-F-011, DEC-T-004), pendientes de validación de Dirección antes de producción. La documentación funcional y técnica está en [docs/](docs/SDD_INDEX.md); empezar por [docs/SDD_INDEX.md](docs/SDD_INDEX.md).

## Estructura

| Ruta | Contenido |
|---|---|
| `apps/api` | API central: Spring Boot, Java 21, Maven, PostgreSQL, Flyway |
| `apps/web` | Cliente web: React, TypeScript, Vite |
| `docs/` | Especificación, decisiones, roadmap y prácticas (SDD) |
| `compose.yaml` | PostgreSQL para desarrollo local (no es configuración de producción) |
| `.github/workflows/ci.yml` | CI: lint, formato, tipos, pruebas y build de ambas aplicaciones |

El servicio Python (OCR y servicios especializados) se incorpora en el Incremento 6 (ADR-010).

## Versiones (ADR-010)

| Herramienta | Versión |
|---|---|
| Java (JDK) | 21 LTS |
| Spring Boot | 4.2.0 |
| Maven | 3.10.2 (vía wrapper `mvnw`, no requiere instalación) |
| Node.js | 24 LTS (`.nvmrc`); validado con 24.22.3 y 24.23.0 |
| npm | el incluido con Node 24 (validado con 11.19.1 y 11.21.3) |
| React | 19.3.1 |
| TypeScript | 6.0.3 |
| Vite | 8.4.1 |
| Vitest | 5.1.2 |
| PostgreSQL | 17 (imagen Docker `postgres:17`) |
| Docker | Docker Desktop o Docker Engine con Compose v2 |

Las versiones exactas de dependencias están fijadas en `apps/api/pom.xml` y `apps/web/package.json`/`package-lock.json`.

## Requisitos previos

- JDK 21.
- Node.js 24 LTS. El frontend declara `"engines": { "node": ">=24 <25" }`.
- Docker en ejecución: lo usan PostgreSQL de desarrollo y las pruebas de la API (Testcontainers).

## Primer arranque

```bash
# 1. Configuración local (no se versiona). Revisar y cambiar la contraseña de ejemplo.
cp .env.example .env

# 2. Base de datos de desarrollo
docker compose up -d --wait

# 3. API central  →  http://localhost:8080/actuator/health
cd apps/api
./mvnw spring-boot:run          # en Windows (cmd/PowerShell): mvnw.cmd spring-boot:run

# 4. Cliente web (otra terminal)  →  http://localhost:5173
cd apps/web
npm ci
npm run dev
```

La API lee `../../.env` (la raíz del repositorio) cuando se ejecuta desde `apps/api`; también acepta las mismas variables como variables de entorno del sistema. Sin `DB_URL`, `DB_USERNAME` y `DB_PASSWORD` no arranca. En desarrollo, Vite reenvía `/api` y `/actuator` a `http://localhost:8080` (cambiar con `VITE_DEV_API_TARGET`).

**Si el puerto 5432 está ocupado o reservado** (frecuente en Windows o con un PostgreSQL ya instalado): en `.env` cambiar `POSTGRES_PORT` (por ejemplo, `5433`) y el puerto de `DB_URL` al mismo valor.

**Si la API no arranca con `Connection to localhost:5433 refused`** (o el puerto que tenga `DB_URL`), la base de datos no está en ejecución: comprobar con `docker compose ps` y levantarla con `docker compose up -d --wait` (no borra datos). El contenedor tiene `restart: unless-stopped`, pero si se detiene a mano (Docker Desktop o `docker stop`) no vuelve a arrancar solo. También hace falta que Docker Desktop esté abierto.

Detener la base de datos: `docker compose stop` (conserva datos) o `docker compose down -v` (borra el volumen de desarrollo).

## Primera cuenta Director (procedimiento de arranque)

No hay cuentas ni contraseñas predeterminadas. La primera cuenta Director se crea una sola vez con un comando que **no inicia el servidor web**; si ya existe una cuenta Director, el comando se niega. Las demás cuentas (Coordinación y Secretaría/Auxiliar) las crea el Director desde la aplicación.

```bash
# Con la base de datos en marcha, desde apps/api:
./mvnw -q package -DskipTests
java -jar target/api-0.0.1-SNAPSHOT.jar --arranque-director \
  --ficct.arranque-director.usuario=director \
  --ficct.arranque-director.nombre-completo="Nombre y apellido"
```

En Windows (PowerShell), desde `appspi`:

```powershell
.\mvnw.cmd -q package -DskipTests
java -jar targetpi-0.0.1-SNAPSHOT.jar --arranque-director --ficct.arranque-director.usuario=director --ficct.arranque-director.nombre-completo="Nombre y apellido"
```

El comando pide la contraseña dos veces sin mostrarla (mínimo 12 caracteres, sin incluir el nombre de usuario). Ejecútelo en una terminal interactiva. Solo si no hay consola disponible (por ejemplo, en un contenedor) acepta la variable `FICCT_ARRANQUE_DIRECTOR_CONTRASENA`, que debe eliminarse inmediatamente después. La contraseña no se escribe en logs ni en la bitácora; el arranque queda auditado como `ARRANQUE_DIRECTOR`.

Códigos de salida: `0` cuenta creada; `1` rechazada (ya existe un Director o la contraseña no cumple la política); `2` faltan datos o no hay forma de leer la contraseña.

## Seguridad y sesiones (ADR-011)

| Aspecto | Valor inicial (revisable) | Configuración |
|---|---|---|
| Inactividad máxima | 30 minutos | `FICCT_SESION_INACTIVIDAD` |
| Duración máxima de una sesión | 8 horas | `FICCT_SESION_DURACION_MAXIMA` |
| Cookie de sesión | `FICCT_SESION`, `HttpOnly`, `Secure`, `SameSite=Strict` | `SESSION_COOKIE_SECURE` (por defecto `true`) |
| CSRF | Cookie `XSRF-TOKEN` + cabecera `X-XSRF-TOKEN` | — |
| Contraseñas | BCrypt (coste 12) con prefijo `{bcrypt}`; mínimo 12 caracteres | `FICCT_CONTRASENA_COSTE_BCRYPT`, `FICCT_CONTRASENA_LONGITUD_MINIMA` |
| Permisos por perfil | Matriz fija en `apps/api/.../seguridad/MatrizPermisos.java` | Cambio de código revisado (sin editor dinámico) |

Los navegadores aceptan cookies `Secure` en `http://localhost`. Las sesiones se guardan en memoria del servidor: al reiniciar la API todas las personas deben volver a iniciar sesión.

## Correspondencia y documentos adjuntos (Incremento 2)

Sección **Correspondencia** del cliente web y API `/api/correspondencia` (FEAT-CORR-001): registro y consulta de oficios recibidos y emitidos, historial de actuaciones, respuesta externa, reiterativa relacionada con el original, relaciones entre oficios, fecha de seguimiento individual con alerta interna (sin envíos) y búsqueda por texto, tipo, fechas de registro, seguimiento vencido o falta de respuesta.

Adjuntos (DEC-T-002, propuesta revisable):

| Aspecto | Valor inicial (revisable) | Configuración |
|---|---|---|
| Carga de documentos | **Deshabilitada por defecto.** No habilitar en producción hasta aprobar retención y respaldos | `FICCT_ADJUNTOS_CARGA_HABILITADA` (`.env.example` la activa solo para desarrollo) |
| Formatos | PDF, DOCX, ODT, XLSX, ODS, CSV, JPG/JPEG, PNG, TIF/TIFF; se valida el contenido real, no solo la extensión | Código (`documentos/FormatoDocumento.java`) |
| Rechazos | Ejecutables, scripts, comprimidos, documentos con macros o protegidos con contraseña, extensión que no coincide | — |
| Tamaño | 25 MiB por archivo; 100 MiB por oficio | `FICCT_ADJUNTOS_TAMANO_MAXIMO`, `FICCT_ADJUNTOS_TOTAL_MAXIMO_POR_REGISTRO` (el límite multipart de Spring es 26 MB: si se sube el máximo, ajustar también `spring.servlet.multipart.*`) |
| Almacenamiento | Directorio local fuera de la base de datos, con nombre interno aleatorio; la base guarda metadatos y SHA-256 | `FICCT_ALMACENAMIENTO_DIRECTORIO` (por defecto `storage/documentos` en la raíz, ignorado por Git) |
| Descarga | Solo por la API, con sesión y permiso; siempre como archivo adjunto, auditada | — |
| Zona horaria para "hoy" (alertas) | `America/La_Paz` | `FICCT_ZONA_HORARIA` |

Nada se borra: los oficios, su historial, adjuntos y relaciones son de solo inserción (la base de datos lo impone). Los metadatos solo cambian mediante una corrección registrada (valor anterior y nuevo, motivo, actor y fecha). La anulación conserva el registro y no se revierte; en desarrollo ningún perfil tiene permiso para anular. Los respaldos del directorio de documentos y de la base no están automatizados en este repositorio.

## Solicitudes estudiantiles y casos especiales (Incremento 3, primer recorrido)

Sección **Solicitudes** del cliente web y API `/api/solicitudes`, `/api/tramites` y `/api/casos-especiales` ([FEAT-SOL-001](docs/modules/FEAT_SOL_001_SOLICITUDES_Y_CASOS_ESPECIALES.md)): registro interno de solicitudes (sin cuentas de estudiantes), catálogo versionado de requisitos, historial de observaciones y actuaciones, documentos (misma política de adjuntos que la correspondencia), derivaciones y respuestas externas diferenciadas, límite provisional de materias con historial (solo casos especiales) y comparación por PPA y cupos de referencia sin decisión automática. Migración `V4__solicitudes_y_casos_especiales.sql` (solo añade tablas). Todo es de solo inserción. No hay estados, decisiones, plazos ni corrección de solicitudes: dependen de decisiones pendientes listadas en la ficha.

## Malla curricular versionada (Incremento 4, etapa MOD-08)

Sección **Malla curricular** del cliente web y API `/api/mallas` ([FEAT-ACAD-001](docs/modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md)). Permite registrar versiones completas de la malla de una carrera: fuente, vigencia declarada, materias por semestre, electivas y prerrequisitos según la fuente. También muestra una vista por semestre con flechas, leyenda y una tabla accesible de prerrequisitos. Los tres perfiles consultan; solo el Director registra. Las versiones son inmutables: un cambio se registra como versión nueva, que puede partir de otra sin modificarla. No se carga ninguna malla oficial, y el sistema no interpreta ni aplica las flechas ni las reglas de electivas. Migración `V5__malla_curricular.sql` (solo añade tablas).

## Validaciones

Las mismas que ejecuta la CI:

```bash
# API: formato (Spotless), compilación y pruebas (requiere Docker)
cd apps/api
./mvnw verify
./mvnw spotless:apply           # corrige el formato

# Web
cd apps/web
npm ci
npm run lint
npm run format:check            # npm run format corrige
npm run typecheck
npm test
npm run build
```

## Reglas del repositorio

- No versionar `.env`, credenciales ni datos reales de estudiantes, docentes o currículums (ni en fixtures, pruebas o logs).
- El esquema de base de datos solo cambia con migraciones de Flyway en `apps/api/src/main/resources/db/migration`.
- La autorización se verifica en la API; el cliente web no es control de acceso.
- Antes de implementar una función, seguir [CLAUDE.md](CLAUDE.md) y [docs/SDD_INDEX.md](docs/SDD_INDEX.md).

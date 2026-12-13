# NAVIGATION_AND_LAYOUT.md
# Estructura de navegación y disposición general

La identidad visual, los componentes y los patrones están en [FRONTEND_UI_UX_STANDARDS.md](./FRONTEND_UI_UX_STANDARDS.md).

## 1. Disposición general

```text
┌──────────────────────────────────────────────────────────────┐
│ BARRA SUPERIOR: carrera · estado de la API · sesión          │
├──────────────┬───────────────────────────────────────────────┤
│              │  Título de la pantalla       Acción principal │
│ BARRA        ├───────────────────────────────────────────────┤
│ LATERAL      │                                               │
│ (según los   │  Contenido según el patrón de la pantalla     │
│ permisos)    │                                               │
└──────────────┴───────────────────────────────────────────────┘
```

---

## 2. Barra lateral de secciones

**Vigente desde el 2026-12-11, por instrucción del usuario.** Sustituye a la navegación horizontal superior y a la propuesta anterior de esta sección, que incluía módulos inexistentes y roles no confirmados. Se implementa en `apps/web/src/componentes/Panel.tsx`.

- Está a la izquierda, mide 15rem y permanece visible al desplazarse. La barra superior conserva la identificación de la carrera, el estado de la API y la sesión.
- Muestra solo las secciones permitidas por la sesión; un grupo sin secciones no aparece. La API vuelve a autorizar cada operación.
- En pantallas de hasta 60rem se oculta y se abre con el botón «Menú».
- No se imprime.

| Grupo | Secciones |
|---|---|
| (sin título) | Inicio |
| Seguimiento | Tablero, Alertas, Reportes |
| Gestión administrativa | Correspondencia, Solicitudes |
| Planificación académica | Malla curricular, Oferta académica, Mesas y cursos |
| Personal docente | Docentes, Cobertura docente, Postulantes |
| Administración | Cuentas |

Una sección nueva se agrega al grupo que le corresponde al implementarse su módulo. Los permisos de cada perfil están en [05_USER_ROLES_AND_PERMISSIONS.md](../05_USER_ROLES_AND_PERMISSIONS.md).

---

## 3. Barra superior

**Actual:** identificación de la carrera, estado de la API, nombre y perfil de la persona, y cierre de sesión.

**Ruta de la pantalla (vigente desde el 2026-12-11, ADR-014):** cada pantalla de un registro o formulario muestra sobre su título la ruta «Sección › Registro» (`EncabezadoPagina`), que sustituye a los botones «Volver» dispersos. El enlace a la sección devuelve la lista con los filtros y la página que tenía.

**Alertas (Incremento 7):** las pendientes se cuentan en Inicio y se atienden en su sección; la barra superior no las muestra. Los criterios de prioridad siguen pendientes.

### 3.1. Direcciones

| Sección | Direcciones |
|---|---|
| Inicio | `/` |
| Correspondencia | `/correspondencia` (filtros y página en la dirección), `/nuevo`, `/:id`, `/:id/reiterativa`; texto de los documentos: `/textos` (`?estado=`, página), `/textos/:id` |
| Solicitudes | `/solicitudes` (temporadas), `/temporadas/:id` (filtros, `?orden=` y página en la dirección), `/temporadas/:id/recibir`, `/todas`, `/requisitos`, `/:id` |
| Malla curricular | `/malla`, `/nueva`, `/borradores/:id`, `/:id` |
| Oferta académica | `/oferta`, `/referencia`, `/nueva?base=`, `/:id` |
| Mesas y cursos | `/mesas` (examinadora), `/extraordinaria`, `/verano`, `…/nueva`, `/registro/:id?version=`, `/registro/:id/version-nueva?desde=`, `/registro/:id/imprimir`, `/cartas` |
| Docentes | `/docentes`, `/nuevo`, `/:id` |
| Cobertura docente | `/cobertura` (`?estado=`), `/nueva`, `/:id` |
| Postulantes | `/postulantes`, `/nueva`, `/:id`, `/:id/postulaciones/:pid` |
| Tablero | `/tablero` (filtros en la dirección) |
| Alertas | `/alertas` (`?estado=`, `?regla=`) |
| Reportes | `/reportes/:area` (filtros en la dirección) |
| Cuentas | `/cuentas` |

Una dirección de una sección sin permiso muestra «Esta página no está disponible»; la API rechaza igualmente la operación. Al cambiar de pantalla el foco pasa al título. Salir de un formulario con cambios sin registrar, por la barra lateral, la ruta, «atrás» o al cerrar la pestaña, pide confirmación.

---

## 4. Situaciones especiales

| Situación | Comportamiento |
|---|---|
| Sesión terminada (401) | Vuelve al inicio de sesión e indica el motivo |
| Sin permiso (403) | Muestra el mensaje de la API sin cerrar la sesión; las secciones no permitidas no aparecen |
| Registro inexistente (404) | Mensaje de la API y forma de volver |
| API no disponible | Lo indica la barra superior; las operaciones muestran el error real |

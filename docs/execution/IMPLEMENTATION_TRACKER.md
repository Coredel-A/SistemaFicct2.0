# Estado y Backlog de Implementación

**Última actualización:** 2026-12-13
**Estado global:** Incrementos 0 y 1 listos para desarrollo. Incremento 2 (correspondencia y documentos) listo para desarrollo con alcance parcial: base validada en local y con commit; la base provisional del 2026-12-08 (campos mínimos, corrección, anulación, bandeja) está implementada y validada en local, sin commit. **No apto para producción.** CI pendiente hasta el push. Incremento 3 (solicitudes y casos especiales): reanudado e implementado el 2026-12-12 con lo resuelto en las entrevistas; listo para desarrollo con cinco reglas provisionales; cambios de esta etapa sin commit; **no apto para producción**. **Incremento 4** (planificación académica) **listo para desarrollo el 2026-12-11**; no apto para producción hasta la primera prueba de restauración en el servidor real. Existe una base operativa provisional para orientar cambios futuros; la validación institucional y la política de conservación/respaldos antes de producción siguen pendientes.
**Plan:** [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)  
**Catálogo funcional:** [MODULE_CATALOG.md](../MODULE_CATALOG.md)  
**Fuente de requisitos:** [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](../ESPECIFICACION_CONSOLIDADA_SISTEMA.md)

Las casillas `[X]` en la sección documental significan que existe el documento; no significan aprobación final. Las fases de software solo avanzan cuando pasan sus criterios de salida.

## 1. Estado actual

- El repositorio contiene `apps/api` (Spring Boot), `apps/web` (React/Vite), `docs/` y la configuración raíz (`compose.yaml`, `.env.example`, CI). Versiones y comandos en el [README](../../README.md).
- Git inicializado (rama `main`) el 2026-12-07 con los documentos preservados. Repositorio remoto **privado**: `https://github.com/Coredel-A/SistemaFicct2.0`.
- Stack (ADR-010), mecanismo de autenticación (ADR-011), enfoque de almacenamiento (ADR-012) y estructura/CI (ADR-013) aprobados el 2026-12-07.
- La división funcional propuesta comprende 16 módulos en alcance y el identificador MOD-17 retirado; se traza a RF-01–RF-33 y CU-01–CU-34, conservando los IDs retirados para trazabilidad.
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
| 3 | MOD-04 trámites estudiantiles y MOD-05 casos especiales | **Listo para desarrollo con reglas provisionales (2026-12-12):** temporadas de recepción, varios documentos con lectura OCR, lista por PPA, requisitos verificados, estados, resultado, seguimiento, corrección, anulación y límite de materias ([FEAT-SOL-001](../modules/FEAT_SOL_001_SOLICITUDES_Y_CASOS_ESPECIALES.md)). Faltan confirmar las cinco reglas provisionales y las listas de requisitos. **No apto para producción.** |
| 4 | MOD-08 malla curricular, MOD-09 directorio/cobertura docente, MOD-06 oferta por periodo y MOD-07 mesas/cursos | **Listo para desarrollo (2026-12-11):** decisiones de la Dirección (§Validación del Incremento 4) y definiciones delegadas por el usuario implementadas (V12 y V13), con las validaciones de API y web en verde ([FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md), §Cierre del Incremento 4). Fuera de alcance, sin bloquearlo: oferta virtual (DEC-F-010) y directorio central de estudiantes (tras el Incremento 3). Carga de documentos en producción condicionada a la primera prueba de restauración en el servidor real ([RESPALDOS_Y_RESTAURACION](../operations/RESPALDOS_Y_RESTAURACION.md)). **No apto para producción hasta ese paso operativo.** |
| 5 | MOD-10 postulantes, MOD-11 POA y MOD-12 memoria institucional | **Listo para desarrollo (2026-12-11):** definiciones del usuario (DECISION_REGISTER, §Validación del Incremento 5) implementadas con V14–V16 y validaciones de API y web en verde ([FEAT-POST-001](../modules/FEAT_POST_001_CONVOCATORIAS_Y_POSTULANTES.md), [FEAT-INST-001](../modules/FEAT_INST_001_POA_Y_MEMORIA_INSTITUCIONAL.md)). Pendientes que no lo bloquean: formulario público de asistencia (QR; sin cuentas externas en el alcance actual), retención de CV y catálogos oficiales de modalidad y tipo de evento. **No apto para producción hasta la primera prueba de restauración.** |
| 6 | MOD-13 OCR/importación y MOD-14 búsqueda | **En progreso (2026-12-11):** primer recorrido validado en local para adjuntos de correspondencia (procesar una copia, revisar, validar y buscar; V17 y servicio `apps/ocr`) ([FEAT-DOC-001](../modules/FEAT_DOC_001_OCR_Y_BUSQUEDA_DOCUMENTAL.md)). Sin commit. **Bloqueado:** importador del CPD (RF-28, CU-27), sin muestras autorizadas. Parcial: RF-27 (solo texto validado de correspondencia). Pendiente: cola durable, autenticación entre servicios y validación de permisos. **No apto para producción.** |
| 7 | MOD-15 alertas operativas/predictivas y MOD-16 reportes, dashboard y analítica | Plan actualizado el 2026-12-13 por DEC-F-025: incluye dashboard agregado y alertas predictivas consultivas sujetas a calidad/evaluación de datos. RPA y asistente quedan fuera del alcance. **En progreso (2026-12-13):** alertas operativas, reportes con CSV y tablero implementados y validados en local ([FEAT-ANA-001](../modules/FEAT_ANA_001_ALERTAS_REPORTES_Y_TABLERO.md)). **Predicciones bloqueadas** por DEC-T-006: no hay matrícula ni historial ([evaluación](../ai/EVALUACION_DATOS_PREDICCION.md)). Permisos y una regla de alerta por validar; no apto para producción. |
| 8 | Endurecimiento, aceptación y operación | Pendiente |

El detalle de entregables y criterios de salida está en [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md).

## 4. Decisiones que pueden avanzar en paralelo

- [ ] Verificar requisitos y documentación oficial de exención CUP/PSA.
- [ ] Confirmar el alcance de oferta virtual en Sistemas frente a DEC-F-010.
- [ ] Obtener formularios vigentes para mesa extraordinaria y validar criterio de dos materias.
- [ ] Validar para MOD-07 el cronograma de mesas, formato/canal oficial de publicación, observaciones de elegibilidad, significado de docentes publicados y reglas para corregir/reemplazar comunicados.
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
- resultado de CA-16 si cambió la interfaz;
- estado de salida (`Pendiente`, `En progreso`, `Bloqueado`, `Listo`). **Incremento 6** (OCR y búsqueda documental) **en progreso** desde el 2026-12-11: primer recorrido validado en local, sin commit; importador del CPD bloqueado; no apto para producción.

No usar “Listo” para un módulo completo si hay criterios bloqueantes o decisiones críticas sin resolver.

### Sesión 2026-12-13 — datos de demostración y copias de seguridad (desarrollo)

- **Alcance:** datos inventados para todos los módulos implementados y un programa para restaurarlos o respaldar el estado actual. No cambia requisitos, permisos, migraciones ni el comportamiento del sistema.
- **Archivos:** `datos-prueba/datos.mjs`, `datos-prueba/README.md`, `datos-prueba/demo/` (base y documentos), `README.md`, `.gitignore` (`respaldos/`) y `.gitattributes` (los documentos no se convierten).
- **Datos personales:** nombres comparados con la base de desarrollo anterior, sin coincidencias; correos `.example`; la copia no guarda contraseñas. Los respaldos propios quedan fuera de Git.
- **Comprobado:** restaurar, respaldar y volver a una base guardada; ingreso con las cuatro cuentas activas; 23 pantallas como Director a 1366 px; 16 adjuntos de correspondencia con su huella correcta y 68 actas descargables.
- **No verificado:** las pantallas con estos datos en celular ni en otro equipo; CI (sin commit).
- **Límites:** herramienta de desarrollo. No es la política institucional de respaldos, que sigue pendiente (DEC-T-002).

### Sesión 2026-12-13 — Incremento 7: alertas, reportes y tablero

- **RF/CU:** RF-08, RF-29 y RF-33; CU-07, CU-28 y CU-30. RF-30 y CU-29 **bloqueados**: solo se informa el motivo.
- **API:** paquetes `alertas` y `reportes`, cinco permisos, dos acciones de auditoría y V23 (solo añade `alerta_atencion`). Tres reglas: seguimiento vencido, solicitudes sin resultado con la recepción cerrada (por confirmar) y capacidad por encima del límite de aviso. Seis reportes agregados con periodo, fuente y último registro, y su CSV.
- **Web:** grupo «Seguimiento» con Tablero, Alertas y Reportes, e indicador de alertas en Inicio.
- **Predicciones:** la evaluación encontró un solo periodo de oferta, ninguna capacidad registrada en la base local y ninguna matrícula. No se eligió algoritmo, variable ni umbral, y no se emite ninguna estimación.
- **Pruebas:**
  - API: `./mvnw spotless:check test`, 363 pruebas en verde. Nuevas: `AlertasTests`, `ReportesTests`, `ReportesSinDatosTests` y `ReporteCsvTests`.
  - Web: `format:check`, `typecheck`, `lint`, `build` y `npx vitest run --maxWorkers=2` (154 pruebas), en verde. Nuevas: `ReportesYAlertas.test.tsx`.
  - CA-16 en Chrome sin interfaz, con datos ficticios y en un entorno desechable: los tres perfiles a 1366 px; Director también a 820 y 420 px. Cubre los estados de carga, error con reintento, vacío y datos incompletos, los filtros, la descarga del CSV y la atención de una alerta.
- **Fallo corregido durante la revisión visual:** sin ningún POA registrado, su reporte respondía 500. Quedó cubierto por `ReportesSinDatosTests`.
- **No verificado:** CI (sin commit ni push), lector de pantalla y rendimiento con volumen representativo (RNF-14).
- **Por validar con Dirección:** regla de solicitudes sin resultado, permisos de atención y exportación, métricas y formato de los reportes, fuente de matrícula para DEC-T-006. Además, la tabla de roles §3 niega el POA a Secretaría y el registro de decisiones se lo permite sin montos; se aplicó el registro.
- **Estado de salida:** En progreso.

### Sesión 2026-12-13 — actualización de alcance para Incremento 7

- **Instrucción del usuario:** mantener el trabajo de alertas/reportes de Incremento 7, incorporar analítica y alertas predictivas en ese incremento, y añadir un dashboard con contenido inicial propuesto por el proyecto. Retirar RPA, asistente de consulta y voz del alcance completo.
- **Documentación:** DEC-F-025 registra el cambio. El dashboard propuesto agrega correspondencia/seguimientos, trámites por tipo/situación, oferta y capacidad planificada, avance POA, eventos y alertas pendientes, con permisos, periodos, fuentes y fecha de actualización visibles; no muestra CV ni datos personales, restringe montos POA a Dirección y no confunde capacidad planificada con matrícula real.
- **Predicciones:** se planifican para Incremento 7, pero quedan condicionadas a suficiencia/calidad de datos y evaluación temporal; deben presentar incertidumbre/factores/limitaciones y no accionar operaciones. DEC-T-006 sigue pendiente para el modelo y umbrales.
- **RPA/asistente:** RF-31/RF-32 y CU-31/CU-33 (incluido CU-32 para reintentos) se conservan con sus IDs por trazabilidad, marcados fuera del alcance; MOD-17 se retira de la secuencia de implementación. El Incremento 8 pasa a endurecimiento y operación.
- **Validación ejecutada:** revisión documental y `git diff --check`; no se ejecutaron pruebas de software por ser actualización del plan.

### Sesión 2026-12-13 — Incremento 4: registro de mesas y cursos

- **Entregado (RF-19, CU-19):** lista compacta de sesiones editadas de a una, estados, errores junto al campo, avisos de choque de docente o aula y vista previa al lado. Sirve a mesa examinadora, mesa extraordinaria, curso de verano y versiones nuevas. Ver FEAT-ACAD-001, §Interfaz del registro de mesas y cursos.
- **Archivos:** `componentes/mesas` (`FormularioMesa`, `EditorSesiones`, `CamposSesion`, `PanelVistaPrevia`, `sesiones.ts`), `comunes.tsx` e `index.css`. Sin cambios en la API.
- **Corregido:** la pestaña «Mesa examinadora» no se marcaba al registrar, y un mensaje mostraba un código interno.
- **Validaciones:** web 142/142, formato, tipos, lint y compilación correctos.
- **CA-16:** recorrido en Chrome a 1366, 820 y 420 px con registro real de los tres procesos y de una versión nueva en un entorno temporal. Cumple.
- **Límite:** los choques se buscan solo dentro del mismo registro.
- **Estado:** Listo para desarrollo. No apto para producción.

### Sesión 2026-12-12 — Incremento 5: lectura y análisis del POA

- **Entregado (RF-22, CU-22):** documentos digital y firmado por gestión, lectura del PDF con comprobación del Director, partidas de gasto, análisis entre gestiones y rediseño del módulo (V22, `POST /v1/tablas` en `apps/ocr`). Ver la ficha FEAT-INST-001.
- **Datos de prueba:** `datos-prueba/poa`, ficticios. A pedido del usuario se cargaron los años 2022 a 2026 en su base de desarrollo; `quitar` los retira.
- **Validaciones:** API 331/331 y Spotless; web 133/133, formato, tipos, lint y compilación correctos; servicio OCR 28/28. V22 se aplicó en la base de desarrollo, que no tenía POA registrados; no tiene una prueba de migración propia con POA anteriores.
- **CA-16:** recorrido en Chrome como Director y Secretaría a 1366 px, y como Director a 420 px. Cumple.
- **Límites:** sin un POA real de la carrera para comprobar la lectura. En algunos escaneos de prueba el código de la actividad perdió el punto («1.2» como «12»); los montos salieron exactos. Las tablas sin líneas no se reconocen.
- **Estado:** Listo para desarrollo. No apto para producción.

### Sesión 2026-12-12 — Incremento 4: borradores, lectura de archivos y rediseño de la malla

- **Entregado:** borradores de malla solo para el Director (V21), lectura de XLSX, CSV, PDF e imágenes con el servicio OCR local (`POST /v1/posiciones`), área y mención opcionales, exportación a PDF y rediseño completo de la interfaz. Ver la ficha FEAT-ACAD-001.
- **Corregido:** el nombre de la carrera se mostraba como «IngenierÃa» por la codificación de `application.properties`.
- **Validaciones:** API 309/309 y Spotless; web 128/128, formato, tipos, lint y compilación correctos. V21 no tiene una prueba de migración propia: la ejercitan las pruebas de borradores sobre PostgreSQL 17.
- **CA-16:** recorrido en Chrome a 1366 y 420 px, con pantalla completa, teclado cubierto por pruebas automáticas y hoja en PDF. Cumple, con la excepción de desplazamiento del diagrama descrita en la ficha.
- **Límites:** no se probó con un Excel real de la Dirección. La imagen de ejemplo da 53 materias en su semestre, con errores en varios nombres. Las flechas no se leen.

### Sesión 2026-12-12 — Incremento 3: documento de la temporada

- **Instrucción del usuario:** adjuntar el documento que autoriza la temporada, de forma opcional, y quitar la autoridad firmante y la observación.
- **Implementado:** `V20__documento_de_la_temporada.sql` (no destructiva); `POST /api/temporadas` y `/fechas` pasan a multipart con un PDF opcional; `GET /api/temporadas/{id}/documentos/{documentoId}`; formularios de alta y de cambio de fechas. Lo escrito en registros anteriores se sigue mostrando.
- **RF/CU:** RF-09, RF-24; CU-13.
- **Validaciones:** API, 292 pruebas en verde; web, `lint`, `typecheck`, `format:check`, 121 pruebas y `build` en verde. CA-16 en Chrome a 1366 y 420 px, con datos ficticios: crear con PDF, ampliar sin documento y descargar el original.
- **Estado de salida:** `Listo` para desarrollo; no apto para producción.

### Sesión 2026-12-12 — Incremento 3: temporadas de recepción

- **Instrucción del usuario:** organizar la recepción por temporadas, recibir varios documentos, llenar datos desde ellos, definir estados, quitar la comparación por PPA y los casos especiales como secciones, y no registrar cupos (DECISION_REGISTER, «Temporadas de recepción»).
- **Implementado:**
  - Base de datos: `V19__temporadas_de_recepcion.sql`, no destructiva.
  - API: `/api/temporadas`, `/api/solicitudes/lectura`, `/revision` y `/finalizacion`. Se retiraron `/api/ventanas-recepcion`, la comparación, los cupos y la revisión de casos especiales. `REVISAR_SOLICITUDES` y `ADMINISTRAR_TEMPORADAS` sustituyen a los permisos anteriores.
  - Web: temporadas, recepción con varios documentos y lectura, lista ordenable y filtrable, y resultado desde la lista.
- **RF/CU:** RF-09 a RF-15 y RF-24; CU-09 a CU-15, CU-34 y CU-24 parcial.
- **Validaciones:**
  - API: `./mvnw -B verify`, 290 pruebas en verde.
  - Web: `lint`, `format:check`, `typecheck`, `vitest run` (121 pruebas) y `build`, en verde. Una ejecución tuvo 5 fallos en pruebas del Incremento 4; las dos siguientes, sin cambios, pasaron completas.
  - CA-16 en Chrome sin interfaz, con datos ficticios, OCR real y un entorno desechable: recorrido con los tres perfiles y capturas a 1366 y 420 px. Incluye subir y leer varios documentos, que antes no se había probado en el navegador.
  - Lectura con las tres muestras del usuario: la carta da todos sus datos; la boleta, nombre y registro; la malla, el nombre; el histórico (agregado después), nombre, registro y P.P.A.C. Sus datos no se copiaron a pruebas ni documentos.
- **No verificado:** CI (sin commit ni push), y lector de pantalla.
- **Pendiente de la Dirección:** las reglas provisionales y las listas de requisitos (FEAT-SOL-001).
- **Estado de salida:** Incremento 3 `Listo` para desarrollo; no apto para producción.

### Sesión 2026-12-12 — Incremento 3: solicitudes y casos especiales (reemplazada en parte por la anterior)

- **Instrucción del usuario:** contrastar los pendientes con las entrevistas e implementar el Incremento 3 con lo que se pudiera resolver. Levanta la pausa del 2026-12-09.
- **Corrección de fondo:** la comparación por PPA corresponde a los trámites de ingreso, no a los casos especiales. Se corrigieron la especificación, la ficha y el sistema (ver DECISION_REGISTER, contraste del 2026-12-12).
- **Implementado:**
  - Base de datos: `V18__solicitudes_determinaciones_y_recepcion.sql`, no destructiva.
  - API: `ResolucionService`, `TramitesService` y `ResolucionRepositorio`; requisitos, determinaciones, correcciones, anulación, fechas de recepción, cupos y comparación por trámite. `COMPARAR_SOLICITUDES` sustituye a `COMPARAR_CASOS_ESPECIALES`, y `/api/casos-especiales/revision` a `/comparacion`.
  - Web: sección Solicitudes rediseñada con direcciones propias y paginación, que quedaba pendiente.
- **RF/CU:** RF-09 a RF-16 y RF-24; CU-09 a CU-16 y CU-34.
- **Validaciones:**
  - API: `./mvnw -B verify`, 281 pruebas en verde.
  - Web: `lint`, `format:check`, `typecheck`, `npx vitest run --maxWorkers=2` (117 pruebas) y `build`, en verde.
  - CA-16 en Chrome sin interfaz, con datos ficticios y en un entorno desechable ya eliminado: 40 comprobaciones correctas y revisión de las capturas a 1366 y 420 px. Cubren el recorrido completo como Director, el acceso de Coordinación y Secretaría, el uso con teclado y el foco.
- **No verificado:** CI (sin commit ni push), lector de pantalla y carga de un documento en una solicitud desde el navegador (cubierta en la API).
- **Pendiente de la Dirección:** las cuatro reglas provisionales y las listas iniciales de requisitos (FEAT-SOL-001).
- **Estado de salida:** Incremento 3 `Listo` para desarrollo; no apto para producción.

### Sesión 2026-12-12 — Incremento 6: OCR integrado en Correspondencia

- **Aporte del usuario:** el OCR solo sirve a la correspondencia, así que debe estar dentro de ella y no en una sección aparte. Aprobó registrar el oficio con su documento en un paso, ver el estado del texto en el oficio, buscar desde Correspondencia y quitar el grupo «Documentos».
- **Implementado (sustituye las rutas y pantallas de la sesión anterior):**
  - API: `GET /api/correspondencia?texto=` incluye el texto validado y devuelve `coincidencia`. Se eliminó `/api/busqueda-documental`. Las búsquedas que incluyen documentos se auditan como `BUSQUEDA_DOCUMENTAL`, sin el texto buscado. Sin cambios en la base de datos ni en la matriz de permisos.
  - Web: documento opcional y casilla de extracción en «Registrar oficio», reiterativas y «Adjuntar documento»; estado y acciones del texto en cada adjunto; «Textos por revisar (N)» en la lista; rutas `/correspondencia/textos` y `/textos/:id`. Se eliminaron las pantallas `/documentos-ocr` y `/busqueda-documental`.
  - Si el oficio se guarda pero falla su documento, se abre el oficio con el motivo, para no registrarlo dos veces.
- **RF/CU:** RF-24 a RF-27 (parcial); CU-05, CU-06, CU-08, CU-24, CU-25 y CU-26.
- **Validaciones:**
  - API: `./mvnw -B verify`, 274 pruebas en verde. Servicio OCR: sin cambios, no se repitieron sus pruebas.
  - Web: `lint`, `format:check`, `typecheck`, `npx vitest run --maxWorkers=2` (109 pruebas) y `build`, en verde.
  - CA-16 en Chrome sin interfaz, como Director, con datos ficticios y en un entorno desechable ya eliminado: 14 comprobaciones correctas, con revisión de las capturas a 1366 y 420 px. Cubren registrar con escaneo, seguir el estado, validar, buscar antes y después de validar, extraer de un adjunto anterior, teclado y foco. El original conservó su SHA-256.
  - Defecto corregido: la ayuda del campo «Texto» desalineaba la fila de filtros.
- **No verificado:** tomar la foto con un celular real; CI (sin commit ni push); Coordinación y Secretaría en el navegador; documentos reales; lector de pantalla.
- **Estado de salida:** Incremento 6 `En progreso`; no apto para producción. Incremento 3 `Pausado` y sin tocar.

### Sesión 2026-12-11 — Incremento 6: OCR y búsqueda documental (primer recorrido)

- **Aporte del usuario:** alcance y límites del incremento, y la decisión de crear ahora el servicio Python de OCR (ADR-015). No existía un procesador aprobado en el repositorio.
- **Implementado:**
  - `apps/ocr`: servicio local con Python 3.13, FastAPI y Tesseract 5.5 en español; perfil `ocr` de `compose.yaml` y trabajo propio en la CI.
  - V17 (solo añade tablas y la extensión `unaccent`): procesamientos, versiones del texto, segmentos con confianza y texto validado indexado. Texto de solo inserción, impuesto por la base.
  - API `/api/ocr` y `/api/busqueda-documental`; permisos `PROCESAR_OCR`, `REVISAR_OCR` y `BUSCAR_DOCUMENTOS` (provisionales); siete acciones de auditoría, sin contenido del documento ni texto buscado.
  - Web: `/documentos-ocr`, `/documentos-ocr/:id` y `/busqueda-documental`, en el grupo «Documentos».
- **Cambio en un componente común:** `Cajon` devuelve el foco al control que lo abrió. Antes el foco se perdía al cerrar cualquier panel lateral del sistema. No cambia el comportamiento de ningún módulo.
- **RF/CU:** RF-24 (reutiliza los adjuntos), RF-25, RF-26 y RF-27 (parcial); CU-24, CU-25 y CU-26. RF-28 y CU-27 **bloqueados**, sin código.
- **Validaciones:**
  - API: `./mvnw -B verify`, 274 pruebas en verde. Nuevas: `OcrTests`, `OcrDeshabilitadoTests` y `MotorOcrHttpTests` (23 en total).
  - Servicio OCR: `python -m pytest -q` dentro de la imagen, 17 pruebas en verde, incluidas las que usan Tesseract real.
  - Web: `npm run lint`, `format:check`, `typecheck`, `npx vitest run --maxWorkers=2` (103 pruebas) y `npm run build`, en verde. En una ejecución anterior sin límite de procesos, una prueba de `VistaMalla` falló una vez, después de 6,4 s; pasó sola y al repetir la serie completa.
  - CA-16 en Chrome sin interfaz, como Director, con datos ficticios en un entorno desechable ya eliminado (PostgreSQL, API y OCR propios): 27 comprobaciones correctas a 1366 y 420 px. Cubren los estados vacío, procesando, pendiente, fallido y validado, la corrección, la confirmación, la búsqueda, el foco y el teclado. El único error de consola fue el 401 esperado al cargar sin sesión. Los tres originales conservaron su SHA-256.
  - Defectos encontrados en el navegador y corregidos: el aviso de cambios impedía abrir la revisión tras pedir el OCR (con prueba de regresión); foco perdido al cerrar el panel (con prueba de regresión); tabla de confianza sin rótulos a 420 px; indicador de carga deformado; razón del CSV pegada al tamaño; aviso de «sin líneas» mientras se procesaba; campo de búsqueda estrecho.
- **No verificado:** CI (sin commit ni push); visor de PDF y descarga de TIFF en el navegador; documentos reales o manuscritos; lector de pantalla; V17 sobre la base de desarrollo (se aplicará al arrancar la API). Coordinación y Secretaría se comprobaron con pruebas de API, no en el navegador.
- **Contraste con la reunión del 7-dic-2026 (a pedido del usuario):** solo documentación, sin cambios de código. Aclara el primer informe candidato del CPD (carga horaria) y respalda los permisos actuales; el importador sigue bloqueado. Detalle en el [registro de decisiones](../decisions/DECISION_REGISTER.md), §Contraste del Incremento 6.
- **Estado de salida:** Incremento 6 `En progreso`; no apto para producción. Incremento 3 `Pausado` y sin tocar.

### Sesión 2026-12-11 — cierre del Incremento 5

- **Aporte del usuario:** definiciones de MOD-10, MOD-11 y MOD-12 (estados, datos mínimos, acceso, recepción física, POA y memoria). Registradas con los ajustes al implementar en el [registro de decisiones](../decisions/DECISION_REGISTER.md), §Validación del Incremento 5.
- **Implementado:**
  - V14, V15 y V16 (no destructivas).
  - Postulantes: estados de convocatoria y postulación, datos mínimos, FUERA_DE_PLAZO, evaluación con la convocatoria cerrada y resultado obligatorio, recepción física por Secretaría (`RECIBIR_POSTULACIONES`), reemplazo auditado del CV.
  - POA: gestión con PDF, actividades, avances y comparación; montos y PDF solo para el Director (`VER_MONTOS_POA`).
  - Memoria: titulados con acta y número de título, trabajos de grado, pasantías con visto bueno del Director, eventos con asistencia mínima, certificados vinculados y meta mensual configurable (`ficct.memoria.meta-eventos-mes`).
  - Reutiliza `DocumentosPlanificacion` para los PDF (carga sujeta a `ficct.adjuntos.carga-habilitada`).
- **Interfaz:** postulantes reescrito con los componentes comunes; módulos nuevos POA (`/poa`) y Memoria institucional (`/memoria`, en pestañas) en el grupo «Gestión institucional».
- **RF/CU:** RF-21, RF-22 y RF-23; CU-21, CU-22 y CU-23.
- **Validaciones:**
  - API: `./mvnw -B spotless:apply verify`, 251 pruebas en verde. Nuevas: `FlujoPostulantesTests` (7), `PoaTests` (4) y `MemoriaInstitucionalTests` (8).
  - Web: `npm run lint`, `format:check`, `typecheck`, `npx vitest run` (96 pruebas) y `npm run build`, en verde.
  - CA-16 en navegador como Coordinación y Secretaría, a 1366 y 420 px (POA, memoria en sus cuatro áreas y detalles, postulantes): sin desbordes ni errores de consola. Se corrigió la alineación de cifras en vista angosta y se agregó una nota para convocatorias sin historial (anteriores a V14).
  - Las vistas del Director (montos del POA, evaluación, visto bueno) se verificaron con pruebas de API y de componente: no hay cuenta de prueba del Director.
- **Estado de salida:** Incremento 5 `Listo` para desarrollo; no apto para producción hasta la primera prueba de restauración. Incremento 3 `Pausado` y sin tocar.

### Sesión 2026-12-11 — cierre del Incremento 4

- **Aporte del usuario:** delegó la definición de lo que quedaba pendiente y pidió cerrar el incremento y subirlo al repositorio. Las definiciones están en el [registro de decisiones](../decisions/DECISION_REGISTER.md), §Definiciones delegadas por el usuario para cerrar el Incremento 4.
- **Implementado:**
  - V13 (no destructiva).
  - Estados EN_CURSO y CERRADO de la oferta. La corrección de una oferta en curso la hace solo el Director, con el oficio al CPD (permiso `CORREGIR_OFERTA_EN_CURSO`).
  - Advertencia `CAPACIDAD_SOBRE_FRENO`, que desaparece al adjuntar `APROBACION_VICEDECANO`.
  - Docente registrado desde su postulación (solo el Director; una postulación por docente).
  - Restricción configurable de la malla a SIS con los planes 187-3 y 187-4, más `GET /api/mallas/alcance`.
  - Procedimiento [RESPALDOS_Y_RESTAURACION](../operations/RESPALDOS_Y_RESTAURACION.md).
- **Interfaz:**
  - Oferta: botones «Marcar el periodo en curso» y «Cerrar el periodo»; botón «Registrar corrección con oficio al CPD» para el Director; campo del oficio en el formulario; documento «Aprobación del Vicedecano»; tipo de advertencia nuevo, visible solo cuando existe.
  - Postulación: botón «Registrar como docente».
  - Docente: dato «Proviene de».
  - Malla: carrera fija y plan elegido de una lista.
- **RF/CU:** RF-17, RF-18 y RF-20; CU-17, CU-18 y CU-20.
- **Validaciones:**
  - API: `./mvnw -B spotless:apply verify`, 232 pruebas en verde. Pruebas nuevas en `CierreIncremento4Tests` y `AlcanceMallaTests`.
  - Web: `npm run lint`, `format:check`, `typecheck`, `npx vitest run` (86 pruebas) y `npm run build`, todo en verde.
  - CA-16 en navegador como Coordinación, a 1366 y 420 px, en oferta, mesas, malla y docentes: sin desbordes ni errores de consola.
  - El ciclo en curso y cerrado y las acciones del Director se verificaron con pruebas de componente: la oferta local está en borrador y no hay cuenta de prueba del Director.
- **Estado de salida:** Incremento 4 `Listo` para desarrollo; no apto para producción hasta la primera prueba de restauración. Incremento 3 `Pausado` y sin tocar. Incremento 5 `En progreso`.

### Sesión 2026-12-11 — Incremento 4: decisiones validadas (vigencia, equivalencias, docentes, oficio al CPD)

- **Aporte del usuario:** respuestas de las entrevistas con la Dirección a las dudas pendientes del Incremento 4. Registradas en el [registro de decisiones](../decisions/DECISION_REGISTER.md), §Validación del Incremento 4. Los conflictos se consultaron antes de implementar: estados de la oferta (combinar), postulantes y directorio (alta manual) y capacidad de más de 100 (solo registrar). Esos tres quedan para un paso posterior.
- **Implementado (RF-17, RF-19, RF-20; CU-18, CU-20 parciales):**
  - Migración V12, no destructiva.
  - Versión vigente por plan, solo Director.
  - Equivalencias entre planes, con anulación.
  - Código, correo institucional y categoría de los docentes, con historial.
  - Oficio de remisión al CPD en versiones aceptadas.
  - Pantallas correspondientes y los textos de prerrequisitos actualizados.
  - Detalle en [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md).
- **Validación:**
  - API: `mvnw -B spotless:apply verify`, 226 pruebas en verde (nueva `ValidacionIncremento4Tests`, 4).
  - Web: `prettier`, `eslint`, `tsc -b`, `vitest run` 83/83 y `vite build`.
  - CA-16 en el navegador como Coordinación, a 1366 y 420 px: Malla, Docentes (cajón de datos y alta) y Mesas, sin desbordamiento ni errores de consola.
  - Las acciones solo del Director (vigencia, equivalencias) se comprobaron con pruebas de componentes, no en el navegador, por no haber cuenta Director de prueba.
  - Sin commit.
- **Observación:** la malla cargada en la base local no tiene código de plan, por lo que no se puede marcar como vigente. Hay que registrarla como versión nueva con el código 187-3 o 187-4.
- **Estado:** Incremento 4 `En progreso`, no completo ni apto para producción. Incremento 3 `Pausado` y sin tocar.

### Sesión 2026-12-11 — navegación con direcciones (React Router) en todo el sistema

- **Instrucción del usuario:** aplicar el plan de navegación pendiente a todos los módulos existentes (RNF-01; ADR-014, ahora `Aceptado`). Tabla de rutas en [NAVIGATION_AND_LAYOUT.md](../design/NAVIGATION_AND_LAYOUT.md), §3.1. Sin cambios en la API, migraciones, permisos ni reglas de negocio.
- **Web:** cada sección y cada registro tiene su dirección (`/correspondencia/7`, `/docentes/12`, `/mesas/registro/3?version=2`…), con migas de pan, botón «Atrás» del navegador y enlaces que se pueden abrir en otra pestaña. Los filtros y la página de los listados quedan en la dirección y se conservan al volver. Formularios y cajones avisan si hay cambios sin registrar. Inicio muestra indicadores enlazados y pendientes asignados. Correspondencia, Docentes, Cobertura y Cuentas adoptan los componentes comunes (encabezado, barra de filtros, tabla, cajón, confirmación, notificaciones). En móvil, las tablas muestran la etiqueta de cada columna.
- **Incremento 3:** Solicitudes solo se monta en `/solicitudes/*`. Su código, pruebas y ficha no se tocaron; sigue pendiente su error de paginación.
- **Pendiente (deuda de interfaz, §8 de los estándares):** sesiones de mesa en cajón, pestañas y doble desplazamiento de Malla, lista de Postulantes, Cartas y estado de los planes.
- **Validación:** web `prettier`, `eslint`, `tsc -b`, `vitest run` 79/79 y `vite build` sin errores. CA-16 comprobado en el navegador a 1366 px y 420 px con Coordinación y Secretaría: sin desbordamiento horizontal, migas, foco en cajones, aviso de cambios, retroceso del navegador y consola sin errores. Sin commit.
- **Estado:** Incremento 4 y 5 siguen `En progreso`, no completos ni aptos para producción. Incremento 3 `Pausado`.

### Sesión 2026-12-11 — estándares de interfaz en el flujo SDD

- **Instrucción del usuario:** auditar por qué las pantallas quedaban básicas, corregirlo desde la especificación y hacer obligatorio el flujo de diseño (RNF-01, RNF-02).
- **Causa:** los documentos de diseño no figuraban en el índice SDD ni en `CLAUDE.md`, describían tecnología que no se usa y ningún criterio evaluaba la interfaz.
- **Cambios (solo documentación):** nuevo [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md), que sustituye a `UI_UX_GUIDELINES.md` y `COMPONENTS_AND_DESIGN_SYSTEM.md`; flujo obligatorio en `CLAUDE.md`; CA-16; ADR-014; definición de terminado y arquitectura web reescritas según el código.
- **Hallazgos sin corregir:** la lista de solicitudes no permite pasar de los primeros 20 registros (Incremento 3 pausado); cambiar de sección descarta formularios sin avisar; recargar vuelve a Inicio.
- **Por confirmar:** React Router (ADR-014) y la corrección de la lista de solicitudes.

### Sesión 2026-12-11 — Incremento 4: planes, materias compartidas, cartas y cobertura docente

- **Instrucción del usuario:** implementar los planes aprobados, salvo la migración de malla, que queda pendiente. Detalle en [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md). RF-17 a RF-19 y CU-17 a CU-19, parciales.
- **Cambios:** migración V11; módulos `planificacion`, `cartas` y `cobertura` en la API; estados en mesas y oferta; sección "Cobertura docente", pestaña "Cartas de estudiantes" y estado de los planes en la web.
- **Validación:** API 222 pruebas (8 nuevas, `PlanesYCoberturaTests`) y web 73 (7 nuevas) sin fallos; tsc, ESLint y Prettier sin errores. Sin commit.
- **Estado de salida:** Incremento 4 `En progreso`, no completo ni apto para producción. Incremento 3 `Pausado` y sin tocar.

### Sesión 2026-12-11 — Incremento 4: rediseño de la oferta académica

- **Pedido del usuario:** reorganizar la interfaz de la oferta para administrar muchas materias y grupos (RF-17, RF-18; CU-17, CU-18; RNF-01). Detalle en [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md), interfaz de la etapa C.
- **Alcance:** solo la interfaz web. Sin cambios en la API, contratos, migraciones, permisos ni reglas de advertencia, y sin dependencias nuevas.

### Sesión 2026-12-11 — Incremento 4: oferta nueva con una anterior como referencia

- **Pedido del usuario:** preparar la oferta del siguiente semestre tomando la anterior como referencia, con los cambios necesarios (RF-17, RF-18; CU-17, CU-18). Al registrar se elige la oferta de referencia y el formulario señala lo que cambia. Detalle en [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md).
- **Datos:** el Maestro de Oferta 1-2026 ya estaba cargado en la base local desde el 2026-12-09 como datos de desarrollo, con las exclusiones anotadas en esa sesión. No se volvió a importar. Sin cambios en la API ni migraciones.

### Sesión 2026-12-11 — navegación en barra lateral

- **Instrucción del usuario:** trasladar el menú superior a una barra lateral izquierda, agrupada por secciones (RNF-01). Especificación en [NAVIGATION_AND_LAYOUT.md](../design/NAVIGATION_AND_LAYOUT.md), §2. Sin cambios en permisos ni en la API.

### Sesión 2026-12-09 — cambio de prioridad: Incremento 3 pausado, Incremento 4 activo

- **Instrucción del usuario:** pausar el Incremento 3 en su estado actual y priorizar el Incremento 4. Sustituye temporalmente la secuencia del roadmap que condicionaba el inicio del Incremento 4 al cierre del 3.
- **Incremento 3:** queda `Pausado` (no `Listo` ni cancelado). Su código, migración V4, pruebas, ficha FEAT-SOL-001 y el registro de la sesión 2026-12-08 se conservan sin cambios; siguen vigentes sus criterios pendientes y bloqueos. Sigue sin commit.
- **Incremento 4:** pasa a `En progreso` como trabajo activo, en el orden MOD-08 → MOD-09 → MOD-06 → MOD-07 de FEAT-ACAD-001.
- **Sin cambio:** el directorio central de estudiantes y el enlace de solicitudes con estudiantes siguen fuera de esta tarea.

### Sesión 2026-12-09 — Incremento 5: convocatorias y postulantes docentes (MOD-10, primer recorrido)

- **Instrucción del usuario:** iniciar el Incremento 5 empezando por el recorrido de MOD-10 respaldado por las decisiones. El Incremento 3 sigue pausado y el 4 en progreso (MOD-07 parcial); no se tocó su código, migraciones, pruebas ni fichas.
- **RF/CU:** RF-21 y CU-21 (parciales). Decisiones aplicadas: DEC-F-014, DEC-F-024, DEC-F-011 (fila "Postulantes docentes y currículums": solo Director), DEC-T-002.
- **API:** paquete `postulantes` (convocatorias, postulaciones, CV) y migración aditiva `V9__convocatorias_y_postulaciones_docentes.sql`, de solo inserción y sin referencias a `docente`. Permisos nuevos `CONSULTAR_POSTULANTES`, `REGISTRAR_POSTULANTES` y `GESTIONAR_CV_POSTULANTES`, solo Director, aplicados en las reglas de URL y en el servicio. Solo se admite PDF validado por contenido; límites y carga deshabilitada por defecto según DEC-T-002. La bitácora no guarda nombres de postulantes ni de archivos. Ficha: [FEAT-POST-001](../modules/FEAT_POST_001_CONVOCATORIAS_Y_POSTULANTES.md).
- **Web:** sección «Postulantes», visible solo con `CONSULTAR_POSTULANTES`: lista paginada de convocatorias, registro con criterios publicados, detalle con postulaciones paginadas y registro de postulación, detalle de postulación con carga y descarga de CV.
- **Sin implementar (decisiones pendientes):** estados y resultados, datos mínimos adicionales, acceso de otros perfiles a datos no sensibles, retención de CV, correo, evaluación/selección y alta como docente activo.
- **MOD-11 (POA) y MOD-12 (memoria institucional):** sin iniciar. Para MOD-11 faltan formatos/muestras de POA, datos prioritarios y la separación de la información económica (DEC-F-013, DEC-F-011). Para MOD-12, DEC-F-019 sigue pendiente (datos de asistentes, validación de asistencia y envío de certificados).
- **Validación:** `mvnw -B spotless:apply verify` → BUILD SUCCESS, 214 pruebas (nuevas `PostulantesDocentesTests`, 8, y `PostulantesCargaDeshabilitadaTests`, 1). Web: `tsc -b`, `eslint`, `prettier --check` limpios; `vitest run` 66/66 (nueva `ModuloPostulantes.test.tsx`, 2).
- **Estado:** MOD-10 `En progreso`; Incremento 5 `En progreso`, no completo.
- **Ajustes posteriores (instrucción del usuario):**
  - La convocatoria ya no pide la fuente de la publicación. Migración `V10__convocatoria_sin_fuente.sql` (no destructiva): la columna queda opcional y conserva los valores ya registrados; la API deja de recibirla y mostrarla.
  - El CV en PDF se adjunta en el mismo formulario de registro de la postulación (`POST /api/convocatorias-docentes/{id}/postulaciones` en multipart, `datos` + `curriculum`). Sin un CV válido la postulación no se registra. Se retiró la carga posterior del CV (ruta, formulario y límite total por postulación). Con la carga deshabilitada (valor por defecto) no se pueden registrar postulaciones.
  - Validación: API `mvnw -B verify`; web: `tsc -b`, `eslint`, `prettier --check` limpios y `vitest run` 66/66.

### Sesión 2026-12-09 — Paginación de listados (transversal)

- **Instrucción del usuario:** paginar cada listado del sistema en lugar de traer todos los datos.
- **API:** `GET /api/cuentas`, `/api/docentes`, `/api/mallas`, `/api/ofertas` y `/api/mesas-cursos` aceptan `pagina` (desde 0) y `tamano` (predeterminado 20, máximo 100) y devuelven `{elementos, pagina, tamano, total}`. Una página o un tamaño inválidos se rechazan con 400 `PAGINACION_INVALIDA`. Clases comunes: `shared/paginacion/Pagina` y `ConsultaPaginada` (conteo + `LIMIT/OFFSET` con orden total).
- **Web:** componente `Paginacion` (Anterior/Siguiente, rango y total) en Cuentas, Docentes, Malla, Oferta y Mesas y cursos; el filtro vuelve a la página 1. Los selectores de formularios (docentes activos del buscador y versiones de malla) recorren las páginas para ofrecer todas las opciones.
- **Ya paginados, sin cambio:** correspondencia (Incremento 2) y solicitudes (Incremento 3, pausado y sin tocar).
- **No paginado a propósito:** contenido dentro de un registro (sesiones de una mesa, grupos de una oferta, materias de una malla, historiales) y la bandeja corta de alertas.
- **Validación:** `mvnw -B verify` → BUILD SUCCESS, 204 pruebas (nueva `PaginacionListadosTests`, 2); web: typecheck, lint y 64 pruebas en verde.
- **Ajustes posteriores (instrucción del usuario):**
  - Oferta académica: la lista queda vacía al entrar y solo consulta al pulsar «Buscar» (periodo opcional).
  - Docente de cada grupo de oferta y docentes de cada sesión de mesa: buscador con sugerencias pedidas al servidor mientras se escribe (`GET /api/docentes?estado=ACTIVO&texto=…&tamano=8`); ya no se carga el directorio completo. La búsqueda compara palabra por palabra, sin distinguir tildes ni mayúsculas. Al copiar una versión, los docentes copiados se comprueban con el filtro nuevo `ids`.
  - Malla: la tabla de prerrequisitos muestra una fila por materia con todas las que la requieren («A | B y C»), en el orden de la malla, paginada de 20 en 20.
  - Validación: API 205 pruebas (nueva prueba de búsqueda en `DirectorioDocentesTests`); web 64 pruebas, typecheck, lint y formato en verde.

### Sesión 2026-12-09 — Incremento 4: mesas y curso de verano (MOD-07, parcial)

- **Alcance:** etapa D de [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md) como estructura técnica reversible. Primero se implementó una lista de mesa examinadora con datos del comunicado; a pedido del usuario, en la misma sesión y sin commit, se rediseñó: sin descripción ni datos del comunicado, "Dirigida a" (todos/solo repitentes) en lugar de observación libre, docentes solo del directorio mediante buscador por nombre, y mesa extraordinaria y curso de verano con el mismo formato más el documento que los autoriza. La migración V8 (no publicada) se reescribió; en la base local de desarrollo se eliminaron las cuatro tablas vacías de la primera versión y su fila de historial de Flyway para aplicar la nueva.
- **RF/CU:** RF-19 y CU-19 (parciales). Criterios de aceptación 11, 12 y 13 de FEAT-ACAD-001; criterio 8 para estos flujos.
- **Archivos:**
  - API: migración `V8__mesas_y_cursos.sql`; paquete `mesas/` (DTO, repositorio, servicio, controlador y `DocumentoAutorizacion`, que reutiliza la validación y el almacenamiento de documentos de la malla).
  - Compartidos (solo añadidos): `Permiso` (`CONSULTAR_MESAS_Y_CURSOS`, `REGISTRAR_MESAS_Y_CURSOS`), `MatrizPermisos`, `SecurityConfiguration`, `AccionAuditoria` (`MESA_CURSO_REGISTRADO`, `MESA_CURSO_VERSION_REGISTRADA`, `MESA_CURSO_DOCUMENTO_RECHAZADO`, `MESA_CURSO_DOCUMENTO_DESCARGADO`), README de migraciones y nota en DEC-F-017.
  - Pruebas API: `MesasYCursosTests` (7) y `MesasDocumentoDeshabilitadoTests` (1).
  - Web: `api/mesas.ts`, `componentes/mesas/` (módulo con pestañas por proceso, formulario, buscador de docentes, vista imprimible, utilidades de fecha y búsqueda), `Panel.tsx` (sección "Mesas y cursos"), `autenticacion.ts` e `index.css`; pruebas `fechas.test.ts` (2), `buscar.test.ts` (2) y `ModuloMesas.test.tsx` (7).
- **Comportamiento:** ver FEAT-ACAD-001, etapa D. En resumen: registros separados por proceso; sesiones con materia, fecha (día derivado), horas, aula y "Dirigida a"; hasta cinco docentes activos por sesión elegidos por búsqueda; documento de autorización obligatorio en mesa extraordinaria y curso de verano (descarga auditada); versiones con motivo y conflicto 409; vista imprimible marcada como borrador. Nada se publica, envía ni inscribe.
- **Permisos (provisionales):** los tres perfiles consultan; Director y Coordinación registran. Definitivos pendientes (DEC-F-017).
- **Pruebas ejecutadas:**
  - API: `./mvnw -B verify` → BUILD SUCCESS, 202 pruebas, 0 fallos (incluye Spotless; 8 nuevas: permisos, registro con docentes, consulta separada por proceso, documento exigido/no admitido/conservado/descargado, versiones y conflicto, validaciones, inmutabilidad en base de datos, sesión requerida y carga deshabilitada).
  - Web: `npm run lint`, `npm run typecheck`, `npx prettier --check src` y `npm run build` sin errores; `npm test` 64/64 (9 archivos; 11 de mesas y cursos).
- **Bloqueos y pendientes:**
  - La mesa examinadora ya no registra fuente ni número de comunicado (por instrucción del usuario); confirmar si debe conservarse una referencia de origen.
  - Mesa extraordinaria: solicitud individual, estudiante, criterio provisional de hasta dos materias (sin rechazo automático) y remisión/respuesta de CPD (DEC-F-009), pendientes del registro de estudiantes.
  - Curso de verano: solicitud al Consejo y resolución como pasos propios; el sistema no decide docentes, grupos ni aprobaciones.
  - Mesa examinadora: estados, cronograma oficial (DEC-F-020), disponibilidad docente, propuesta/respuesta de CPD, materias compartidas.
  - Decisiones: publicación, significado institucional de "Solo repitentes", función de los docentes, permisos definitivos y correcciones (DEC-F-017).
  - **Sin cambio:** el Incremento 3 sigue pausado; no se modificaron su código, migraciones, pruebas ni ficha.
- **Estado de salida:** Incremento 4 `En progreso`; MOD-07 parcial. No apto para producción.

### Sesión 2026-12-09 — Incremento 4: directorio de docentes (MOD-09) y oferta por periodo (MOD-06)

- **Alcance:** etapas B y C de [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md), como estructura técnica reversible. MOD-07 no se implementó (ver bloqueos).
- **RF/CU:** RF-17 y RF-18 (parciales); CU-17 (parcial: crear oferta desde una previa; sin cronograma ni autorización); CU-18 (parcial: grupos, docentes, sesiones y capacidad con origen).
- **Archivos:**
  - API: migración `V7__docentes_y_oferta.sql`; paquetes `docentes/` y `oferta/`.
  - Compartidos (solo añadidos): `Permiso`, `MatrizPermisos`, `SecurityConfiguration` y `AccionAuditoria` (`DOCENTE_REGISTRADO`, `DOCENTE_VIGENCIA_REGISTRADA`, `OFERTA_REGISTRADA`).
  - Pruebas API: `DirectorioDocentesTests` y `OfertaAcademicaTests`.
  - Web: `api/docentes.ts`, `api/oferta.ts`, `componentes/docentes/`, `componentes/oferta/`, `Panel.tsx`, `autenticacion.ts` e `index.css`, más sus pruebas.
- **Comportamiento:**
  - **Docentes:** nombre e identificador opcional. El alta y cada baja o reactivación se registran con fecha y fuente en un historial de solo inserción. El detalle muestra los grupos de ofertas registradas en que figura, sin tomarlos como prueba de vínculo vigente.
  - **Oferta:**
    - Cada versión es inmutable y se numera por carrera y periodo, sobre una versión de malla.
    - El periodo lo escribe la persona y no se deduce de la fecha.
    - Hay varios grupos por materia. El código de grupo lo indica la fuente y no se genera.
    - Docente opcional, que debe estar activo al registrar.
    - Sesiones por día y hora.
    - Capacidad opcional, siempre con su origen.
    - La modalidad virtual se muestra pero no se puede elegir.
  - **Oferta nueva desde otra:** copia los grupos y quita los docentes que ya no están activos.
  - **Vista semanal:** con filtros de semestre y docente. Las advertencias (cruce de docente, sesiones superpuestas, grupo sin docente o sin horario) son consultivas y se calculan también en vivo en el formulario.
- **Permisos (provisionales):** los tres perfiles consultan. Director y Coordinación registran docentes y ofertas, según la fila "Planificación … cobertura docente" de la matriz inicial. Los permisos definitivos están pendientes (DEC-F-024, DEC-F-023).
- **Pruebas ejecutadas:**
  - API: `./mvnw -B verify` → BUILD SUCCESS, 194 pruebas, 0 fallos (incluye Spotless; 16 nuevas: 7 de docentes y 9 de oferta).
  - Web: `npm run lint`, `npm run typecheck`, `npx prettier --check src` y `npm run build` sin errores; `npm test` 53/53 (6 archivos).
- **Bloqueos y pendientes:**
  - **MOD-07 (mesas examinadora y extraordinaria, curso de verano) bloqueado.** DEC-F-017 sigue provisional: faltan formularios, responsables, datos requeridos y evidencias. Tampoco hay un calendario oficial configurable (DEC-F-020).
  - **Pendientes de MOD-09:** atributos mínimos, fuente institucional y permisos definitivos del directorio, corrección de datos del docente y evento autorizado para pasar de postulante a docente activo (DEC-F-024).
  - **Pendientes de MOD-06:**
    - sugerencia de periodo por fecha (criterio 7: requiere un calendario configurable);
    - publicación u oficialización de la oferta;
    - materias compartidas y aulas;
    - cronograma y autorizaciones (CU-17);
    - oferta virtual (DEC-F-010);
    - fuente de capacidad (DEC-F-004).
  - No se importó el PDF de oferta ni el CSV personal; no hay datos personales de esos documentos en código ni en pruebas.
  - **Datos de desarrollo (a pedido del usuario, 2026-12-09):** se registraron por la API, en la base local de desarrollo, 109 docentes tomados de la columna DOCENTE del PDF "Maestro de Oferta 1-2026". Se descartó "POR DESIGNAR" y se unificó "FLOREZ/FLORES GUZMAN" como una sola persona. La fuente de cada alta indica que es carga de desarrollo sin verificación institucional y que la fecha 2026-01-01 es solo de referencia. Los nombres no se copiaron a código, pruebas ni documentación. No es una importación institucional (DEC-F-024).
  - **Oferta 1-2026 de desarrollo (a pedido del usuario, 2026-12-09):** se registró por la API, en la base local, la oferta 1-2026 versión 1 sobre la malla SIS v1, con datos del mismo PDF.
    - **Contenido:** 177 grupos de 48 materias, con 449 sesiones.
    - **Excluidos:** 45 grupos de materias que no están en la malla SIS v1 (otras carreras) y 5 grupos virtuales (DEC-F-010).
    - **Cómo se leyó:** las filas salen del orden de contenido del PDF. El día de cada sesión se dedujo de la columna de cada horario, comprobando que las horas coincidieran en las 227 filas.
    - **Advertencias:** FIS100 Z3 está "POR DESIGNAR" y sin horario. La fuente trae FIS100 SP de 07:00 a 19:15, una errata probable que se cargó tal cual y produce un cruce de docente.
    - Sin capacidad, porque el PDF no la indica. No es la oferta oficial publicada.
- **Estado de salida:** `En progreso`. No apto para producción.

### Sesión 2026-12-09 — Incremento 4: malla curricular versionada (MOD-08)

- **Verificación previa:**
  - Se registraron las huellas SHA-256 de los 19 archivos propios del Incremento 3 y el diff pendiente.
  - Al terminar, los 19 siguen idénticos.
  - En archivos compartidos solo se añadieron bloques. Las únicas líneas tocadas del Incremento 3 son sintácticas: la coma tras el último valor de `Permiso` y de `AccionAuditoria`, y la ampliación de las uniones `Permiso` (TS) y `Seccion` (`Panel.tsx`).
- **Alcance:** [FEAT-ACAD-001](../modules/FEAT_ACAD_001_MALLA_Y_OFERTA_ACADEMICA.md), etapa A.
  - **RF-20 parcial:** versiones, materias por semestre, electivas y prerrequisitos.
  - **CU-18 parcial:** solo la malla.
  - **CU-20 parcial:** consulta de versiones.
  - **Contenido:** registro de versiones completas e inmutables de la malla por carrera, con fuente, vigencia declarada y versión base; vista por semestre con flechas, leyenda y tabla accesible de prerrequisitos. No se carga ninguna malla oficial.
- **Archivos:**
  - **API:** `malla/` (`MallaController`, `MallaService`, `MallaRepositorio`, `MallaDtos`) y `V5__malla_curricular.sql`, que es aditiva y no depende de V4.
  - **Bloques añadidos en la API:** `seguridad/Permiso` (`CONSULTAR_MALLA`, `ADMINISTRAR_MALLA`), `seguridad/MatrizPermisos`, `config/SecurityConfiguration` y `auditoria/AccionAuditoria` (`MALLA_VERSION_REGISTRADA`).
  - **Pruebas de la API:** `MallaCurricularTests` y `MigracionV5Tests`.
  - **Web:** `api/malla.ts`, `componentes/malla/*` (incluida la prueba `ModuloMalla.test.tsx`) y bloques en `api/autenticacion.ts`, `componentes/Panel.tsx` e `index.css`.
  - **Documentación:** FEAT-ACAD-001, este tracker, el roadmap, `05_USER_ROLES_AND_PERMISSIONS.md` §4.1 y los README raíz y de migraciones.
  - **Sin cambios:** `App.test.tsx`.
- **Permisos (matriz §3 y CU-18, sin inventar):** consultan los tres perfiles; registra solo el Director ("Dirección administra la malla como propuesta inicial"). La edición o revisión por Coordinación y la publicación quedan pendientes (DEC-F-023).
- **Validaciones ejecutadas:**
  - **API:** `mvnw -B verify` → BUILD SUCCESS, Spotless OK, **173 pruebas, 0 fallos, 0 errores**. Hay 11 nuevas: `MallaCurricularTests` (10) y `MigracionV5Tests` (1). Siguen en verde las del Incremento 3: `SolicitudesTests` 17, `CasosEspecialesTests` 6 y `MigracionV4Tests` 1.
  - **Web:** `npm run lint`, `npm run format:check` y `npm run typecheck` sin errores. `npm test` → **36 pruebas, 0 fallos** (4 nuevas). `npm run build` OK.
- **No verificado:**
  - CI (sin commit ni push).
  - Recorrido manual en navegador y posición real de las flechas: jsdom no calcula geometría.
  - Aplicación de V5 a la base de desarrollo: se aplicará al reiniciar la API.
  - Lector de pantalla.
- **Bloqueos y pendientes:**
  - Fuente oficial, vigencia y carreras de la malla.
  - Semántica de flechas y electivas.
  - Publicación o versión vigente y sus permisos.
  - Migraciones y equivalencias (DEC-F-023).
  - Para MOD-09: atributos mínimos, fuente, permisos y vigencia del directorio docente (DEC-F-024).
  - Para MOD-06: periodos oficiales y calendario; modalidad virtual bloqueada por DEC-F-010; fuente de capacidad (DEC-F-004).
  - Para MOD-07: formularios y responsables (DEC-F-017).
- **Estado de salida:** Incremento 4 `En progreso`. Etapa A (MOD-08) lista para desarrollo y validada en local con alcance parcial; **no apto para producción**. Etapas B–D sin iniciar. Incremento 3 sigue `Pausado`.

### Sesión 2026-12-09 — Incremento 4: registro de malla por semestre con vista previa y documento fuente (MOD-08)

- **Pedido del usuario:**
  - vista previa de la malla mientras se registra;
  - quitar la observación del formulario;
  - que la fuente documental sea un documento cargado y no un texto;
  - declarar la duración en años y la cantidad de semestres;
  - cargar las materias por semestre, cada una con sus prerrequisitos.
- **API:**
  - Migración aditiva `V6__malla_duracion_y_documento.sql`: columnas opcionales `duracion_anios` y `cantidad_semestres`; tabla `malla_documento` de solo inserción.
  - `POST /api/mallas` pasa a multipart: parte `datos` en JSON y parte `documento`, guardadas en una sola transacción. La API ya no recibe `fuente` ni `observacion`; `fuente` se completa con el nombre del documento.
  - Nuevos: `GET /api/mallas/{id}/documento` (descarga auditada) y `GET /api/mallas/configuracion-documento` (solo Director).
  - Validaciones nuevas: `DOCUMENTO_REQUERIDO` y `SEMESTRE_FUERA_DE_RANGO`; el documento rechazado se audita.
  - Se reutilizan el almacenamiento, el validador de contenido y los límites provisionales de DEC-T-002. Con la carga deshabilitada (valor por defecto) no se registran versiones: `CARGA_DESHABILITADA`.
  - Archivos: `malla/DocumentoFuenteMalla.java` (nuevo), `MallaService`, `MallaController`, `MallaRepositorio`, `MallaDtos`, `auditoria/AccionAuditoria` (2 valores nuevos).
- **Web:**
  - `FormularioMalla.tsx` reescrito en tres pasos: carrera y documento, duración, y materias por semestre con un selector de prerrequisitos. La vista previa (`VistaMalla` en modo compacto) muestra los semestres declarados, aunque estén vacíos, junto con las conexiones.
  - Si se reducen los semestres, las materias no se borran: quedan señaladas para moverlas o quitarlas.
  - Al partir de otra versión se conservan las notas de sus relaciones.
  - El detalle muestra la duración y el enlace al documento.
  - Archivos: `api/malla.ts`, `disenoMalla.ts`, `VistaMalla.tsx`, `ModuloMalla.tsx` e `index.css`.
- **Decisiones no tomadas:**
  - No se deriva la cantidad de semestres de los años.
  - Los prerrequisitos no se limitan a semestres anteriores.
  - Ningún formato de documento se considera "legal"; se aceptan los formatos provisionales de DEC-T-002.
  - Los límites de 15 años y 20 semestres son técnicos.
- **Validaciones ejecutadas:**
  - API `mvnw -B verify` → BUILD SUCCESS, Spotless OK, **178 pruebas, 0 fallos**. Las nuevas son: 3 en `MallaCurricularTests` (documento, descarga y configuración), `MallaDocumentoDeshabilitadoTests` y `MigracionV6Tests`.
  - Web: `lint`, `typecheck`, `format:check` y `build` sin errores; `npm test` → **43 pruebas, 0 fallos**, en dos corridas.
  - Una corrida intermedia falló en bloque (también `App.test.tsx`) con `Invalid Chai property` mientras había pruebas nuevas fallando. No se repitió tras corregirlas y la causa no se aisló.
  - V6 aplicada a la base de desarrollo; la versión 1 de SIS sigue intacta (53 materias, sin duración ni documento).
  - Pruebas de humo contra la API local: configuración, `DOCUMENTO_REQUERIDO` y `DOCUMENTO_NO_ENCONTRADO`.
  - Capturas con Edge sin interfaz del formulario vacío y del formulario a partir de la versión 1, mediante una página auxiliar temporal que se eliminó después.
- **No verificado:** registro completo desde el navegador con un archivo real; CI (sin commit).
- **Estado de salida:** Incremento 4 `En progreso`; Incremento 3 `Pausado` y sin tocar. Sin apto para producción: la carga de documentos sigue sujeta a DEC-T-002.

### Sesión 2026-12-09 — Incremento 4: visualización interactiva de la malla (MOD-08)

- **Pedido del usuario:** mejorar la legibilidad del diagrama y retirar de la interfaz los campos Plan, Fuente, Vigente desde, Basada en, Observación (lista y detalle) y la columna "Nota de la fuente" de la tabla de prerrequisitos. Los datos siguen registrados y expuestos por la API; solo dejan de mostrarse. Sin cambios en API, migraciones ni relaciones.
- **Datos de prueba en desarrollo:** se registró por la API, con la cuenta Director, una versión de Ingeniería en Sistemas (código provisional `SIS`, 53 materias, 63 relaciones). Fuente: diagrama aportado por el usuario. No está validada como malla oficial.
- **Cambios web:**
  - `componentes/malla/disenoMalla.ts` (nuevo): diseño determinista. Las líneas son ortogonales y solo recorren canales entre columnas y pasillos entre filas, así que no atraviesan tarjetas; cada par se dibuja una sola vez y cada conexión tiene su propio puerto en el borde.
  - `VistaMalla.tsx` reescrito:
    - selección persistente con panel de detalle (clic, toque o Tab; Esc la quita);
    - relaciones entrantes y salientes diferenciadas por trazo y rótulos de texto, con las demás atenuadas, y una casilla "Mostrar todas las conexiones";
    - tarjeta informativa del mouse estable y alcanzable;
    - zoom, ajuste a la pantalla y desplazamiento por arrastre;
    - filtros "Resaltar" (semestre o electivas) y búsqueda, que atenúan sin ocultar.
  - `ModuloMalla.tsx` sin los campos retirados.
  - `index.css`: bloque de la malla reemplazado.
- **Validaciones ejecutadas:**
  - `npm run lint`, `typecheck`, `format:check` y `build` sin errores.
  - `npm test` → **42 pruebas, 0 fallos**; 6 nuevas en `VistaMalla.test.tsx`. Incluyen la comprobación geométrica en una malla sintética de 106 materias con más de 400 relaciones: sin duplicados y sin líneas que crucen tarjetas.
  - Capturas con Edge sin interfaz sobre los datos de desarrollo, usando una página auxiliar temporal que se eliminó después: vista inicial, selección, ajuste y tarjeta informativa.
- **No verificado:** prueba manual con mouse, táctil o lector de pantalla reales; CI (sin commit).
- **Estado de salida:** sin cambios: Incremento 4 `En progreso`; Incremento 3 `Pausado` y sin tocar.

### Sesión 2026-12-09 — planificación documental del Incremento 4

- **Alcance:** se ordenó el futuro trabajo como MOD-08 (malla versionada y visual), MOD-09 (directorio docente activo/cobertura), MOD-06 (oferta por periodo con grupos y sesiones horarias) y MOD-07 (mesas/cursos). Se separa expresamente la malla curricular de la oferta del periodo.
- **Materiales revisados:** el PDF “Maestro de Ofeta 1-2026” ilustra filas materia-grupo-docente y horarios por día, pero contiene códigos de distintas áreas, grupos virtuales, filas incompletas y variaciones de nombres; requiere identificar el alcance y fuente autorizada antes de cargar datos. El CSV “planificacion de horarios.csv” corresponde a una planificación personal por cuadrícula y se usa solo como referencia de UX/calendario, no como oferta institucional.
- **Docentes:** se distingue directorio de docentes activos de postulantes/CV por campañas (MOD-10, Incremento 5). No inferir vínculo laboral desde CV o asignaciones históricas; la carga manual de CV queda bajo el permiso provisional de Dirección y las políticas de DEC-T-002.
- **Decisiones documentadas:** DEC-F-023 y DEC-F-024; RF-17, RF-18 y RF-20 / CU-17, CU-18 y CU-20 mantienen la trazabilidad canónica. La fecha puede sugerir periodo solo desde un catálogo/calendario configurable, no como regla institucional automática.
- **Separación de Incremento 3:** no se modificó código ni ficha FEAT-SOL-001; el directorio de estudiantes y su enlace con solicitudes quedan como dependencia futura a definir después del cierre del Incremento 3.
- **MOD-07:** se revisó un ejemplo visual de comunicado de mesa examinadora compartido por el usuario. La ficha y requisitos ahora contemplan preparar una lista revisable con número/título/fecha de comunicado y materia, docente(s), día/fecha, hora, aula y observación por sesión. La imagen no valida plantilla/canal, autoridad de publicación, significado de docente(s) ni elegibilidad; estudiantes siguen inscribiéndose en CPD. No se copió información personal ni se incorporó el archivo de imagen al repositorio.
- **Validación institucional pendiente:** fuente/versiones de malla, alcance de carreras, semántica de flechas y electivas, periodos oficiales, datos y permisos del directorio docente, oferta virtual DEC-F-010 y fuente/cobertura del maestro de oferta. La carpeta de ejemplos sigue sin seguimiento en Git; revisar/redactar sus datos personales antes de considerar incluir originales en un commit.
- **Estado:** propuesta de planificación documentada; Incremento 4 no iniciado ni aprobado como política institucional. No se modificó código ni se ejecutaron pruebas de software.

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

### Sesión 2026-12-08 — Incremento 3: primer recorrido de solicitudes y casos especiales

- **Verificación previa:** árbol limpio; Incremento 2 en el commit `26ededa`. Antes de editar: `mvnw -B -q verify` → salida 0 (138 pruebas); web `lint`, `typecheck` y `test` (29 pruebas) en verde. El estado del tracker coincide con el código.
- **Alcance ([FEAT-SOL-001](../modules/FEAT_SOL_001_SOLICITUDES_Y_CASOS_ESPECIALES.md); RF-09, RF-10 parcial, RF-11 parcial, RF-12 parcial, RF-14, RF-15, RF-16 parcial, RF-24; CU-09, CU-10 parcial, CU-12, CU-13 parcial, CU-14, CU-15, CU-16 parcial, CU-34):** registro interno de solicitudes; catálogo versionado de requisitos BASE/LOCAL con la versión vigente a la recepción guardada en cada solicitud; observaciones, actuaciones y documentos; derivación y respuesta externa diferenciadas (ámbito `EXTERNO`, resultado literal, evidencia opcional); límite provisional de materias (5) con historial, sin retroactividad, solo para casos especiales y solo como advertencia; cupos de referencia con origen e historial; comparación de todas las solicitudes del periodo por PPA (sin umbral) con cupos, empates señalados y aviso de que no decide.
- **Archivos:** API `solicitudes/` (`SolicitudController`, `SolicitudService`, `CasosEspecialesService`, `SolicitudAdjuntoService`, `EnsambladorSolicitud`, `SolicitudRepositorio`, `SolicitudDtos`, `TipoActuacionSolicitud`), `seguridad/Permiso`, `seguridad/MatrizPermisos`, `config/SecurityConfiguration`, `auditoria/AccionAuditoria`, `correspondencia/AdjuntoService` (solo `nombreSeguro` pasa a público), migración `V4__solicitudes_y_casos_especiales.sql`; pruebas `SolicitudesTests`, `CasosEspecialesTests`, `MigracionV4Tests`, `PruebaIntegracionApi` (auxiliar `auditoriaDeEntidad`). Web: `api/solicitudes.ts`, `api/autenticacion.ts`, `componentes/solicitudes/*`, `componentes/Panel.tsx`, `App.test.tsx`. Documentación: FEAT-SOL-001, este tracker, `SDD_INDEX.md`, `05_USER_ROLES_AND_PERMISSIONS.md` §4.1, `DECISION_REGISTER.md` (DEC-F-003, DEC-F-006, DEC-F-008, DEC-F-011), README raíz y de migraciones.
- **Permisos (matriz §3, sin inventar):** consultar y registrar (incluye derivaciones/respuestas externas, CU-34) para los tres perfiles; comparación para Director y Coordinación ("gestionar y revisar casos"); catálogo de requisitos, límite y cupos solo Director ("parámetros críticos y catálogos globales"; CU-14, CU-16). Nadie registra determinaciones, estados, correcciones ni anulaciones (no implementado).
- **Validaciones ejecutadas (Windows 11, JDK 21.0.7, Node 24.22.3, Docker 29.4.2):**
  - API: `mvnw -B verify` → BUILD SUCCESS, Spotless OK, **162 pruebas, 0 fallos, 0 errores** (24 nuevas: `SolicitudesTests` 17, `CasosEspecialesTests` 6, `MigracionV4Tests` 1).
  - Web: `npm run lint`, `npm run format:check`, `npm run typecheck` sin errores; `npm test` → **32 pruebas, 0 fallos** (3 nuevas); `npm run build` OK.
- **No verificado:** CI (sin commit ni push); recorrido manual en navegador real; aplicación de V4 a la base de desarrollo (se aplicará en el próximo arranque de la API); lector de pantalla.
- **Discrepancias registradas (no resueltas por el agente):** exención CUP/PSA (catálogo de módulos: tipo provisional; especificación §8 y roadmap: tras validar formulario/checklist) → tipo deshabilitado; estados provisionales de la especificación §3.3 frente a DEC-T-005 pendiente → sin estados; CU-16 (Coordinación registra cupos "según proceso") frente a DEC-F-004 → solo Director.
- **Bloqueos pendientes:** determinaciones humanas (RF-13/CU-11; DEC-F-016 y alcance de Coordinación); requisitos obligatorios y verificación por requisito (DEC-F-006); exención CUP/PSA (DEC-F-008); relación trámite–CPD/campus y estados externos (DEC-F-007); estados (DEC-T-005); corrección/anulación de solicitudes; fuente/validador de cupos (DEC-F-004); empates y excepciones (DEC-F-016); categorías y responsable del límite (DEC-F-003); política de archivos (DEC-T-002); validación de la matriz (DEC-F-011). Sin implementar y sin bloqueo de alto impacto: ventanas de recepción y ampliaciones (DEC-F-020).
- **Estado de salida:** `En progreso` — listo para desarrollo y validado en local para el alcance descrito; Incremento 3 **no** completo ni apto para producción.

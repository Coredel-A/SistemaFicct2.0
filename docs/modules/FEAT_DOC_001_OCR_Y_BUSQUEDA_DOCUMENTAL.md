# FEAT-DOC-001 — OCR, revisión humana y búsqueda documental (Incremento 6, MOD-13 y MOD-14)

**Estado:** primer recorrido vertical implementado y validado en local (2026-12-11) e integrado en Correspondencia a pedido del usuario (2026-12-12). **En progreso; no apto para producción.** El importador de informes del CPD está **bloqueado** por falta de muestras autorizadas. Ver §Bloqueos.

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Requisitos | RF-24 (original, metadatos y registro asociado: se reutilizan los adjuntos de correspondencia), RF-25 (OCR con texto separado del original), RF-26 (revisión, corrección, confianza e indexación solo tras validación humana), RF-27 (búsqueda según permisos; aquí, solo sobre texto validado), RF-28 (importación del CPD: **bloqueado**) |
| Casos de uso | CU-24 (procesar y consultar estado), CU-25 (corregir y validar), CU-26 (buscar texto OCR validado), CU-27 (**bloqueado**) |
| Decisiones | DEC-F-005 (el personal revisa los datos antes de confirmarlos), DEC-F-021 (“ANSI”: sin integración), DEC-T-001/ADR-015 (servicio OCR local), DEC-T-002 (formatos, límites, sin purga), DEC-T-003 (cola: ejecutor en proceso, provisional), DEC-F-011 (permisos provisionales), ADR-005 (indexación provisional en PostgreSQL) |
| No funcionales | RNF-03 (autorización en el backend), RNF-06/07 (auditoría), RNF-09 (original inalterado; texto con vínculo y versión), RNF-10 (la caída del OCR no impide la gestión manual), RNF-12 (el servicio OCR solo recibe la copia), RNF-13 (resultado derivado identificado), RNF-15 (sin bloquear la navegación) |
| Aceptación | CA-03.1–CA-03.4 y criterio de salida del Incremento 6 del roadmap; CA-16 para la interfaz |

## Alcance implementado

### Documentos que se pueden procesar

- Solo **adjuntos de correspondencia ya cargados** (MOD-02/MOD-03): ya pasaron la validación de formato y contenido de DEC-T-002 y su acceso está autorizado por `CONSULTAR_CORRESPONDENCIA`.
- Formatos admitidos por el OCR: PDF, JPEG, PNG y TIFF. Las hojas de cálculo (CSV, XLSX, ODS) y los textos (DOCX, ODT) **se rechazan**: no se tratan como texto OCR; su importación corresponde a importadores específicos (bloqueados).
- El POA se lee al momento con `POST /v1/tablas` para sugerir sus datos al Director ([FEAT-INST-001](FEAT_INST_001_POA_Y_MEMORIA_INSTITUCIONAL.md)). Su texto no se guarda ni se puede buscar.
- No se procesan para búsqueda CV de postulantes, documentos del POA, de planificación, de memoria institucional ni de solicitudes (Incremento 3 pausado). Ampliar las fuentes requiere decidir quién puede ver su texto.

### Procesamiento (CU-24, RF-25, RNF-09)

1. Una persona con `PROCESAR_OCR` pide extraer el texto **desde el oficio**: al registrarlo, al adjuntar un documento después (casilla «Extraer el texto para poder buscarlo», sin marcar por defecto) o sobre un adjunto anterior («Extraer texto»). La API comprueba también que pueda consultar el registro de origen.
2. Se crea un procesamiento `PENDIENTE` y la petición responde de inmediato (RNF-15).
3. Un ejecutor en segundo plano (`EN_PROCESO`) lee el original del almacenamiento **solo en lectura**, escribe una **copia de trabajo temporal**, verifica que su SHA-256 coincide con el registrado al cargar el adjunto y envía solo esa copia al servicio OCR local. La copia se borra al terminar.
4. Resultado:
   - `EXTRAIDO`: texto candidato (versión 1, origen «motor») y segmentos por línea con la confianza que informa el motor. **No es información confirmada** ni aparece en la búsqueda.
   - `FALLIDO`: código y mensaje del error (motor no disponible, tiempo agotado, documento ilegible, sin texto reconocible, integridad del original, interrupción por reinicio, cola llena, error interno). Nunca falla en silencio.
5. Con `FALLIDO` se puede volver a procesar (procesamiento nuevo; el anterior se conserva). Con `EXTRAIDO` o `VALIDADO` no se crea otro procesamiento.
6. Si el OCR está deshabilitado en la configuración, la petición se rechaza con un mensaje claro. En todos los casos el oficio y su original siguen disponibles para la gestión manual (RNF-10).

Estados técnicos de un procesamiento (no son estados administrativos): `PENDIENTE → EN_PROCESO → EXTRAIDO → VALIDADO`, o `→ FALLIDO`. Al arrancar la API, los procesamientos `PENDIENTE` o `EN_PROCESO` quedan `FALLIDO` con el código `INTERRUMPIDO` (no hay cola durable, DEC-T-003).

### Revisión y validación (CU-25, RF-26, CA-03)

- Con `REVISAR_OCR`, la persona compara el original con el texto, lo corrige y registra la corrección como **versión nueva** (las anteriores se conservan; solo inserción).
- La corrección exige indicar la versión sobre la que se trabajó: si otra persona registró una versión después, se rechaza (conflicto) en lugar de sobrescribirla.
- **Validar** confirma una versión concreta (la última) y la copia al índice de texto validado. Solo entonces aparece en la búsqueda.
- El texto validado no se corrige: las reglas para corregir un texto ya validado no están definidas (pendiente).
- La confianza se muestra tal como la entrega el motor, ordenando primero los segmentos con menor valor. **No se aplica umbral ni color**: no están aprobados.

### Búsqueda en el texto validado (CU-26, RF-27 parcial, CA-03.2 y CA-03.4)

- **No hay una pantalla propia:** la búsqueda de Correspondencia (`GET /api/correspondencia?texto=`) encuentra oficios por sus datos y por el **texto validado** de sus documentos (sin distinguir mayúsculas ni tildes en el contenido).
- Cada oficio hallado por su contenido indica en qué documento está la coincidencia y muestra un fragmento (`coincidencia`).
- El contenido solo se consulta con `BUSCAR_DOCUMENTOS`, además de `CONSULTAR_CORRESPONDENCIA`. Sin ese permiso se busca solo en los datos del oficio.
- Solo consulta la tabla de texto validado: el texto pendiente, fallido o no validado no puede aparecer.
- Una búsqueda unificada con otros módulos queda para una ficha posterior.

### Permisos (provisionales, DEC-F-011)

| Permiso | Director | Coordinación | Secretaría/Auxiliar | Fundamento |
|---|---|---|---|---|
| `PROCESAR_OCR` (pedir y consultar) | Sí | Sí | Sí | CU-24 «los tres actores según permisos»; Validación del Incremento 4: Secretaría con OCR |
| `REVISAR_OCR` (corregir y validar) | Sí | Sí | Sí | CU-25 «los tres actores autorizados»; fila «Correspondencia y documentos» |
| `BUSCAR_DOCUMENTOS` | Sí | Sí | Sí | Fila «Búsqueda, reportes y exportación» |

Validar un texto confirma que coincide con el original; no aprueba ningún trámite. Con esa interpretación, los permisos son compatibles con la entrevista del 7-dic-2026, que reserva las aprobaciones al Director (DECISION_REGISTER, §Contraste del Incremento 6). Dirección debe confirmarla antes de producción.

Además, cada operación exige poder consultar el registro de origen. No se definió separación de funciones (quien corrige puede validar); queda pendiente de validar con Dirección.

### Auditoría

`OCR_SOLICITADO`, `OCR_RECHAZADO`, `OCR_COMPLETADO`, `OCR_FALLIDO` (actor: proceso automático, sin usuario), `OCR_TEXTO_CORREGIDO`, `OCR_TEXTO_VALIDADO` y `BUSQUEDA_DOCUMENTAL` (una por cada búsqueda con texto en Correspondencia que incluya documentos; sin el texto buscado). La bitácora nunca guarda el contenido del documento ni el texto.

## Arquitectura (ADR-015, provisional para desarrollo)

- `apps/ocr`: servicio Python 3.13 + FastAPI + Tesseract 5 (español) en contenedor. Sin estado ni base de datos; no llama a sistemas externos (el contenedor no tiene bloqueada la salida a Internet, ver ADR-015). Rasteriza PDF con pypdfium2 a 300 ppp y no aplica preprocesamiento OpenCV (no aprobado).
- La API central llama al servicio por HTTP en la red local con un token compartido (`OCR_TOKEN_SERVICIO`); es una medida provisional: la autenticación servicio-a-servicio definitiva sigue pendiente (ADR-001).
- Ejecutor en proceso de la API (1–2 hilos y cola acotada) con estado persistido en PostgreSQL. No hay reintentos automáticos.
- Indexación: tabla de texto validado con `tsvector` en español sin tildes (`unaccent`) e índice GIN en PostgreSQL. Revisable cuando se conozca el volumen (ADR-005).

Configuración: `FICCT_OCR_HABILITADO` (falso por defecto), `FICCT_OCR_URL`, `OCR_TOKEN_SERVICIO`, `FICCT_OCR_TIEMPO_MAXIMO`.

## Importación de informes del CPD (MOD-13, RF-28, CU-27) — bloqueada

No hay muestras autorizadas, formatos, columnas ni catálogo de campos (DEC-F-005, tracker §4). **No se implementa ningún importador ni estructura especulativa.** La entrevista del 7-dic-2026 identifica el informe de **carga horaria** como primer candidato (grupo, materia, docente, horarios y aulas, por carrera), pero no el tipo de archivo. El «Maestro de Oferta 1-2026» tiene columnas parecidas, sin aulas; no se sabe si es ese informe. Para desbloquearlo hace falta:

1. Muestras anonimizadas o ficticias autorizadas por Dirección/CPD de cada tipo de informe.
2. Formato de cada informe (CSV, XLSX, PDF digital o escaneado) y su catálogo de columnas/campos con tipos y significado.
3. Registro de destino de cada dato y quién confirma su incorporación.
4. Reglas de validación, duplicados y corrección.

Principio ya fijado: los informes tabulares se leerán con importadores específicos por formato, nunca como texto OCR; los datos detectados solo serán propuestas hasta que una persona autorizada los confirme.

## Interfaz

El texto de los documentos es parte de la correspondencia: no tiene grupo propio en el menú. Las pantallas existentes de Correspondencia (patrones P1, P2 y formulario) conservan su estructura; aquí se describe lo que se añade.

### Dentro de Correspondencia — `/correspondencia`, `/nuevo`, `/:id`

- **Usuario y tarea principal:** los tres perfiles; registrar el oficio y su documento en un solo paso, y encontrarlo después por lo que dice.
- **Registrar oficio y reiterativa:** al final del formulario, un documento opcional. Si es PDF o imagen, aparece la casilla «Extraer el texto para poder buscarlo». Solo se admite un documento en el alta; los demás se adjuntan desde el oficio. En el celular, el selector acepta imágenes para que el sistema pueda ofrecer la cámara.
- **Oficio:** cada documento muestra el estado de su texto y el paso siguiente («Revisar texto», «Ver texto», «Ver el motivo») o «Extraer texto» si aún no se pidió. El estado se actualiza solo mientras se procesa.
- **Lista:** botón secundario «Textos por revisar (N)»; bajo el asunto, el documento y el fragmento donde está lo buscado.
- **Estados propios:** archivo no admitido o demasiado grande (no deja enviar); OCR deshabilitado (el documento se guarda igual). Si el oficio se registró pero falló su documento o la extracción, se abre el oficio con un aviso que lo explica, para no registrarlo dos veces. Si el OCR no responde, el oficio y sus originales siguen disponibles.
- **Componentes:** `CampoDocumento` (compartido por el alta y el panel «Adjuntar documento»), `TextoDocumento`, `Fragmento`, `Etiqueta`, `Campo`, `CajonFormulario`, `TablaDatos`.

### Textos de documentos — `/correspondencia/textos`

- **Usuario y tarea principal:** saber qué textos esperan revisión o fallaron. Se llega desde «Textos por revisar».
- **Volumen esperado:** por confirmar; decenas por mes. Listado paginado de 20.
- **Patrón:** P1 (bandeja). Sin acción principal: la extracción se pide desde cada oficio.
- **Estructura:** migas; aclaración permanente (el texto no es oficial hasta validarse); filtro por estado; tabla: documento, oficio, estado, solicitado (fecha y persona).
- **Componentes:** `EncabezadoPagina`, `BarraFiltros`, `TablaDatos`, `Paginacion`, `Etiqueta`, `EstadoVacio`, `MensajeError`.

### Revisión de un texto — `/correspondencia/textos/:id`

- **Usuario y tarea principal:** comparar el original con el texto, corregirlo y validarlo.
- **Volumen esperado:** un documento; hasta 50 páginas; cientos de segmentos.
- **Patrón:** P6 (revisión asistida).
- **Estructura:** migas y título con el nombre del documento y su estado; aclaración de resultado derivado; dos columnas (a 420 px, una debajo de otra): original (imagen con acercar, alejar y girar; PDF con el visor del navegador; TIFF solo descarga) y texto editable; debajo, segmentos con menor confianza e historial de versiones.
- **Acción principal y secundarias:** «Validar texto» (con confirmación; deshabilitado con la razón si hay cambios sin registrar). Secundarias: «Registrar corrección», «Volver a procesar» (solo si falló), enlace al oficio.
- **Estados propios:** en proceso (consulta periódica, sin bloquear; se puede salir); fallido (mensaje real y aviso de que la gestión manual sigue disponible); validado (solo lectura); sin permiso de revisión (solo lectura).
- **Componentes:** `EncabezadoPagina`, `Etiqueta`, `Datos`, `Campo`, `Confirmacion` (`useConfirmacion`), `useAvisoCambios`, `LineaDeTiempo`, `MensajeError`, `useNotificar`.
- **Excepciones:** el visor de PDF es el del navegador (sus controles de zoom y giro); el giro y el acercamiento propios solo aplican a imágenes.

## Pruebas

| Criterio | Evidencia |
|---|---|
| Original intacto y texto asociado al adjunto correcto | `OcrTests`: la copia se altera y el original no cambia; SHA-256 comprobado también en el recorrido con navegador |
| Estados y errores visibles | `OcrTests`, `MotorOcrHttpTests`, `OcrDeshabilitadoTests` y pruebas de `apps/ocr` |
| Texto no validado fuera de la búsqueda | `OcrTests` y recorrido con navegador |
| Autorización en el backend para procesar, revisar y buscar | `OcrTests`: tres perfiles, sin sesión y autoridades limitadas en el servicio |
| Confirmación humana de datos importados | No aplica: no hay importador |
| Interfaz (CA-16) | `TextosCorrespondencia.test.tsx` y recorrido a 1366 y 420 px |

Comandos, resultados y lo no verificado: tracker, sesiones del 2026-12-11 y 2026-12-12 del Incremento 6.

## Bloqueos y decisiones pendientes

- Importador del CPD (ver arriba).
- Producción: OCR deshabilitado por defecto; carga de documentos sujeta a DEC-T-002 y a la primera prueba de restauración. Sin purga automática del texto ni de los originales.
- Cola durable, reintentos e idempotencia (DEC-T-003); autenticación servicio-a-servicio (ADR-001); despliegue del servicio OCR fuera de desarrollo.
- Corrección de un texto ya validado; separación de funciones entre quien corrige y quien valida. La conservación del texto sigue la de la correspondencia: sin plazo de eliminación ni purga (DEC-T-002).
- Umbral o colores de confianza (no aprobados).
- Proponer los datos del oficio (asunto, fecha, remitente) a partir del texto extraído: aplazado hasta contar con cartas reales autorizadas para evaluarlo.
- Ampliar el OCR a otras fuentes documentales y una búsqueda unificada por campos.

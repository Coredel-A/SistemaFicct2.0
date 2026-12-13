# FEAT-INST-001 — POA y memoria institucional (Incremento 5, MOD-11 y MOD-12)

**Estado:** implementado en desarrollo el 2026-12-11 con las definiciones de la Validación del Incremento 5 ([registro de decisiones](../decisions/DECISION_REGISTER.md)). No es apto para producción hasta la primera prueba de restauración ([RESPALDOS_Y_RESTAURACION](../operations/RESPALDOS_Y_RESTAURACION.md)).

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Requisitos | RF-22 (POA aprobados, actividades, ejecución y comparación) y RF-23 (titulados, actas, trabajos de grado, investigación, pasantías, trabajo dirigido, eventos, asistentes y certificados) |
| Casos de uso | CU-22 y CU-23 |
| Decisiones | Validación del Incremento 5 y ajustes al implementar; DEC-T-002 (PDF, límites y carga) |
| No funcionales | RNF-06 y RNF-07 (auditoría), RNF-08 (montos del POA solo para el Director) |

## POA (MOD-11)

Otra unidad elabora el POA; la Dirección lo recibe, lo firma y lo guarda aquí. El sistema no planifica ni calcula el POA: lee el documento, guarda los datos comprobados y los compara entre años.

- **Documentos:**
  - Dos tipos de PDF por gestión: **digital** (el archivo entregado) y **firmado** (el escaneo con firmas). Para registrar hace falta al menos uno; el otro puede agregarse después.
  - Un documento nuevo del mismo tipo se suma y se muestra el último. Ninguno se reemplaza ni se borra.
- **Lectura (`POST /api/poa/lectura`):**
  - Si el PDF tiene texto, se usa ese texto. Si es un escaneo, se lee con el servicio OCR local (`POST /v1/tablas`, hasta 30 páginas).
  - Se buscan el año, el presupuesto total, la tabla de actividades (código, actividad, indicador, meta, responsable y presupuesto) y la tabla de partidas de gasto.
  - Las columnas se reconocen por su encabezado y la tabla debe tener líneas dibujadas.
  - La lectura no guarda nada. El Director comprueba los datos junto al PDF, los corrige y registra. También puede escribirlos a mano si el OCR está deshabilitado o no reconoce el documento.
- **Gestión:**
  - Campos: año único, presupuesto total, observación opcional, actividades y partidas de gasto opcionales.
  - De cada actividad son obligatorios la descripción y el presupuesto. El código, el indicador, la meta y el responsable son opcionales.
  - La gestión se registra completa y sus datos no se modifican.
- **Avance:**
  - Por actividad: fecha de corte, porcentaje de avance físico, monto ejecutado acumulado, estado (pendiente, en curso o cumplida), observación y PDF opcional.
  - Cada avance se agrega al historial y el último es el vigente.
- **Análisis (`GET /api/poa/reporte`):**
  - Por gestión: presupuesto total, asignado y ejecutado, porcentaje de ejecución, avance físico promedio, y actividades cumplidas, en curso y pendientes.
  - Entre gestiones: cambio del presupuesto, actividad que concentra más, mayor cambio, actividades nuevas o retiradas y actividades que no llegaron a cumplirse.
  - Una actividad se reconoce en otro año solo si tiene el mismo nombre.
  - Describe lo registrado. No hay pronósticos (DEC-T-006).
- **Acceso:**
  - Los tres perfiles consultan.
  - Solo el Director ve montos, partidas y documentos (permiso `VER_MONTOS_POA`); para los demás la API no los devuelve.
  - Solo el Director lee documentos, registra la gestión, agrega documentos y registra avances.
- **Auditoría:** quedan registradas la lectura y la incorporación de cada documento, además del registro y los avances.

## Memoria institucional (MOD-12)

- **Titulados:**
  - Campos: estudiante (nombre y registro), modalidad, fecha de defensa, nota final (0–100), acta en PDF obligatoria y observación.
  - Un registro universitario se titula una sola vez.
  - El número de título en provisión se agrega después, una sola vez.
  - Hay un resumen por año y modalidad (2021–2026 por defecto).
- **Trabajos de grado e investigaciones:**
  - Campos: título, tipo, estudiante (obligatorio salvo en investigación docente), tutor del directorio docente, línea de investigación y fecha de registro.
  - Estados: EN_CURSO → CONCLUIDO o CANCELADO.
- **Pasantías y trabajo dirigido:**
  - Campos: tipo, estudiante, empresa de destino, fecha de solicitud y carta de solicitud en PDF.
  - Estados:
    - SOLICITADA → CARTA_ENVIADA, con la carta del Director en PDF;
    - CARTA_ENVIADA → ACEPTADA_POR_EMPRESA o RECHAZADA_POR_EMPRESA, con la respuesta opcional;
    - ACEPTADA_POR_EMPRESA → CON_VISTO_BUENO, solo el Director.
- **Eventos:**
  - Campos: nombre, tipo, fechas, lugar o enlace, expositor y participantes estimados.
  - Asistentes registrados por el personal (nombre, registro opcional, correo y celular opcional), sin correos repetidos en el mismo evento.
  - Documentos: lista de asistencia y certificados en PDF; un certificado puede vincularse a un asistente.
  - Indicador de eventos por mes frente a la meta configurable (`ficct.memoria.meta-eventos-mes`, 2).
  - No se envían certificados.
- **Acceso:**
  - Los tres perfiles registran y consultan.
  - El visto bueno de pasantías es del Director (`DAR_VISTO_BUENO_PASANTIAS`).
- **Solo inserción:** la base de datos rechaza modificar o borrar; los cambios de estado se agregan.

## Interfaz

### POA

- **Usuario y tarea principal:**
  - El Director sube el POA que recibió, comprueba lo leído y ve cómo cambia entre años.
  - Coordinación y Secretaría consultan las actividades y su avance.
  - Pregunta principal: ¿qué dice el POA de este año y qué cambió frente a los anteriores?
- **Volumen esperado:** una gestión por año (decenas en total) y por confirmar actividades por gestión (estimado: decenas).
- **Patrón:** P1 para el análisis, P6 para comprobar la lectura junto al original y P2 para el detalle.
- **Estructura:**
  - Análisis (entrada del módulo): indicadores de la última gestión, «Lo más destacado», gráficos de presupuesto, avance y partidas, comparación por gestión y actividades a lo largo de los años. Con más de cinco gestiones aparece un selector de periodo.
  - Registrar POA: documento, datos leídos y PDF a la vista mientras se comprueba. La suma de actividades y partidas se compara con el total.
  - Detalle: indicadores y pestañas Actividades, Distribución y Documentos.
- **Acción principal:**
  - Análisis: «Registrar POA», en página propia.
  - Detalle: «Registrar avance» por actividad, en cajón.
- **Acciones secundarias:** «Historial» de cada actividad, y descargar o agregar documentos.
- **Gráficos:** propios, en HTML y CSS. Dos colores comprobados para daltonismo, leyenda, cifra sobre la barra y detalle con cursor o teclado. Cada gráfico tiene su tabla equivalente.
- **Estados propios:** sin POA registrados; documento no reconocido; lectura deshabilitada u ocupada; gestión sin avances; sin montos para quien no es Director, con una nota que lo explica.
- **Componentes comunes:** EncabezadoPagina, TablaDatos, Indicador, Pestanas, Etiqueta, CajonFormulario, Campo, Cajon y EstadoVacio.
- **Excepciones:** ninguna.

### Memoria institucional

- **Usuario y tarea principal:**
  - Secretaría y Coordinación registran titulados, trabajos, pasantías y eventos.
  - El Director da el visto bueno a las pasantías y consulta estadísticas.
- **Volumen esperado:**
  - Cientos de titulados en la serie 2021–2026.
  - Decenas de trabajos, pasantías y eventos por año.
  - Decenas a cientos de asistentes por evento.
- **Patrón:** P1 por área en pestañas, y P2 en el detalle de pasantías y eventos.
- **Estructura:**
  - Una entrada «Memoria institucional» con pestañas: Titulados, Trabajos de grado, Pasantías y Eventos.
  - Cada pestaña tiene búsqueda, una tabla paginada y su acción de registro.
  - Titulados suma un resumen por año y modalidad.
  - Eventos suma el indicador del mes frente a la meta.
  - Detalle de pasantía: estados como historial, documentos y la acción del paso siguiente.
  - Detalle de evento: datos, asistentes paginados y documentos.
- **Acción principal:**
  - Lista: «Registrar …» de la pestaña, en cajón (seis campos como máximo).
  - Detalle: el paso siguiente (pasantía) o «Registrar asistente» (evento).
- **Acciones secundarias:**
  - Titulados: «Registrar número de título».
  - Eventos: «Adjuntar documento».
  - Trabajos: «Registrar estado».
- **Estados propios:**
  - Pasantía esperando el visto bueno, que solo el Director registra.
  - Evento sin asistentes.
- **Componentes comunes:** Pestanas, EncabezadoPagina, TablaDatos, Paginacion, CajonFormulario, Campo, Datos, Etiqueta, BuscadorDocentes (tutor) e Indicador.
- **Excepciones:** ninguna.

## Fuera de alcance o pendiente

- El formulario o QR que llenarían los propios asistentes necesita una página pública sin cuenta, que el alcance actual no prevé.
- Enlace con el registro central de estudiantes, cuando exista (Incremento 3).
- Reformulación o corrección de un POA ya registrado.
- Formato real del POA de la carrera: no se dispone de ninguno. La lectura se preparó con los formularios de muestra de un POA público de otra institución y se probó solo con documentos ficticios.
- Tablas sin líneas dibujadas: no se reconocen y los datos se escriben a mano.
- Búsqueda por texto dentro del POA: su texto no se guarda.
- Envío de certificados.
- Carga en producción, que depende de la primera prueba de restauración.

## Pruebas

- API: `PoaTests`, `LecturaPoaTests`, `LectorPoaTests` y `MemoriaInstitucionalTests` (8): matriz, registro y avances del POA, montos y PDF ocultos para Coordinación y Secretaría, gestión duplicada, lectura que no guarda nada, dos tipos de documento, partidas y reporte sin montos, titulados (acta obligatoria, duplicado, número de título una vez, resumen), trabajos (estudiante requerido salvo investigación docente, estados), pasantías (flujo, carta del Director obligatoria, visto bueno solo del Director), eventos (asistente único por correo, certificado vinculado a un asistente, meta mensual) y solo inserción.
- Servicio OCR: `tests/test_tablas.py`.
- Web: `ModuloPoa.test.tsx` (8) y `ModuloMemoria.test.tsx` (5).
- Datos ficticios para probar: `datos-prueba/poa` (ver el [README](../../README.md)).
- CA-16 del POA (2026-12-12): recorrido en Chrome como Director y Secretaría a 1366 px, y como Director a 420 px, con lectura real de un PDF digital y de un escaneo ficticios. Cumple.
- CA-16 inicial: revisión en navegador como Coordinación y Secretaría, a 1366 y 420 px, con datos ficticios.

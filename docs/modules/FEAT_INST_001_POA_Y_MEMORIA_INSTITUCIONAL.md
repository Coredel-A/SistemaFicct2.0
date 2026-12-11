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

- **Gestión:**
  - Campos: año único, presupuesto total, PDF oficial de respaldo y observación opcional, más sus actividades.
  - Cada actividad lleva descripción, meta y presupuesto asignado.
  - La gestión se registra completa y no se modifica.
- **Avance:**
  - Por actividad: fecha de corte, porcentaje de avance físico, monto ejecutado acumulado, estado (pendiente, en curso o cumplida), observación y PDF opcional.
  - Cada avance se agrega al historial y el último es el vigente.
- **Comparación:**
  - Por gestión: presupuesto total, asignado y ejecutado, porcentaje de ejecución, avance físico promedio, y actividades cumplidas, en curso y pendientes.
  - El sistema no calcula ni reemplaza la contabilidad.
- **Acceso:**
  - Los tres perfiles consultan.
  - Solo el Director ve montos y el PDF (permiso `VER_MONTOS_POA`); para los demás la API devuelve los montos vacíos.
  - Solo el Director registra la gestión y los avances.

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
  - El Director carga el POA firmado de cada gestión y registra su avance.
  - Coordinación y Secretaría consultan las actividades.
  - Pregunta principal: ¿cómo va la gestión y cómo se compara con las anteriores?
- **Volumen esperado:** una gestión por año (decenas en total) y por confirmar actividades por gestión (estimado: decenas).
- **Patrón:** P1, con la comparación como tabla principal, y P2 para el detalle de la gestión.
- **Estructura:**
  - Lista: encabezado con «Registrar POA» y una tabla comparativa por año, con columnas de montos solo para el Director.
  - Detalle: encabezado con indicadores (actividades, cumplidas, avance promedio y ejecución para el Director), tabla de actividades con su avance vigente y datos del registro con el PDF al lado.
- **Acción principal:**
  - Lista: «Registrar POA», en página propia porque lleva actividades.
  - Detalle: «Registrar avance» por actividad, en cajón.
- **Acción secundaria:** «Historial» de cada actividad, en cajón.
- **Estados propios:** sin montos para quien no es Director, con una nota que lo explica.
- **Componentes comunes:** EncabezadoPagina, TablaDatos, Indicador, Datos, Etiqueta, CajonFormulario, Campo, Cajon y EstadoVacio.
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
- Reformulación de un POA dentro de la misma gestión.
- Envío de certificados.
- Carga en producción, que depende de la primera prueba de restauración.

## Pruebas

- API: `PoaTests` (4) y `MemoriaInstitucionalTests` (8): matriz, registro y avances del POA, montos y PDF ocultos para Coordinación y Secretaría, gestión duplicada, titulados (acta obligatoria, duplicado, número de título una vez, resumen), trabajos (estudiante requerido salvo investigación docente, estados), pasantías (flujo, carta del Director obligatoria, visto bueno solo del Director), eventos (asistente único por correo, certificado vinculado a un asistente, meta mensual) y solo inserción.
- Web: `ModuloPoa.test.tsx` (3) y `ModuloMemoria.test.tsx` (5).
- CA-16: revisión en navegador como Coordinación y Secretaría, a 1366 y 420 px, con datos ficticios.

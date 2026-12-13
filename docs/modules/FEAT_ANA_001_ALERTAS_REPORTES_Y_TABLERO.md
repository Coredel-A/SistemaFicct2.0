# FEAT-ANA-001 — Alertas, reportes y tablero (Incremento 7, MOD-15 y MOD-16)

**Estado:** especificada el 2026-12-13 para desarrollo. Base provisional: no es una política aprobada ni autoriza producción. El avance real está en el [tracker](../execution/IMPLEMENTATION_TRACKER.md).

Esta ficha sustituye, para el Incremento 7, a la ficha heredada `MOD_06_ANALITICA_Y_ALERTAS.md` y a las rutas `/dashboard` y `/alertas` de `02_API_CONTRACTS.md`, que son borradores con umbrales y colores sin aprobar.

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Requisitos | RF-08 y RF-29 (alertas y su atención), RF-33 (reportes, exportaciones y tablero), RF-30 (estimaciones; **bloqueado**) |
| Casos de uso | CU-07, CU-28, CU-30; CU-29 solo informa el bloqueo |
| Decisiones | DEC-F-025 (alcance), DEC-T-006 (**pendiente**), DEC-F-011 (permisos provisionales), DEC-F-015 (seguimiento por oficio), §Definiciones para cerrar el Incremento 4 (capacidad mayor que el «freno»), §Validación del Incremento 5 (quién ve los montos del POA) |
| No funcionales | RNF-06 y RNF-07 (auditoría), RNF-08 (montos del POA), RNF-13 (resultados derivados) |

## Alertas

Una alerta se calcula al consultarla con los datos del momento. No se guarda, no cambia el registro de origen, no decide y no envía nada fuera del sistema.

### Reglas incluidas

| Regla | Condición | Origen de la regla | Exige consultar |
|---|---|---|---|
| Seguimiento vencido | Oficio no anulado, con fecha de seguimiento alcanzada y sin respuesta registrada | Confirmada: DEC-F-015, RF-08. Es la misma condición de la bandeja de correspondencia | Correspondencia |
| Solicitudes sin resultado con la recepción cerrada | Temporada con la recepción cerrada y solicitudes recibidas o en revisión | Roadmap, Incremento 7 («trámites pendientes»). Usa las fechas y situaciones ya implementadas; **no fija un plazo** de resolución. **Por confirmar** con Dirección | Solicitudes |
| Capacidad mayor que el límite de aviso | Última versión de la oferta de un periodo que no está cerrado, con grupos por encima del límite configurado y sin la aprobación del Vicedecano | Definición aprobada el 2026-12-11. Es la misma advertencia de la oferta | Oferta |

### Reglas que no se incluyen

- **Derivaciones externas sin respuesta:** no hay un plazo aprobado. Se cuentan en el tablero, sin alerta.
- **Coberturas por terminar o sin reemplazo:** el aviso usa 15 días, un supuesto técnico sin validar, y DEC-F-018 es provisional. Cobertura docente mantiene sus propias advertencias.
- **Grupos sin docente u horario:** son advertencias de la oferta y se ven allí.
- **Meta de eventos por mes:** es una referencia de la memoria institucional, no un incumplimiento.
- **Prioridad, colores o semáforos:** sin criterio aprobado. El orden es la fecha del hecho, de la más antigua a la más reciente.

### Qué muestra cada alerta

Motivo, datos usados, fuente, periodo, fecha del hecho, momento del cálculo, limitaciones y enlace al registro. No incluye nombres de personas ni el asunto del oficio.

### Atención humana

- Quien puede operar el registro de origen marca la alerta como **atendida** con una nota obligatoria, o la devuelve a **pendiente** con otra nota. Cada anotación conserva autor, fecha y el motivo mostrado en ese momento. Es de solo inserción.
- Atender no resuelve el registro. La alerta sigue a la vista como atendida mientras la condición exista y desaparece cuando deja de cumplirse.
- La atención vale para una condición concreta. Si cambia la fecha de seguimiento, la fecha de cierre o la versión de la oferta, la alerta vuelve a estar pendiente.
- No se puede atender una alerta que ya no se cumple.

## Reportes y tablero

El tablero y los reportes usan las mismas cifras, calculadas por el servidor por **área**. Cada área informa su fuente, el periodo, el último registro considerado y el momento del cálculo.

| Área | Cifras | Filtro | Fuente |
|---|---|---|---|
| Correspondencia | Oficios registrados, recibidos, emitidos, sin respuesta registrada y con seguimiento vencido; registrados por mes | Fecha de registro | Correspondencia, sin anulados |
| Trámites | Solicitudes, sin resultado registrado y situación por tipo de trámite | Periodo académico | Temporadas de recepción, sin anuladas |
| Oferta | Grupos, materias con grupos, capacidad planificada, grupos con capacidad registrada; detalle por semestre | Periodo de la oferta | Última versión registrada de la oferta del periodo |
| POA | Actividades, con avance registrado, avance físico promedio y actividades por estado; **montos solo para Dirección** | Gestión | POA |
| Eventos | Eventos y asistentes registrados; eventos por mes | Fecha de inicio | Memoria institucional |
| Alertas | Pendientes y atendidas por regla | Ninguno (momento del cálculo) | Reglas de esta ficha |

Reglas de presentación:

- **Dato ausente no es cero.** Sin registros en el periodo, el área lo dice y las cifras van vacías. La capacidad planificada va vacía si ningún grupo la tiene registrada; si solo algunos la tienen, se indica cuántos y se avisa que la suma está incompleta.
- Los meses empiezan en el primero con registros: antes no hay ceros que informar.
- La capacidad es planificada. No es matrícula ni demanda; el sistema no tiene ninguna de las dos.
- «Sin respuesta registrada» no significa que el oficio la necesite.
- El avance promedio del POA cuenta como 0 % las actividades sin avance, igual que el módulo del POA, y se aclara.
- No se incluyen CV, postulantes, nombres, notas ni otros datos personales.

**Exportación:** CSV por área, con los mismos filtros y permisos. Cada fila lleva periodo, fuente, último registro y momento del cálculo. Se separa con punto y coma y usa coma decimal, para abrirlo en una hoja de cálculo en español. Un dato ausente va como «sin datos». Cada exportación queda en la auditoría.

## Estimaciones de demanda (RF-30, CU-29): bloqueadas

No se emite ninguna predicción. La [evaluación de datos](../ai/EVALUACION_DATOS_PREDICCION.md) concluye que no hay variable que predecir ni historial para evaluarla, y DEC-T-006 sigue pendiente. El sistema informa a Dirección y Coordinación el inventario de datos y lo que falta.

## Permisos (provisionales, DEC-F-011)

| Permiso | Director | Coordinación | Secretaría | Origen |
|---|---|---|---|---|
| `CONSULTAR_ALERTAS` y `ATENDER_ALERTAS` | Sí | Sí | Sí | CU-28 |
| `CONSULTAR_REPORTES` y `EXPORTAR_REPORTES` | Sí | Sí | Sí | CU-30; fila «Búsqueda, reportes y exportación» |
| `CONSULTAR_ESTIMACIONES` | Sí | Sí | No | CU-29 |

Además, cada regla y cada área exigen el permiso de consulta de su fuente, y atender exige el de operarla: registrar correspondencia, revisar solicitudes o registrar la oferta. Por eso Secretaría solo atiende alertas de correspondencia. Los montos del POA exigen `VER_MONTOS_POA`. Todo se comprueba en el servidor.

**Diferencia encontrada:** la tabla de [roles](../05_USER_ROLES_AND_PERMISSIONS.md) §3 no da acceso al POA a Secretaría, pero la validación del usuario del 2026-12-11 sí, sin montos. Se sigue el registro de decisiones.

## API

| Ruta | Uso |
|---|---|
| `GET /api/alertas` | Alertas que la persona puede ver y las reglas evaluadas |
| `POST /api/alertas/atenciones` | Registrar una atención |
| `GET /api/reportes/opciones` | Áreas permitidas y valores de los filtros |
| `GET /api/reportes/{area}` | Cifras y tablas de un área |
| `GET /api/reportes/{area}/csv` | Exportación |
| `GET /api/reportes/estimaciones` | Inventario y motivos del bloqueo |

Filtros: `desde`, `hasta`, `periodo` y `gestion`, según el área. Sin fechas, se usa el año en curso; sin periodo, todos en trámites y el último registrado en la oferta; sin gestión, la más reciente.

## Interfaz

### Tablero (`/tablero`)

- **Usuario y tarea principal:** Dirección y Coordinación ven de una mirada cómo va la carrera y qué falta; Secretaría, el estado de sus bandejas.
- **Volumen esperado:** seis áreas, con hasta doce meses por gráfico en el uso normal.
- **Patrón:** P5, con gráficos según §4.8.
- **Estructura:** encabezado; una fila de filtros con el área a la que afecta cada uno; alertas pendientes; y una tarjeta por área con dos a cuatro cifras, un gráfico si responde una pregunta, y al pie periodo, fuente y último registro.
- **Acción principal:** «Ver reporte» de un área. Secundaria: cambiar filtros, que quedan en la dirección.
- **Estados propios:** cada tarjeta carga, falla y se reintenta sola; «sin registros en el periodo» y «datos incompletos» tienen su propio aviso; una cifra ausente se muestra como «Sin datos».
- **Componentes:** `EncabezadoPagina`, `Campo`, `EstadoVacio`, `GraficoColumnas` y `GraficoBarras`. Nuevos: tarjeta de área y línea de origen.

### Reportes (`/reportes/:area`)

- **Usuario y tarea principal:** obtener las cifras de un área con su respaldo y exportarlas.
- **Patrón:** P1 simplificado: elegir área y filtros, revisar y exportar.
- **Estructura:** encabezado, pestañas de área, filtros de esa área, origen con «Exportar CSV», cifras en tabla y tablas de detalle. Es también la tabla equivalente de los gráficos del tablero.
- **Estados propios:** sin registros no hay nada que exportar y el botón se deshabilita.

### Alertas (`/alertas`)

- **Usuario y tarea principal:** revisar qué requiere atención y dejar constancia de lo hecho.
- **Volumen esperado:** decenas; se muestran 20 por página.
- **Patrón:** P7.
- **Estructura:** filtros por situación y regla; lista de alertas pendientes desde la más antigua; el detalle se abre en un panel lateral con motivo, datos usados, fuente, periodo, límites, enlace al registro, historial de atención y formulario.
- **Acción principal:** «Registrar atención». Secundaria: abrir el registro.
- **Estados propios:** sin alertas pendientes; alerta que dejó de cumplirse al atenderla; y, al pie, qué reglas se revisan y las estimaciones no disponibles con su razón.
- **Componentes:** `Cajon`, `Etiqueta`, `LineaDeTiempo`, `Datos` y `Paginacion`.

### Excepciones a los estándares

Ninguna. La aclaración de que las alertas son consultivas aparece una vez por pantalla.

## Criterios de aceptación

1. Una alerta muestra motivo, fuente, periodo, cálculo, datos usados y límites, y enlaza a su registro.
2. Atender una alerta no modifica el registro de origen y queda con autor, fecha y nota.
3. Cada perfil recibe solo las reglas y áreas de sus permisos; una petición directa sin permiso se rechaza.
4. Los montos del POA no llegan a Coordinación ni a Secretaría, tampoco en el CSV.
5. Sin datos no hay ceros: ni en la API, ni en pantalla, ni en el CSV.
6. Cada cifra exportada lleva periodo y fuente.
7. No se muestra ninguna estimación de demanda.
8. Cumple CA-16.

## Pendientes de validación

- Regla de solicitudes sin resultado con la recepción cerrada, y cualquier plazo o prioridad.
- Permisos de atención y exportación por perfil (DEC-F-011).
- Métricas, periodos y formato de exportación que necesita la Dirección.
- Todo lo indicado en DEC-T-006 para emitir estimaciones.
- Objetivos de rendimiento con volumen representativo (RNF-14).

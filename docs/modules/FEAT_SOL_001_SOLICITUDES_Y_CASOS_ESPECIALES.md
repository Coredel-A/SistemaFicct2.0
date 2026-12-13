# FEAT-SOL-001: Solicitudes estudiantiles y casos especiales académicos

**Versión:** 0.4 (2026-12-12; el documento que autoriza una temporada se adjunta y es opcional; el resto, como en la 0.3)
**Estado:** implementado con reglas provisionales; ver «Estado» al final. **No apto para producción.** No constituye normativa institucional.
**Módulos:** MOD-04 (solicitudes y trámites estudiantiles) y MOD-05 (casos especiales académicos y parámetros), según [MODULE_CATALOG.md](../MODULE_CATALOG.md).
**RF relacionados:** RF-09, RF-10, RF-11, RF-12, RF-13, RF-14, RF-15, RF-24, RF-25 (parcial: lectura para llenar el formulario), RF-06 (parcial: evidencia con correspondencia).
**CU relacionados:** CU-09, CU-10, CU-11, CU-12, CU-13, CU-14, CU-15, CU-34; CU-24 (parcial). CU-16 queda fuera: los cupos no se registran.
**Decisiones aplicadas:** DEC-F-001, DEC-F-002, DEC-F-003, DEC-F-004, DEC-F-006, DEC-F-007, DEC-F-008, DEC-F-011, DEC-F-016, DEC-F-020, DEC-F-022, DEC-T-002, DEC-T-005 en [DECISION_REGISTER.md](../decisions/DECISION_REGISTER.md), con el contraste de las entrevistas y la definición del usuario sobre temporadas, ambos del 2026-12-12.

## Objetivo

Recibir los documentos de los estudiantes dentro de una temporada, llenar sus datos con ayuda de la lectura automática, dar a las autoridades una lista ordenada y filtrable para deliberar, y guardar lo que ellas resuelven. El sistema no decide: no admite, rechaza ni asigna cupos.

## Flujo

1. **Temporada.** El Director o Coordinación abre una temporada para un trámite y periodo, con sus fechas.
2. **Recepción.** El estudiante deja sus documentos (hojas sueltas o un solo PDF). El personal los sube, el sistema lee lo que puede y una persona lo comprueba y registra.
3. **Revisión.** El Director y Coordinación ven la lista, del PPA más alto al más bajo, y verifican los requisitos.
4. **Resultado.** Las autoridades miran fuera del sistema si hay cupo en el grupo pedido. El Director registra si se aprobó, rechazó u observó.
5. **Cierre.** El trámite se finaliza.

## Alcance

1. **Temporadas (CU-13).** Una por trámite y periodo. La abren el Director o Coordinación, que pueden adjuntar en PDF el documento que autoriza las fechas; es opcional. La autoridad firmante y la observación no se piden (definido por el usuario el 2026-12-12). Las ampliaciones y correcciones se agregan y las fechas anteriores se conservan. Está próxima, abierta o cerrada según el día.
2. **Solo se recibe con la temporada abierta.** Fuera de fecha, o sin temporada, la solicitud no se registra. Para recibir más hay que ampliar el plazo. La fecha de recepción debe estar dentro de la temporada, también al corregirla.
3. **Registro (CU-09).** Estudiante, registro, PPA, fecha y lo solicitado; materias y grupo en casos especiales; procedencia en cambio de residencia. El PPA es opcional y se acepta en todos los trámites. El trámite y el periodo los da la temporada.
4. **Documentos.** Varios por solicitud, elegidos a la vez o por tandas, sin un número máximo; rigen los límites de tamaño de DEC-T-002. Si uno no se puede guardar, la solicitud se conserva y se indica cuál falta.
5. **Lectura de documentos (CU-24).** Opcional, a pedido de la persona. Ver la sección siguiente.
6. **Requisitos (CU-10, CU-13).** Listas por trámite, de origen universitario o de la Dirección. En cada solicitud se anota qué cumple, qué falta y qué no aplica. Que falte un requisito **avisa, no bloquea**. Una lista nueva no cambia lo ya recibido.
7. **Lista de la temporada (CU-12, CU-15).** Se ordena por PPA (de mayor a menor al abrirla) o por fecha, y se filtra por texto, situación y requisitos completos. Quien no tiene PPA aparece al final. El orden no decide nada.
8. **Estados.** Recibida → En revisión → Observada, Aprobada o Rechazada → Finalizada. Se deducen del historial. Una observada puede volver a revisión. Se puede pasar a revisión una solicitud o todas las recibidas de la temporada.
9. **Resultado (CU-11).** El Director registra lo resuelto, con fecha, autoridades, motivo (obligatorio si se rechaza u observa) y evidencia. Puede hacerlo desde la lista, uno tras otro. Registrar otro conserva los anteriores.
10. **Seguimiento (CU-34).** Observaciones, actuaciones, derivaciones y respuestas externas. Quedan en el historial y no cambian el estado.
11. **Corrección y anulación.** Corregir exige motivo y guarda el valor anterior. Anular conserva todo y deja la solicitud de solo lectura.
12. **Límite de materias (CU-14).** 5, provisional y con historial, solo en casos especiales. Superarlo solo avisa.

**Fuera del sistema:** los cupos. Son información interna que la Dirección consulta por su cuenta; el sistema no los pide, muestra ni guarda. Se retiraron la comparación por PPA y la sección de casos especiales. Los datos que se hubieran registrado se conservan en la base.

## Lectura de documentos

El servicio OCR local lee cada documento y el sistema busca en el texto los datos del formulario. Comprobado el 2026-12-12 con las cuatro muestras entregadas por el usuario:

| Documento | Se obtiene | No se obtiene |
|---|---|---|
| Carta al Director | Nombre, registro, materias con sigla y grupo, motivos | PPA: no figura |
| Boleta de inscripción | Nombre, registro; materias si la sigla se lee completa | En la muestra el OCR pierde una letra de la sigla, por lo que se descarta |
| Malla de casos especiales | Nombre | Qué materias están aprobadas: solo se indica con colores |
| Histórico del perfil del estudiante | Nombre, registro y promedio: el P.P.A.C. (materias de una carrera, con dos decimales) y, si falta, el P.P.A. | Las materias cursadas, que no son las pedidas |

- Son **sugerencias**: solo llenan campos vacíos, quedan marcadas hasta que alguien las corrija o registre, y todo se puede escribir a mano.
- Si dos documentos difieren, vale la carta, después el histórico, la malla y la boleta. Si muestran registros universitarios distintos, se avisa.
- La lectura no guarda el documento ni el texto. El original se adjunta sin cambios al registrar.
- No se extraen el CI ni el teléfono, aunque figuren: el sistema no los usa.
- Si el OCR falla o está deshabilitado, el registro sigue a mano.

## Dos procesos distintos

Según las entrevistas, los casos especiales y los trámites de ingreso se analizan distinto. El usuario definió después que el orden por PPA se usa en ambos como ayuda para revisar la lista:

| | Casos especiales académicos | Cambio de carrera, carrera paralela, cambio de residencia y traspaso |
|---|---|---|
| Qué se pide | Inscribir materias que no se pueden inscribir por la vía normal | Ingresar a la carrera |
| Con qué se analiza | Normas (sin hueco, que no sea inscripción normal, sin doble levantamiento) y cupo en el grupo pedido, por orden de PPA | PPA de mayor a menor y cupos del trámite, al cierre de la recepción |
| Quién resuelve | Director, con firma del Decano o Vicedecano | Director, Decano y Vicedecano en reunión |
| A dónde va | CPD, que puede rechazarla | Registro y Trámites (campus) |

La exención CUP/PSA usa la misma resolución que los otros trámites.

## Reglas provisionales por confirmar con la Dirección

Las entrevistas no las responden. Se eligió la opción más fácil de revertir:

1. Con el mismo PPA se muestra primero a quien entregó antes; ese orden no resuelve el empate.
2. Los tres perfiles corrigen una solicitud, con motivo e historial; solo el Director anula.
3. Finalizar un trámite corresponde al Director y a Coordinación, después de registrar su resultado.
4. La exención la resuelven las mismas autoridades que los otros trámites.
5. El PPA que se sugiere desde el histórico es el P.P.A.C. El documento muestra además P.P.A. (todas las carreras, redondeado) y P.P.A.E. Para ordenar la lista, todos deben usar el mismo.

## Actores y autorización (provisional)

| Operación | Director | Coordinación | Secretaría/Auxiliar |
|---|---|---|---|
| Consultar temporadas, solicitudes, requisitos y límite | Sí | Sí | Sí |
| Recibir documentos, leerlos, registrar solicitud, requisitos verificados, seguimiento y hechos externos | Sí | Sí | Sí |
| Corregir una solicitud | Sí | Sí | Sí |
| Crear temporadas y cambiar sus fechas | Sí | Sí | No |
| Pasar a revisión y finalizar | Sí | Sí | No |
| Registrar el resultado, anular | Sí | No | No |
| Registrar listas de requisitos y límite de materias | Sí | No | No |

La API autoriza por URL y por método. Permisos: `CONSULTAR_SOLICITUDES`, `REGISTRAR_SOLICITUDES`, `CORREGIR_SOLICITUDES`, `REVISAR_SOLICITUDES`, `REGISTRAR_DETERMINACIONES`, `ANULAR_SOLICITUDES`, `ADMINISTRAR_CATALOGO_REQUISITOS`, `ADMINISTRAR_TEMPORADAS` y `CONFIGURAR_LIMITE_MATERIAS`. Leer documentos exige además `PROCESAR_OCR`.

## Interfaz

- **Usuario y tarea principal:** Secretaría recibe documentos en ventanilla, un estudiante tras otro; el Director y Coordinación abren la temporada y revisan la lista; el Director registra los resultados.
- **Volumen esperado:** por confirmar. Se diseña para cientos de solicitudes por temporada, paginadas de a 20.
- **Patrón:** P1 (bandeja y vistas de análisis) y P2 (expediente).
- **Estructura:**
  - `/solicitudes`: temporadas con sus fechas, estado, solicitudes y cuántas faltan resolver. Es la entrada.
  - `/solicitudes/temporadas/:id`: fechas y estado; lista de solicitudes con PPA, materias y grupo, documentos, requisitos y situación; filtros y orden; historial de fechas.
  - `/solicitudes/temporadas/:id/recibir`: página propia. Primero los documentos y su lectura, después los datos. Al registrar vuelve a la lista.
  - `/solicitudes/:id`: avisos; requisitos e historial al centro; resultado, datos y documentos al costado.
  - `/solicitudes/todas`: búsqueda de un estudiante en todas las temporadas.
  - `/solicitudes/requisitos`: listas por trámite; con el caso especial se muestra también el límite de materias.
- **Acción principal:** «Nueva temporada» en la entrada, «Recibir documentos» en una temporada abierta y, en el expediente, la que toca según el estado: pasar a revisión, registrar resultado o finalizar. «Anular» es peligrosa.
- **Estados propios:** temporada próxima o cerrada (no recibe), documento leyéndose, leído o sin poder leerse, dato leído por comprobar, requisitos que faltan, límite de materias superado, solicitud registrada con documentos sin guardar, anulada (solo lectura).
- **Componentes comunes:** `EncabezadoPagina`, `BarraFiltros`, `TablaDatos`, `Paginacion`, `LineaDeTiempo`, `Datos`, `Etiqueta`, `EstadoVacio`, `Campo`, `CajonFormulario`, `Confirmacion`. Propio del módulo: `CampoDocumentos` (varios archivos).
- **Excepciones a los estándares:** ninguna.

## Datos e integridad

- `V4__solicitudes_y_casos_especiales.sql` (tablas iniciales), `V18__solicitudes_determinaciones_y_recepcion.sql` , `V19__temporadas_de_recepcion.sql` y `V20__documento_de_la_temporada.sql`. Conservan todos los registros anteriores.
- V19 convierte en temporada cada trámite y periodo que ya tenía fechas propias. Las fechas generales, para todos los trámites, se conservan sin uso, y las solicitudes sin temporada se ven en «Todas las solicitudes».
- `cupo_tramite` y `cupo_referencia` quedan sin uso, con sus datos.
- Son de solo inserción el historial, adjuntos, correcciones, determinaciones, revisiones de requisitos, listas de requisitos, temporadas y sus fechas, y límite. Los datos de una solicitud solo cambian mediante una corrección o anulación registrada, y la base de datos lo exige. Una anulada no admite cambios.
- Las listas iniciales de requisitos rigen para solicitudes recibidas desde el 2026-12-07, fecha de la última reunión. Las anteriores no cambian. No se cargan en un trámite que ya tenga una lista.
- La bitácora no guarda nombres de estudiantes, PPA, motivos ni lo leído de un documento. Ver la lista con el PPA ya no se registra en la bitácora: es la vista normal de trabajo.

## Discrepancias resueltas

1. **PPA en casos especiales:** las entrevistas lo atribuyen a los trámites de ingreso; el usuario definió después que también ordena la lista de casos especiales. Vale lo último ([definición del 2026-12-12](../decisions/DECISION_REGISTER.md)).
2. **Recepción fuera de fecha:** la versión 0.2 la permitía con un aviso. Ahora no se recibe.
3. **Exención CUP/PSA:** estaba deshabilitada por falta de documentos y autoridad. Las entrevistas describen los documentos, por lo que se habilitó. La autoridad es la regla provisional 4.
4. **Estados:** «Derivada» y «Respuesta externa recibida» dejan de ser estados y quedan como hechos del historial.

## Pendientes

| Pendiente | Decisión | Efecto actual |
|---|---|---|
| Qué promedio del histórico se usa, y si se acepta el impreso del perfil, que dice «Documento no válido para trámites» | DEC-F-016, DEC-F-006 | Se sugiere el P.P.A.C.; el sistema no valida el origen del documento |
| Confirmar las cinco reglas provisionales | DEC-F-011, DEC-F-008, DEC-F-016 | Aplicadas como se describe arriba |
| Quién puede omitir un requisito de la universidad | DEC-F-006 | El sistema avisa al registrar la lista; el Director decide e indica la fuente |
| Categorías y valor del límite de materias | DEC-F-003 | 5, solo casos especiales, solo aviso |
| Relación de cada trámite con CPD o campus | DEC-F-007 | Unidad sugerida y editable; resultado externo en texto |
| Cambio individual de modalidad | Especificación §3.3 | No incluido: exige confirmar el alcance final |
| Registro central de estudiantes | [MODULE_CATALOG.md](../MODULE_CATALOG.md) | Nombre y registro se guardan como texto en cada solicitud |
| Carga de documentos en producción | DEC-T-002 | Deshabilitada por defecto |

## Criterios de aceptación y pruebas

| Criterio | Prueba |
|---|---|
| Los tres perfiles registran, siguen y corrigen; las demás operaciones responden 403 sin permiso | `SolicitudesTests`, `ResolucionSolicitudesTests`, `CasosEspecialesTests` |
| La lista de requisitos depende de la fecha de recepción y no cambia lo ya recibido | `SolicitudesTests` |
| Verificar requisitos avisa y no bloquea | `ResolucionSolicitudesTests` |
| La determinación exige autoridades, y motivo si no aprueba; las anteriores se conservan | `ResolucionSolicitudesTests` |
| La corrección guarda el valor anterior; una anulada no admite cambios, tampoco en la base de datos | `ResolucionSolicitudesTests` |
| Director y Coordinación crean temporadas; sin una abierta no se recibe, y ampliarla lo permite | `TemporadasTests` |
| El documento que autoriza las fechas es opcional, se valida y se descarga solo desde su temporada | `TemporadasTests` |
| La lista se ordena por PPA, incluye PPA bajo o ausente y se filtra por requisitos y situación | `TemporadasTests` |
| Los estados siguen su orden y cada perfil hace solo lo suyo | `ResolucionSolicitudesTests`, `TemporadasTests` |
| La lectura sugiere datos, no guarda nada y no adivina lo ilegible | `LectorSolicitudTests`, `TemporadasTests` |
| El límite de materias tiene historial y no es retroactivo | `CasosEspecialesTests` |
| Las migraciones conservan los datos anteriores | `MigracionV4Tests`, `MigracionV18Tests`, `MigracionV19Tests` |
| Interfaz: temporadas, recepción con varios documentos y lectura, lista, estados, requisitos y acciones por perfil | `apps/web/src/componentes/solicitudes/ModuloSolicitudes.test.tsx` |

## Estado

- **Listo para desarrollo:** sí, con las reglas provisionales indicadas.
- **Validado en local:** sí, incluido CA-16 (ver el [tracker](../execution/IMPLEMENTATION_TRACKER.md), sesión 2026-12-12).
- **Apto para producción:** no. Requiere confirmar los pendientes, la matriz de permisos (DEC-F-011) y la política de archivos (DEC-T-002).

# FEAT-POST-001 — Convocatorias y postulantes docentes (Incremento 5, MOD-10)

**Estado:** listo para desarrollo (2026-12-11).
- Definiciones validadas por el usuario el 2026-12-11; ver DECISION_REGISTER, «Validación del Incremento 5».
- **No apto para producción** hasta la prueba de restauración (DEC-T-002) y la política de retención de CV.

## Trazabilidad

| Elemento | Referencia |
|---|---|
| Requisito | RF-21: convocatorias con estados, postulaciones con datos mínimos, evaluación y resultado comunicado, CV solo de Dirección. |
| Caso de uso | CU-21: registrar convocatoria, postulación (Dirección) o recepción física (Secretaría), evaluar y registrar el resultado. |
| Decisiones | DEC-F-014, DEC-F-024, DEC-F-011, DEC-T-002 y la validación del Incremento 5 (2026-12-11). |
| Requisitos no funcionales | RNF-08 (datos sensibles restringidos y fuera de los logs), RNF-06/07 (auditoría). |

## Comportamiento implementado

- **Convocatoria:**
  - Título, fechas y criterios tal como se publicaron.
  - Estados: BORRADOR → ABIERTA → CERRADA → FINALIZADA, sin retrocesos; cada cambio queda en un historial auditado.
  - Solo ABIERTA o CERRADA reciben postulaciones.
  - FINALIZADA exige que ninguna postulación siga RECIBIDA o EN_EVALUACION.
- **Postulación:**
  - Datos mínimos: nombre, CI, correo, teléfono, diplomado (sí/no), maestría (sí/no), área de interés o materias, fecha de recepción y el CV en PDF.
  - Las postulaciones registradas antes del 2026-12-11 quedan con esos datos vacíos.
  - Estado inicial: RECIBIDA. Si la fecha de recepción cae fuera de las fechas de la convocatoria, el estado inicial es FUERA_DE_PLAZO.
  - FUERA_DE_PLAZO se conserva, pero no pasa a evaluación.
  - Evaluación (solo Director y con la convocatoria CERRADA): RECIBIDA → EN_EVALUACION → SELECCIONADA o NO_SELECCIONADA. Los dos últimos exigen el resultado comunicado.
  - El sistema no puntúa ni selecciona.
- **Recepción física (Secretaría):**
  - Ve la lista y los datos de las convocatorias para elegir a cuál pertenece la recepción.
  - Registra los datos mínimos y el CV escaneado.
  - Recibe una constancia sin datos personales.
  - No ve postulaciones ni CV, no los descarga y no evalúa.
- **Reemplazo del CV:** solo con la convocatoria ABIERTA. El anterior se conserva como historial y el último es el vigente. Auditado.
- **CV:** se valida el contenido real; se rechazan otros formatos, ejecutables, archivos cifrados y los que superan el límite provisional de DEC-T-002.
- **Alta como docente:** se hace desde la postulación, con fuente institucional (cierre del Incremento 4).
- **Auditoría:** se registran:
  - la convocatoria, sus estados y la postulación, con el canal DIRECCION o RECEPCION_FISICA;
  - el estado, la carga, el reemplazo, el rechazo y la descarga del CV.
  - La bitácora no guarda el nombre, el CI, el correo ni el nombre del archivo.
- **Solo inserción:** la base de datos rechaza modificar o borrar convocatorias, postulaciones, CV y estados.

## API

| Método y ruta | Permiso |
|---|---|
| `GET /api/convocatorias-docentes`, `GET /api/convocatorias-docentes/{id}` | `CONSULTAR_POSTULANTES` o `RECIBIR_POSTULACIONES` |
| `GET /api/convocatorias-docentes/{id}/postulaciones` | `CONSULTAR_POSTULANTES` |
| `POST /api/convocatorias-docentes`, `POST …/{id}/estado` | `REGISTRAR_POSTULANTES` |
| `POST /api/convocatorias-docentes/{id}/postulaciones` (multipart `datos` + `curriculum`) | `REGISTRAR_POSTULANTES` y `GESTIONAR_CV_POSTULANTES` |
| `POST /api/convocatorias-docentes/{id}/recepciones` (multipart `datos` + `curriculum`) | `RECIBIR_POSTULACIONES` |
| `GET /api/postulaciones-docentes/{id}` | `CONSULTAR_POSTULANTES` y `GESTIONAR_CV_POSTULANTES` |
| `POST /api/postulaciones-docentes/{id}/estado`, `POST …/{id}/curriculums` (multipart `curriculum`) | `REGISTRAR_POSTULANTES` y `GESTIONAR_CV_POSTULANTES` |
| `GET /api/postulaciones-docentes/configuracion-cv` | `GESTIONAR_CV_POSTULANTES` o `RECIBIR_POSTULACIONES` |
| `GET /api/postulaciones-docentes/{id}/curriculums/{cvId}` | `GESTIONAR_CV_POSTULANTES` |

Migraciones: `V9`, `V10` y `V14__postulantes_estados_y_datos.sql` (aditivas, no destructivas).

## Interfaz

- **Usuario y tarea principal:**
  - El Director registra convocatorias, las abre y las cierra, registra postulaciones, evalúa y comunica resultados.
  - Secretaría solo registra recepciones físicas.
  - Pregunta principal: ¿en qué estado está cada convocatoria y qué postulaciones faltan evaluar?
- **Volumen:** pocas convocatorias por año y decenas de postulaciones por convocatoria.
- **Patrón:** P1 (lista de convocatorias) y P2 (detalle de convocatoria y de postulación).
- **Estructura:**
  - Lista: tabla con título, fechas, estado (etiqueta) y cantidad de postulaciones. El Director tiene «Registrar convocatoria».
  - Detalle de convocatoria (Director):
    - encabezado con la etiqueta de estado y la acción del paso siguiente (Abrir, Cerrar o Finalizar);
    - datos y criterios;
    - tabla de postulaciones con su estado;
    - «Registrar postulación», en cajón;
    - historial de estados al lado.
  - Detalle de convocatoria (Secretaría): datos y «Registrar recepción», en cajón, si la convocatoria recibe. No muestra postulaciones.
  - Detalle de postulación (solo Director):
    - encabezado con la etiqueta de estado;
    - acción principal «Registrar evaluación», en cajón, que se ofrece cuando la convocatoria está CERRADA;
    - acción secundaria «Reemplazar CV», en cajón, mientras la convocatoria está ABIERTA;
    - «Registrar como docente»;
    - datos mínimos, CV e historial de estados.
- **Estados propios:**
  - Convocatoria en borrador o finalizada: sin registro de postulaciones, con una nota que lo explica.
  - FUERA_DE_PLAZO: etiqueta de aviso y nota «no pasa a evaluación».
  - Carga deshabilitada.
- **Componentes comunes:** EncabezadoPagina, TablaDatos, Paginacion, CajonFormulario, Campo, Datos, Etiqueta, LineaDeTiempo y EstadoVacio.
- **Excepciones:** ninguna.

## Fuera de alcance o pendiente

- Integración con el correo oficial y recepción automática.
- Retención de CV: sin política aprobada no hay borrado ni purga.
- Carga en producción: deshabilitada hasta aprobar conservación, respaldos y restauración (DEC-T-002).

## Pruebas

- API:
  - `PostulantesDocentesTests` (8) y `PostulantesCargaDeshabilitadaTests` (1).
  - `FlujoPostulantesTests` (7): estados y transiciones, evaluación con la convocatoria cerrada y resultado obligatorio, finalización bloqueada con pendientes, FUERA_DE_PLAZO, datos mínimos, recepción por Secretaría sin acceso al CV, reemplazo solo con la convocatoria abierta, y solo inserción.
- Web: `ModuloPostulantes.test.tsx`.

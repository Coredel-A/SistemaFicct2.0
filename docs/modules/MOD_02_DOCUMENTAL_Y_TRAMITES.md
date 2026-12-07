# MOD_02_DOCUMENTAL_Y_TRAMITES.md
# Especificación del Módulo: Documentos, Correspondencia y Trámites (borrador)

> **Estado:** Este módulo conserva flujos anteriores que no están confirmados. Los plazos, correlativos, permisos, requisitos oficiales y máquina de estados universal no son reglas aprobadas. Los casos especiales académicos y los trámites especiales son procesos distintos. Los resultados del campus/CPD deben registrarse como externos y no atribuirse como decisión de la Dirección. La fecha de seguimiento de un oficio es opcional por caso; no hay plazo único para reiterativas.

## 1. Alcance y Casos de Uso Vinculados
Este módulo administra la correspondencia recibida/emitida, documentos digitales y el registro/seguimiento interno de solicitudes. Los flujos de trámite se definirán por tipo de proceso; el diagrama de estados de esta especificación es ilustrativo y no una máquina universal aprobada.

* **Requisitos del Proyecto:** RF-06 al RF-09.
* **Casos de Uso IEEE 830 / RUP:**
  * `CU-05`: Gestionar correspondencia institucional (Recibida y Emitida).
  * `CU-06`: Gestionar seguimiento y derivación de correspondencia.
  * `CU-07`: Gestionar documentos digitales y almacenamiento.
  * `CU-08`: Gestionar expedientes administrativos.
  * `CU-09`: Registrar trámite o solicitud estudiantil.
  * `CU-10`: Gestionar requisitos y documentación adjunta del trámite.
  * `CU-11`: Ejecutar actuaciones sobre un trámite (State Machine).
  * `CU-12`: Consultar seguimiento e historial inmutable del expediente.

---

## 2. Reglas y propuestas (por proceso)

Las reglas de requisitos y transiciones deberán corresponder a la instancia que define cada trámite. El PPA de 60 solo informa el análisis. El tope provisional de cinco materias solo se aplica a casos especiales académicos, es configurable y requiere historial de cambios. El expediente registrará quién tomó la decisión y si fue interna o comunicada por una entidad externa.

### 2.1. Máquina de Estados Finitos de Trámites Estudiantiles
El siguiente grafo se conserva como ejemplo heredado, no como flujo aprobado. Los estados y transiciones deben definirse de forma separada por tipo de proceso; algunos resultados se originan fuera de la Dirección.

```mermaid
stateDiagram-v2
    [*] --> INGRESADO: Recepción en Ventanilla
    INGRESADO --> EN_VERIFICACION: Auxiliar / Coordinador inicia revisión
    EN_VERIFICACION --> OBSERVADO: Faltan requisitos o hay inconsistencias
    OBSERVADO --> EN_VERIFICACION: Estudiante subsana observaciones
    EN_VERIFICACION --> CON_DICTAMEN: Coordinador emite informe técnico favorable
    CON_DICTAMEN --> APROBADO: Exclusivo Director de Carrera
    CON_DICTAMEN --> RECHAZADO: Exclusivo Director de Carrera
    APROBADO --> CONCLUIDO: Emisión de resolución / Entrega final
    RECHAZADO --> CONCLUIDO: Notificación y archivo final
    CONCLUIDO --> [*]
```

### 2.2. Matriz ilustrativa de permisos (no validada)
| Transición de Estado | Roles Autorizados | Condición Previa Obligatoria |
| :--- | :--- | :--- |
| `INGRESADO` $\rightarrow$ `EN_VERIFICACION` | `AUXILIAR`, `COORDINADOR` | Expediente registrado con datos del estudiante. |
| `EN_VERIFICACION` $\rightarrow$ `OBSERVADO` | `AUXILIAR`, `COORDINADOR` | Al menos un requisito marcado como `OBSERVADO`. |
| `OBSERVADO` $\rightarrow$ `EN_VERIFICACION` | `AUXILIAR`, `COORDINADOR` | Requisito observado fue reemplazado con nuevo archivo. |
| `EN_VERIFICACION` $\rightarrow$ `CON_DICTAMEN` | **Exclusivo `COORDINADOR`** | **Todos los requisitos obligatorios deben estar en `CONFORME`.** |
| `CON_DICTAMEN` $\rightarrow$ `APROBADO` | **Exclusivo `DIRECTOR`** | Trámite cuenta con dictamen técnico previo. |
| `CON_DICTAMEN` $\rightarrow$ `RECHAZADO` | **Exclusivo `DIRECTOR`** | Justificación formal obligatoria en el dictamen final. |
| `APROBADO`/`RECHAZADO` $\rightarrow$ `CONCLUIDO` | `AUXILIAR`, `COORDINADOR`, `DIRECTOR` | Registro de entrega o notificación. |

### 2.3. Integridad de Documentos Digitales
* El sistema debe conservar el archivo original y controlar el acceso a él. El cálculo de hash puede apoyar la verificación de integridad, pero no es firma digital.
* El proveedor, la ruta y el mecanismo de visualización se decidirán en la arquitectura; no se presupone almacenamiento físico compartido ni SAS.

---

## 3. Especificación Técnica Backend (`core-api`)

### 3.1. Paquete y Clases Principales
* **Paquete:** `bo.edu.uagrm.ficct.sistemas.gestion.modules.documental`
* **Controladores:**
  * `CorrespondenciaController` (`/api/v1/correspondencia`): Gestión y derivaciones.
  * `DocumentoDigitalController` (`/api/v1/documentos`): Carga/consulta de documentos mediante proveedor y mecanismo de acceso por definir.
  * `TramiteEstudiantilController` (`/api/v1/tramites`): Creación de expedientes, revisión de requisitos y endpoint crítico de transiciones `/api/v1/tramites/{id}/transicion`.
* **Entidades Clave:**
  * `Correspondencia`, `SeguimientoCorrespondencia`, `DocumentoDigital`, `TramiteEstudiantil`, `RequisitoPresentadoTramite`, `HistorialEstadosTramite`.

---

## 4. Especificación Técnica Frontend (`web-client`)

### 4.1. Módulos `features/documental/` y `features/tramites/`
* **Componente `TramiteTimeline.tsx`:**
  * Renderiza visualmente la barra de avance (Stepper) con iconos y colores representativos de cada estado.
  * Muestra el histórico de transiciones pasadas con el funcionario que actuó, la fecha exacta y el dictamen emitido.
* **Componente `TransicionModal.tsx`:**
  * Detecta el estado actual del expediente y el rol del usuario autenticado para mostrar **únicamente los estados de destino válidos**.
  * Si el usuario es Auxiliar y el estado es `CON_DICTAMEN`, no le muestra botones de resolución (pues son exclusivos del Director).
* **Componente `RequisitosChecklist.tsx`:**
  * Lista interactiva de requisitos: permite al Auxiliar/Coordinador previsualizar el PDF adjunto y marcar cada ítem con un clic como `CONFORME` o ingresar motivo de `OBSERVADO`.

---

## 5. Pruebas y Criterios de Aceptación
Los criterios de prueba se derivarán de los estados, permisos y evidencias validados para cada flujo. Como base, comprobar que el historial permita identificar al actor, fecha, actuación y origen interno/externo, y que errores de proceso sean visibles.

# 02_API_CONTRACTS.md
# Contratos de API RESTful y Comunicación Inter-Servicios (borrador)

> **Nota de vigencia (2026-12-13):** este borrador contiene propuestas históricas de API para RPA, asistente de consulta y voz. Esas capacidades quedan fuera del alcance por DEC-F-025; no implementar sus endpoints. La especificación consolidada y los ADR aceptados prevalecen.

## 1. Propósito, vigencia y reglas de comunicación

Este contrato es una propuesta inicial, no una API aprobada. Las rutas, payloads, roles autorizados, estados, proveedor de archivos y mecanismos de autenticación interna deben validarse antes de implementarse. La referencia funcional está en [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md); no se presupone que los endpoints de este documento hayan sido confirmados por el cliente.

Este documento describe contratos candidatos entre los bloques arquitectónicos:
1. **Frontera externa (`web-client` ↔ `core-api`):** API de la aplicación interna. El mecanismo de sesión y autorización se definirá en el diseño de seguridad.
2. **Frontera interna (`core-api` ↔ servicios especializados):** comunicación no expuesta al usuario final, protegida con autenticación servicio-a-servicio aprobada y secretos gestionados de forma segura.
3. **Archivos y servicios especializados:** `core-api` controla el acceso a documentos mediante identificadores y operaciones autorizadas. El proveedor de almacenamiento, transferencia de binarios y autenticación servicio-a-servicio quedan pendientes; no se presupone Azure, SAS ni rutas compartidas.
4. **Trabajos de larga duración:** OCR, importación de informes, generación de reportes, RPA y predicción podrán ejecutarse como trabajos consultables por identificador cuando excedan una petición interactiva. La cola o mecanismo durable está por decidir; no se presupone procesamiento síncrono.

Las matrices de roles y transiciones que aparecen en las secciones siguientes son ejemplos del diseño preliminar. No son permisos ni flujos aprobados.

---

## 2. Estándares Globales de Payloads (`core-api`)

### 2.1. Cabeceras previstas (mecanismo de sesión por decidir)
```http
Authorization: Bearer <jwt_access_token>
Content-Type: application/json
Accept: application/json
```
*(Para subida de archivos se emplea `Content-Type: multipart/form-data`).*

### 2.2. Envoltorio Estándar de Respuesta (`ApiResponse<T>`)
Toda respuesta HTTP (`200`, `201`, `400`, `401`, `403`, `404`, `409`, `500`) devuelta por `core-api` debe respetar esta estructura JSON:

```json
{
  "success": true,
  "message": "Operación completada exitosamente",
  "data": {},
  "timestamp": "2026-11-18T17:00:00Z",
  "errors": null
}
```

En caso de error de validación (`HTTP 400`) o regla de negocio (`HTTP 409`):
```json
{
  "success": false,
  "message": "Error de validación en los datos enviados",
  "data": null,
  "timestamp": "2026-11-18T17:00:00Z",
  "errors": [
    {
      "field": "estadoNuevo",
      "issue": "Transición inválida: No se puede pasar de INGRESADO directamente a APROBADO"
    }
  ]
}
```

### 2.3. Estructura Estándar de Paginación (`PageResponse<T>`)
Para cualquier endpoint listado con parámetros `?page=0&size=10&sort=id,desc`:
```json
{
  "content": [ ... ],
  "pageNumber": 0,
  "pageSize": 10,
  "totalElements": 145,
  "totalPages": 15,
  "last": false
}
```

---

## 3. Catálogo de Endpoints Externos (`web-client` $\rightarrow$ `core-api`)

Prefijo base global: `/api/v1`

### 3.1. Paquete 1: Autenticación, Usuarios y Auditoría (`/auth`, `/usuarios`, `/auditoria`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/login` | Público | Autentica credenciales y devuelve JWT + datos del usuario y rol. Registra `LOGIN_OK` o `LOGIN_FAIL` en bitácora. |
| `GET` | `/auth/perfil` | Todos | Obtiene los datos de sesión del usuario autenticado. |
| `GET` | `/usuarios` | `DIRECTOR` | Lista paginada del personal administrativo registrado. |
| `PATCH` | `/usuarios/{id}/estado` | `DIRECTOR` | Activa o desactiva la cuenta de un funcionario (`activo: true/false`). |
| `POST` | `/usuarios/invitaciones` | `DIRECTOR` | Crea invitación con token UUID temporal para nuevo personal (RF-05). |
| `POST` | `/auth/invitaciones/aceptar`| Público | Completa el registro de un usuario invitado validando el token UUID. |
| `POST` | `/usuarios/transferir-direccion` | `DIRECTOR` | **Crítico (CU-04):** Transfiere `ROLE_DIRECTOR` a otro usuario activo y degrada/desactiva al director saliente en una sola transacción ACID. |
| `GET` | `/auditoria` | `DIRECTOR` | Consulta paginada y filtrada de `bitacora_auditoria` (por fechas, usuario, módulo, acción). **Solo lectura.** |

#### Payload Crítico: `POST /api/v1/usuarios/transferir-direccion`
```json
// Request
{
  "nuevoDirectorUsuarioId": 4,
  "resolucionRespaldo": "RES-FICCT-2026-089",
  "observaciones": "Cambio de gestión conforme a resolución decanal",
  "passwordConfirmacionActual": "MiClaveActualSegura123!"
}
```

---

### 3.2. Paquete 2: Gestión Documental, Correspondencia y Trámites (`/documentos`, `/correspondencia`, `/tramites`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `POST` | `/documentos/upload` | Según permisos por validar | Recibe archivo y crea metadatos; proveedor, límites y flujo OCR por definir. |
| `GET` | `/documentos/{id}/contenido` | Según permisos por validar | Entrega el documento mediante mecanismo de acceso autorizado por definir; no se presupone SAS. |
| `GET` | `/correspondencia` | Todos | Lista paginada con filtros por `tipo` (`RECIBIDA`/`EMITIDA`), `estado` y rango de fechas. |
| `POST` | `/correspondencia` | `AUXILIAR`, `COORDINADOR`, `DIRECTOR` | Registra nueva correspondencia vinculada a un `documentoId`. |
| `POST` | `/correspondencia/{id}/derivar` | `AUXILIAR`, `COORDINADOR`, `DIRECTOR` | Registra pase/derivación en `seguimiento_correspondencia`. |
| `GET` | `/tramites` | Todos | Lista paginada de expedientes estudiantiles filtrable por `estadoActual`, `tipoTramiteId`, `registroUniversitario` y `periodo`. |
| `POST` | `/tramites` | `AUXILIAR`, `COORDINADOR` | Crea expediente de trámite en estado inicial `INGRESADO` y adjunta sus requisitos iniciales. |
| `GET` | `/tramites/{id}` | Todos | Obtiene detalle completo del expediente, requisitos adjuntos (con sus documentos y OCR) e historial de estados. |
| `PATCH`| `/tramites/{id}/requisitos/{reqId}` | `AUXILIAR`, `COORDINADOR` | Marca un requisito individual como `CONFORME` u `OBSERVADO`. |
| `POST` | `/tramites/{id}/transicion` | Según Matriz State Machine | **Crítico (RF-08/RF-09):** Ejecuta una transición válida en la Máquina de Estados del trámite. |

#### Matriz de Permisos de la Máquina de Estados (`POST /api/v1/tramites/{id}/transicion`)
* `INGRESADO` $\rightarrow$ `EN_VERIFICACION`: `ROLE_AUXILIAR`, `ROLE_COORDINADOR`
* `EN_VERIFICACION` $\rightarrow$ `OBSERVADO`: `ROLE_AUXILIAR`, `ROLE_COORDINADOR`
* `OBSERVADO` $\rightarrow$ `EN_VERIFICACION`: `ROLE_AUXILIAR`, `ROLE_COORDINADOR` (tras subsanar documento)
* `EN_VERIFICACION` $\rightarrow$ `CON_DICTAMEN`: `ROLE_COORDINADOR` (exige que todos los requisitos obligatorios estén en `CONFORME`)
* `CON_DICTAMEN` $\rightarrow$ `APROBADO` | `RECHAZADO`: **Exclusivo `ROLE_DIRECTOR`**
* (`APROBADO` | `RECHAZADO`) $\rightarrow$ `CONCLUIDO`: `ROLE_AUXILIAR`, `ROLE_COORDINADOR`, `ROLE_DIRECTOR`

```json
// Request: POST /api/v1/tramites/104/transicion
{
  "estadoDestino": "APROBADO",
  "comentarioODictamen": "Cumple con el promedio mínimo y convalidación de 6 materias según informe de coordinación.",
  "documentoRespaldoId": 215
}
```

---

### 3.3. Paquete 3: Planificación Académica y Carga Docente (`/periodos`, `/materias`, `/oferta-grupos`, `/migraciones`, `/carga-docente`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `GET` | `/planes-estudio` | Todos | Lista planes de estudio y sus mallas de materias + prerrequisitos. |
| `GET` | `/periodos` | Todos | Lista periodos académicos (`2026-1`, `2026-2`, etc.). |
| `POST` | `/periodos` | `COORDINADOR`, `DIRECTOR` | Apertura un nuevo periodo académico semestral. |
| `GET` | `/oferta-grupos` | Todos | Lista grupos ofertados filtrados por `periodoId`, `semestreNivel` o `siglaMateria`. |
| `POST` | `/oferta-grupos` | `COORDINADOR`, `DIRECTOR` | Registra o actualiza oferta de grupo y cupos planificados (RF-10). |
| `PATCH`| `/oferta-grupos/{id}/cierre-estadistico` | `COORDINADOR`, `DIRECTOR` | Registra `inscritosFinales`, `aprobados`, `reprobados`, `abandonos` y `demandaInsatisfecha` al cerrar el semestre (alimenta el dataset ML). |
| `GET` | `/migraciones` | Todos | Lista historial de migraciones de estudiantes entre planes (RF-11). |
| `POST` | `/migraciones` | `COORDINADOR`, `DIRECTOR` | Registra migración de plan de estudio de un estudiante. |
| `GET` | `/carga-docente` | Todos | Lista asignaciones docentes, interinatos, suplencias y acefalías por periodo (RF-12). |
| `POST` | `/carga-docente` | `COORDINADOR`, `DIRECTOR` | Asigna docente a un grupo ofertado con su resolución de respaldo. |

---

### 3.4. Paquete 4: Seguimiento Institucional (`/titulados`, `/investigaciones`, `/poa`, `/eventos`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `GET` | `/titulados` | Todos | Consulta memoria histórica de titulados filtrable por `modalidadGraduacion` y año (RF-13). |
| `POST` | `/titulados` | `AUXILIAR`, `COORDINADOR`, `DIRECTOR` | Registra nuevo titulado con su acta digitalizada. |
| `GET` | `/investigaciones` | Todos | Lista trabajos de grado e investigaciones por línea de investigación y tutor (RF-14). |
| `POST` | `/investigaciones` | `COORDINADOR`, `DIRECTOR` | Registra perfil o proyecto de investigación/grado. |
| `GET` | `/poa/{anioGestion}` | Todos | Obtiene el POA del año, actividades, presupuesto y porcentaje de avance acumulado (RF-15). |
| `POST` | `/poa/actividades/{id}/avance` | `COORDINADOR`, `DIRECTOR` | Registra un reporte de ejecución presupuestaria y física de una actividad POA. |
| `GET` | `/eventos` | Todos | Lista seminarios, talleres y congresos registrados (CU-20). |
| `POST` | `/eventos` | `AUXILIAR`, `COORDINADOR`, `DIRECTOR` | Crea un nuevo evento o taller académico. |

---

### 3.5. Paquete 5: Servicios Inteligentes — OCR, Búsqueda y Asistente (`/ocr`, `/busqueda`, `/asistente`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `POST` | `/ocr/procesar/{documentoId}` | Según permisos por validar | Solicita OCR; si el trabajo es largo, devuelve identificador consultable y estado. |
| `GET` | `/ocr/documento/{documentoId}` | Según permisos por validar | Devuelve el documento mediante mecanismo de acceso aprobado y el estado/texto asociado para revisión. |
| `PUT` | `/ocr/{procesoOcrId}/validar` | `AUXILIAR`, `COORDINADOR`, `DIRECTOR` | **Soberanía Humana (RF-18):** Guarda el texto corregido por el funcionario, cambia estado a `VALIDADO` y activa el trigger `tsvector` en PostgreSQL. |
| `GET` | `/busqueda/documental` | Todos | Búsqueda full-text sobre `vector_busqueda` (`tsvector`) combinada con filtros estructurados (tipo documento, fechas, estudiante). Solo devuelve documentos con OCR `VALIDADO`. |
| `POST` | `/asistente/consultar` | Todos | Envía consulta en lenguaje natural (texto o transcripción de voz) al asistente inteligente. Solo lectura y filtrada por el rol del usuario en sesión (RF-19, RF-23). |

#### Payload Crítico: `PUT /api/v1/ocr/{procesoOcrId}/validar`
```json
// Request desde el Visor Comparativo Dual en React
{
  "textoValidadoHumano": "UNIVERSIDAD AUTÓNOMA GABRIEL RENÉ MORENO\nFACULTAD DE INGENIERÍA EN CIENCIAS DE LA COMPUTACIÓN Y TELECOMUNICACIONES\nSOLICITUD DE CONVALIDACIÓN DE MATERIAS..."
}
```

---

### 3.6. Paquete 6: Analítica, Dashboard y Alertas Predictivas (`/dashboard`, `/predicciones`, `/alertas`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `GET` | `/dashboard/resumen` | Todos | Devuelve KPIs institucionales: trámites por estado, correspondencia pendiente, avance POA, titulados por modalidad y conteo de alertas activas por color de semáforo (RF-16). |
| `POST` | `/predicciones/entrenar` | Según permisos por validar | Solicita evaluación de un método predictivo cuando existan datos y criterios acordados. |
| `POST` | `/predicciones/simular/{periodoId}` | Según permisos por validar | Solicita análisis consultivo; algoritmo, umbrales y generación de alertas por definir. |
| `GET` | `/predicciones/periodo/{periodoId}` | Todos | Lista la tabla de proyección de cupos, probabilidad de sobredemanda $P$, déficit estimado y semáforo por materia. |
| `GET` | `/alertas` | Todos | Lista alertas operativas (plazos vencidos) y predictivas (déficit de cupos) filtradas por `categoria`, `nivelCriticidad` (`ROJO`, `AMARILLO`, `VERDE`) y `estado`. |
| `POST` | `/alertas/{id}/atender` | `DIRECTOR`, `COORDINADOR` | **Soberanía Humana (RF-26):** Registra la decisión administrativa tomada ante una alerta y cambia su estado a `ATENDIDA` o `DESCARTADA`. |

---

### 3.7. Paquete 7: Automatización RPA (`/rpa`)

| Método | Endpoint | Roles Permitidos | Descripción y Reglas |
| :--- | :--- | :--- | :--- |
| `POST` | `/rpa/ejecutar` | Según permisos por validar | Inicia una tarea autorizada y devuelve su estado/identificador de seguimiento. |
| `GET` | `/rpa/ejecuciones` | Todos | Lista el historial de ejecuciones RPA, estados, métricas de registros procesados y enlaces al PDF resultante. |
| `POST` | `/rpa/ejecuciones/{id}/reintentar` | Según permisos por validar | Propuesta de reintento; debe definirse por CU-32 y aprobarse antes de tratarlo como contrato. |

---

## 4. Contratos internos (`core-api` $\rightarrow$ `ai-worker-api`) — propuesta

Prefijo base y mecanismo de autenticación pendientes de decisión. Las llamadas entre servicios deberán autenticarse con credenciales de servicio protegidas y rotables; el encabezado compartido mostrado abajo es solo un ejemplo y no una decisión.
```http
Authorization: <credencial de servicio gestionada de forma segura>
Content-Type: application/json
```

### 4.1. Motor OCR (`POST /internal/v1/ocr/extract`)
`core-api` solicita el procesamiento usando un identificador de documento y un mecanismo de acceso temporal aprobado. No se enviará una URL SAS mientras no se elija y apruebe ese proveedor.
```json
// Request (Spring Boot -> FastAPI)
{
  "documento_id": 105,
  "referencia_temporal": "Identificador de acceso aprobado por el backend",
  "tipo_mime": "application/pdf",
  "idioma": "spa"
}

// Response 200 OK (FastAPI -> Spring Boot)
{
  "documento_id": 105,
  "exito": true,
  "texto_extraido_crudo": "SOLICITUD DE CASO ESPECIAL...",
  "nivel_confianza": 92.45,
  "paginas_procesadas": 1,
  "pipeline_aplicado": ["grayscale", "gaussian_blur_3x3", "otsu_binarization", "deskew"],
  "error_detalle": null
}
```

### 4.2. Entrenamiento e Inferencia Machine Learning
#### A) Entrenar Modelo (`POST /internal/v1/ml/train`)
El servicio especializado recibirá únicamente los datos necesarios a través de un contrato autorizado; no se asume acceso directo del worker a PostgreSQL. Algoritmo, conjunto de características, evaluación y almacenamiento de artefactos quedan por validar.
```json
// Response 200 OK (FastAPI -> Spring Boot)
{
  "nombre_algoritmo": "RandomForestClassifier",
  "version_modelo": "rf_cupos_v2026_11",
  "ruta_archivo_joblib": "/app/models/rf_cupos_v2026_11.joblib",
  "precision_metrica": 0.8620,
  "recall_metrica": 0.8310,
  "f1_score": 0.8462,
  "cumple_umbral_produccion": true
}
```

#### B) Predecir Demanda de Cupos (`POST /internal/v1/ml/predict`)
```json
// Request (Spring Boot -> FastAPI)
{
  "periodo_objetivo_id": 12,
  "codigo_periodo": "2027-1",
  "version_modelo": "rf_cupos_v2026_11"
}

// Response 200 OK (FastAPI -> Spring Boot)
{
  "periodo_objetivo_id": 12,
  "predicciones": [
    {
      "materia_id": 34,
      "sigla": "INF511",
      "demanda_proyectada_estudiantes": 95,
      "cupos_actuales_planificados": 60,
      "deficit_estimado": 35,
      "probabilidad_sobredemanda": 0.8920,
      "nivel_criticidad_sugerido": "ROJO"
    },
    {
      "materia_id": 18,
      "sigla": "INF310",
      "demanda_proyectada_estudiantes": 78,
      "cupos_actuales_planificados": 80,
      "deficit_estimado": 0,
      "probabilidad_sobredemanda": 0.2100,
      "nivel_criticidad_sugerido": "VERDE"
    }
  ]
}
```

### 4.3. Asistente Inteligente NLP (`POST /internal/v1/assistant/query`)
```json
// Request (Spring Boot -> FastAPI)
{
  "contexto_autorizado": "Derivado por core-api a partir de la sesión verificada",
  "canal_entrada": "TEXTO",
  "consulta_usuario": "¿Cuántos trámites de convalidación están observados en el periodo 2026-2 y qué materias tienen alerta roja de cupos?"
}

// Response 200 OK (FastAPI -> Spring Boot)
{
  "respuesta_generada": "Respuesta de ejemplo; contenido y métricas dependen de datos disponibles y autorizados.",
  "fuentes_consultadas": ["tramites_estudiantiles", "alertas", "predicciones_demanda_cupos"],
  "tiempo_respuesta_ms": 420
}
```

### 4.4. Ejecución de Trabajadores RPA (`POST /internal/v1/rpa/execute`)
Los resultados de RPA se devolverán al backend para validación y almacenamiento mediante el proveedor que se seleccione. El worker no recibirá credenciales maestras ni escribirá directamente en un proveedor no aprobado.
```json
// Request (Spring Boot -> FastAPI)
{
  "ejecucion_id": 19,
  "tipo_flujo": "REPORTE_MASIVO_PDF",
  "parametros": {
    "periodo_codigo": "2026-2",
    "incluir_correspondencia": true,
    "incluir_tramites_concluidos": true
  },
  "destino_temporal": "Mecanismo aprobado que no expone credenciales maestras"
}

// Response 200 OK (FastAPI -> Spring Boot)
{
  "ejecucion_id": 19,
  "estado": "COMPLETADO",
  "registros_procesados": 84,
  "registros_con_error": 0,
  "ruta_blob_generado": "/rpa/2026/11/reporte_consolidado_19.pdf",
  "hash_sha256": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
  "tamano_bytes": 458920,
  "log_incidencias": []
}
```
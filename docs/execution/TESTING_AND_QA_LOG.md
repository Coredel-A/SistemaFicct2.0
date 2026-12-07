# TESTING_AND_QA_LOG.md
# Plan de Pruebas, Control de Calidad y Registro de Evidencias

> **Estado:** Este plan es heredado y sus casos específicos de transferencia, exclusividad de roles, máquina universal de estados, F1 ≥ 0.80 y umbral P ≥ 0.75 no son criterios vigentes. Derivar pruebas nuevas de requisitos y procesos aprobados; no registrar como fallida una regla que aún no ha sido confirmada.

> **Instrucción para el Agente de IA:**  
> Ningún módulo se considera terminado hasta que cumpla su **Criterio de Aceptación (Definition of Done - DoD)** y sus pruebas pasen al 100%. Debes registrar los comandos ejecutados y la evidencia de las pruebas en este archivo al concluir cada fase.

---

## 1. Criterios de Aceptación Globales (Definition of Done - DoD)

Para que una tarea o módulo se marque como completado en `IMPLEMENTATION_TRACKER.md`, debe cumplir estrictamente:
1. **Compilación Limpia:** 0 errores de compilación en Java 17, 0 errores de sintaxis en Python 3.10 y 0 errores de tipo en TypeScript (`tsc --noEmit`).
2. **Cobertura de Pruebas:**
   * Pruebas unitarias para todas las reglas de negocio y transiciones de estado.
   * Pruebas de integración para endpoints asegurados con roles JWT y RBAC.
   * Pruebas de contrato para la comunicación interna entre Spring Boot y FastAPI.
3. **Guardarraíles de Negocio Verificados:**
   * No existen transiciones ilegales en la Máquina de Estados de trámites.
   * La bitácora de auditoría registra toda mutación de datos.
   * El texto OCR extraído nace en estado `PENDIENTE_VALIDACION` y no se indexa en `tsvector` hasta su validación humana.
   * Los modelos solo se activarán conforme a criterios de evaluación aprobados para datos y propósito concretos.

---

## 2. Comandos Oficiales de Verificación

El agente de IA debe ejecutar estos comandos en sus respectivos directorios para validar el código:

| Componente | Directorio | Comando de Prueba | Criterio de Éxito |
| :--- | :--- | :--- | :--- |
| **`core-api`** | `/core-api` | `./mvnw clean test` | 0 tests fallidos, build SUCCESS |
| **`ai-worker-api`** | `/ai-worker-api` | `pytest -v --tb=short` | 100% de tests en verde |
| **`web-client`** | `/web-client` | `npm run build && npm run test` | Bundle generado sin errores de tipo |
| **Ecosistema Docker** | `/` | `docker compose up --build -d` | 4 contenedores en estado `healthy`/`running` |

---

## 3. Matriz de Pruebas Críticas Requeridas

### 3.1. Pruebas de Seguridad y RBAC (`core-api`)
* [ ] **TC-SEC-01 (Login exitoso):** Usuario con credenciales válidas recibe token JWT con claims `sub`, `rol` y tiempo de expiración. Registra `LOGIN_OK` en bitácora.
* [ ] **TC-SEC-02 (Login fallido):** Credenciales incorrectas devuelven `HTTP 401 Unauthorized`. Registra `LOGIN_FAIL` en bitácora.
* [ ] **TC-SEC-03 (Acceso no autorizado):** Usuario con `ROLE_AUXILIAR` intenta acceder a `/api/v1/auditoria` o aprobar un trámite y recibe `HTTP 403 Forbidden`.
* [ ] **TC-SEC-04 (Transferencia de Dirección ACID):** 
  * Director saliente transfiere el mando a un usuario válido con su clave correcta.
  * El nuevo usuario adquiere `ROLE_DIRECTOR`.
  * El director saliente pierde el rol activo de dirección.
  * Si ocurre un error a mitad de proceso, la transacción revierte todo (`ROLLBACK`).

### 3.2. Pruebas de la Máquina de Estados de Trámites (`core-api`)
* [ ] **TC-STM-01 (Transición legal inicial):** Trámite en `INGRESADO` pasa a `EN_VERIFICACION` por un Auxiliar.
* [ ] **TC-STM-02 (Transición ilegal bloqueada):** Intento de pasar de `INGRESADO` directamente a `APROBADO` debe lanzar `BusinessRuleException` (`HTTP 409 Conflict`).
* [ ] **TC-STM-03 (Dictamen previo obligatorio):** No se puede pasar a `APROBADO` o `RECHAZADO` si el trámite no se encuentra previamente en `CON_DICTAMEN`.
* [ ] **TC-STM-04 (Exclusividad del Director):** Solo `ROLE_DIRECTOR` puede ejecutar la transición hacia `APROBADO` o `RECHAZADO`.
* [ ] **TC-STM-05 (Inmutabilidad del historial):** Cada transición genera un registro en `historial_estados_tramite` con actor, fecha/hora y dictamen.

### 3.3. Pruebas del Motor OCR y Visión Artificial (`ai-worker-api`)
* [ ] **TC-OCR-01 (Seguridad de API Key):** Petición sin cabecera `X-Internal-Api-Key` devuelve `HTTP 403 Forbidden`.
* [ ] **TC-OCR-02 (Preprocesamiento y Extracción):** Procesamiento de una imagen de prueba devuelve `texto_extraido_crudo`, `nivel_confianza > 0` y la lista de filtros aplicados (`grayscale`, `gaussian_blur`, `otsu`, `deskew`).
* [ ] **TC-OCR-03 (No bloqueo del Event Loop):** Medición de concurrencia: dos peticiones simultáneas de OCR no bloquean otras peticiones de health check en FastAPI.

### 3.4. Pruebas de analítica y alertas (`ai-worker-api` + `core-api`)
* [ ] Validar que el análisis predictivo sea consultivo y que no altere oferta, cupos o decisiones automáticamente.
* [ ] Cuando se acuerden métricas y umbrales, probar sus fronteras con datos representativos y dejar documentado el método de evaluación.
* [ ] **TC-ML-03 (Atención de Alertas):** El registro de una decisión humana sobre una alerta cambia su estado a `ATENDIDA` y guarda el motivo en `atencion_alertas`.

---

## 4. Registro de Evidencias de Ejecución (Test Log)

*(El agente de IA debe registrar aquí las salidas reales de las pruebas ejecutadas en cada fase).*

### Registro 1: Inicialización
* **Fecha:** 2026-11-18
* **Módulo:** Infraestructura y especificaciones SDD
* **Resultado:** Planificación de pruebas definida. Pendiente de ejecución en Fase 1.

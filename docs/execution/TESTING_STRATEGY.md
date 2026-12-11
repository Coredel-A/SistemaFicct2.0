# TESTING_STRATEGY.md
# Estrategia Integral de Pruebas de Software (Testing Strategy)

## 0. Aplicabilidad y decisiones abiertas

La pirámide es una propuesta de calidad; los frameworks listados son candidatos sujetos al stack aprobado. Los escenarios deben derivarse de flujos y permisos validados. No son criterios aprobados los tiempos, límites de desempeño, valores F1, umbrales de semáforo, estados universales ni derechos exclusivos de un rol.

## 1. Pirámide de Pruebas del Sistema

La estrategia de aseguramiento de calidad (QA) implementa una **Pirámide de Pruebas Automatizadas**:

```text
               / \
              /   \
             / E2E \           <-- Playwright (Flujos completos de usuario)
            /───────\
           / Integr. \         <-- MockMvc + Testcontainers PostgreSQL / AsyncClient
          /───────────\
         /  Unitarias  \       <-- JUnit 5 + Mockito / Pytest / Vitest
        /───────────────\
```

---

## 2. Niveles de Prueba y Tecnologías Oficiales

### 2.1. Nivel 1: Pruebas Unitarias
* **Backend Java (`core-api`):**
  * **Frameworks:** JUnit 5 + Mockito + AssertJ.
  * **Alcance:** Validación de reglas confirmadas, fechas específicas registradas por oficio, historial de actuaciones y contratos de datos.
* **Microservicio Python (`ai-worker-api`):**
  * **Frameworks:** `pytest` + `pytest-asyncio`.
  * **Alcance:** Funciones de procesamiento de documentos y análisis con casos de prueba representativos; métricas de modelos solo después de acordar datos y evaluación.
* **Frontend React (`apps/web`):**
  * **Frameworks:** `vitest` + `@testing-library/react`.
  * **Alcance:** Comportamiento de componentes y formularios, permisos, estados (cargando, vacío, error) y cálculos. No evalúa la calidad visual.

---

### 2.2. Nivel 2: Pruebas de Integración y Persistencia Real
* **Base de datos de integración:**
  * Usar una instancia de PostgreSQL compatible con la versión elegida para validar migraciones y comportamiento real. Testcontainers es una alternativa a confirmar:
  * Definir la imagen y configuración de la base de pruebas cuando se apruebe la versión de PostgreSQL.
  * **Alcance:** Validar migraciones, restricciones y auditoría que hayan sido aprobadas; no probar como invariantes los índices o triggers aún propuestos.
* **Pruebas de API REST (MockMvc):**
  * Pruebas de endpoints verificando inyección de tokens JWT, códigos de respuesta HTTP (`200`, `201`, `400`, `401`, `403`, `409`) y envoltura estándar `ApiResponse<T>`.

---

### 2.3. Nivel 3: Pruebas End-to-End (E2E) con Playwright
* **Framework:** `playwright` (Chromium).
* **Flujos E2E:** Priorizar los recorridos internos aprobados para correspondencia, registro de trámites y seguimiento de respuestas externas. Los recorridos OCR/importación deben comprobar revisión humana; predicción y RPA se probarán cuando sus criterios estén definidos.

---

### 2.4. Revisión visual (CA-16)

* **Alcance:** toda tarea que cambie la interfaz, con la lista de [FRONTEND_UI_UX_STANDARDS.md](../design/FRONTEND_UI_UX_STANDARDS.md), §7, en un navegador real.
* **Datos:** ficticios o de desarrollo autorizados. Las capturas no se versionan si muestran datos personales.

---

## 3. Matriz de Comandos de Ejecución

```bash
# 1. Pruebas Backend Java
cd core-api
./mvnw clean test

# 2. Pruebas Microservicio Python
cd ai-worker-api
pytest -v

# 3. Pruebas Unitarias Frontend React
cd apps/web
npm test

# 4. Pruebas E2E completas
npm run test:e2e
```

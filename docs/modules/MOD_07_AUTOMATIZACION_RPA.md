# MOD_07_AUTOMATIZACION_RPA.md
# Especificación Funcional: Automatización Robótica de Procesos (RPA) y Generación de Reportes

> **Estado:** RPA y generación asistida de reportes forman parte del alcance objetivo. Las herramientas, flujos concretos, reintentos, calendarios, formatos oficiales y usuarios autorizados de este documento son propuestas. Las tareas deberán registrar estado/resultado y fallar de forma visible; ningún borrador o archivo generado constituye aprobación, firma o envío automático. Se requiere revisión humana para acciones con efecto administrativo.

## 1. Alcance y Casos de Uso Vinculados
Este módulo implementa tareas automatizadas desatendidas mediante robots de software basados en **Playwright** y **WeasyPrint** / **ReportLab**: consolidación periódica de correspondencia, generación masiva de reportes oficiales en PDF con formato institucional y gestión de incidencias y reejecuciones.

* **Casos de Uso canónicos relacionados:**
  * `CU-31`: Ejecutar y consultar una consolidación o generación automatizada.
  * `CU-32`: Revisar resultados, gestionar incidencias y reintentar una ejecución automatizada.
  * La generación masiva de PDF, preparación de correos y consolidación de correspondencia son ejemplos propuestos de flujos, no capacidades aprobadas por separado.

---

## 2. Reglas Inmutables de Negocio (Guardarraíles)

1. **Soberanía y Revisión Humana:**
   * Los resultados que puedan tener efecto administrativo requieren revisión humana. Los nombres de roles de ejemplo no constituyen una matriz aprobada.
2. **Resiliencia y errores visibles:**
   * Cada ejecución debe informar estado, resultado y errores. La política y número de reintentos se definirán según el flujo para evitar duplicar operaciones.
3. **Almacenamiento controlado:**
   * Los resultados deben guardarse a través del backend y el proveedor seleccionado, aplicando los controles de acceso acordados.

---

## 3. Especificación Técnica Microservicio (`ai-worker-api`)

### 3.1. Flujos de Automatización (`engines/rpa/`)
* **Herramientas, formato de informes, flujos y endpoint:** pendientes de evaluación y aprobación técnica/funcional. Los ejemplos heredados no son especificaciones de ejecución.

---

## 4. Especificación Técnica Frontend (`web-client`)

### 4.1. Módulo `features/rpa/`
* **Vista `RpaMonitorPage.tsx`:**
  * Tabla con historial de ejecuciones: Tipo de flujo, funcionario que lo ejecutó, fecha/hora, registros procesados, registros con error y badge de estado (`EN_PROCESO`, `COMPLETADO`, `FALLIDO`).
  * Botón **"Lanzar Consolidación RPA"** con modal de parámetros (rango de fechas, incluir concluidos).
  * Enlace directo para previsualizar y descargar el PDF oficial generado.
  * Una acción de reintento solo podrá incorporarse con política de idempotencia, autorización y errores validada (CU-32).

---

## 5. Pruebas y Criterios de Aceptación
1. Ejecutar un flujo aprobado y verificar que el resultado pueda revisarse y descargarse con autorización.
2. Simular un fallo y comprobar que se informe el error y que un reintento no duplique operaciones.
3. Validar que el botón de reejecución en el frontend reactive el flujo y actualice el registro correspondiente.

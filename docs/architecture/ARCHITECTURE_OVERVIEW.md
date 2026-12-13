# ARCHITECTURE_OVERVIEW.md
# Visión General de la Arquitectura Objetivo del Sistema (Modelo C4)

> **Alcance actualizado el 2026-12-13:** este borrador arquitectónico antecede a DEC-F-025. RPA, asistente de consulta y voz mencionados en sus diagramas/descripciones están retirados y no deben implementarse. El alcance vigente de analítica/predicción y dashboard se define en DEC-F-025, la especificación consolidada y el roadmap.

## 1. Propósito y Principios de Diseño
Este documento describe una propuesta de arquitectura para el **Sistema Web de Gestión Administrativa de la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)** mediante el enfoque del **Modelo C4** (Contexto, Contenedores, Componentes). Sus decisiones quedan subordinadas al SDD y a los ADR aceptados.

---

## 2. Nivel 1: Diagrama de Contexto del Sistema

```mermaid
C4Context
    title Diagrama de Contexto del Sistema (Nivel 1 C4)

    Person(director, "Director de Carrera", "Máxima autoridad ejecutiva y decisoria.")
    Person(coord, "Coordinador Académico", "Supervisión de oferta, materias y dictamen de trámites.")
    Person(auxiliar, "Auxiliar de Ventanilla", "Atención en ventanilla, correspondencia y validación OCR.")

    System(sistema_ficct, "Sistema de Gestión Administrativa FICCT", "Gestiona procesos internos e integra OCR, alertas predictivas, RPA y asistente inteligente.")

    System_Ext(storage, "Almacenamiento documental", "Almacenamiento persistente para documentos originales y archivos generados; proveedor por confirmar.")

    Rel(director, sistema_ficct, "Consulta KPIs, aprueba trámites, gestiona alertas", "HTTPS/Web")
    Rel(coord, sistema_ficct, "Planifica semestres, emite dictámenes técnicos", "HTTPS/Web")
    Rel(auxiliar, sistema_ficct, "Registra correspondencia, digitaliza y valida OCR", "HTTPS/Web")

    Rel(sistema_ficct, storage, "Almacena y recupera documentos autorizados", "Interfaz de almacenamiento segura")
```

---

## 3. Nivel 2: Diagrama de Contenedores

```mermaid
C4Container
    title Diagrama de Contenedores (Nivel 2 C4)

    Container(web_client, "web-client", "React, TypeScript, Vite, Nginx", "Interfaz web interna para Dirección, Coordinación y Secretaría.")
    Container(core_api, "core-api", "Java, Spring Boot", "Monolito modular: reglas de negocio, permisos, transacciones, auditoría y API para el cliente.")
    Container(ai_worker, "ai-worker-api / workers", "Python, FastAPI y procesos de trabajo", "Servicios especializados para OCR, predicción, asistente y automatización RPA.")
    Container(job_control, "Control de trabajos", "API de trabajos y mecanismo de cola por definir", "Registra trabajos largos, estados, resultados, errores y reintentos controlados.")
    ContainerDb(database, "db", "PostgreSQL", "Persistencia relacional, búsqueda textual, metadatos, estados de trabajo y auditoría.")
    Container(storage, "document_storage", "Almacenamiento persistente; proveedor por definir", "Repositorio de originales y archivos derivados.")

    Rel(web_client, core_api, "Peticiones API autenticadas", "JSON / HTTPS")
    Rel(core_api, database, "Lectura y escritura transaccional; migraciones versionadas", "TCP")
    Rel(core_api, ai_worker, "Consulta autorizada y administración de trabajos especializados", "HTTP interno")
    Rel(core_api, job_control, "Crea y consulta trabajos", "API interna")
    Rel(job_control, ai_worker, "Entrega trabajos de OCR, predicción, RPA o asistente", "Mecanismo interno por definir")
    Rel(core_api, storage, "Gestiona metadatos y acceso autorizado a archivos", "Interfaz segura")
    Rel(ai_worker, storage, "Procesa archivos mediante identificadores o acceso temporal controlado", "Interfaz segura")
```

---

## 4. Topología en Estrella y Reglas de Flujo de Datos

1. **Unicidad de la Frontera Externa:**
   * El navegador web (`web-client`) **únicamente se comunica con `core-api`**.
   * `ai-worker-api` reside en una red interna privada de Docker (`ficct_network`) y no expone ningún puerto al host público.
2. **Orquestación Transaccional:**
   * Para OCR, RPA y análisis de duración significativa, `core-api` valida permisos, registra un trabajo y devuelve un identificador consultable. El worker procesa el trabajo y comunica su resultado; el backend conserva estado y trazabilidad.
   * El usuario revisa el resultado OCR y valida el texto antes de que pueda indexarse para búsqueda. El asistente ejecuta consultas permitidas mediante `core-api`; no obtiene acceso directo a la base de datos.
3. **Manejo de Archivos:**
   * La ubicación de almacenamiento (volumen persistente u object storage) queda por confirmar según infraestructura y política institucional.
   * Java conserva la autorización y entrega al worker identificadores opacos o acceso temporal acotado. No se aceptan rutas locales arbitrarias ni URL de descarga suministradas libremente por el usuario.
   * No se presupone que los contenedores compartan directamente un sistema de archivos. La implementación elegida debe permitir conservar el original y auditar los archivos derivados.
4. **Procesamiento especializado:**
   * OCR, análisis predictivo, asistente y RPA forman parte de la arquitectura objetivo. Los trabajos largos se registran con estado y resultado para que la interfaz no dependa de una petición HTTP abierta durante todo el procesamiento.
   * La tecnología de cola y la forma de desplegar los procesos especializados quedan por definir; la separación lógica entre API, trabajos y núcleo transaccional se conserva.
   * Debe garantizarse que un trabajo aceptado no se pierda si falla la publicación a la cola o se reinicia un servicio. El patrón outbox u otra estrategia durable se evaluará al seleccionar el mecanismo de trabajos.

5. **Notificaciones:**
   * Las alertas operativas se muestran dentro del sistema a los usuarios internos. No se presupone envío de correo ni notificaciones automáticas a estudiantes o docentes en la primera versión.

---

## 5. Estrategia de Resiliencia y Fallos

* **Aislamiento de Cómputo:** El procesamiento OCR, RPA y analítico no debe bloquear transacciones administrativas. Los procesos intensivos se ejecutarán en workers controlados y podrán limitarse de forma independiente.
* **Manejo de Timeouts y Reintentos:** Las peticiones interactivas no esperarán el tiempo completo de trabajos largos. Se consultará su estado mediante un identificador. Los reintentos se aplicarán solo a tareas idempotentes o protegidas contra duplicados.
* **Auditoría:** Los eventos de auditoría deben registrar actor, acción, resultado y entidad afectada sin exponer datos sensibles. La escritura separada puede ayudar a conservar ciertos intentos fallidos, pero no garantiza por sí sola inmutabilidad absoluta; deben definirse permisos y controles de acceso a la base de datos.

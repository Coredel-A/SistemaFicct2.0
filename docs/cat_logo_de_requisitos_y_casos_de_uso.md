# Catálogo de Requisitos y Casos de Uso

> **Documento histórico:** este catálogo corresponde a una versión anterior. Sus identificadores, prioridades, reglas y tecnologías no son vigentes. La única fuente actual de RF/RNF/CU es [ESPECIFICACION_CONSOLIDADA_SISTEMA.md](./ESPECIFICACION_CONSOLIDADA_SISTEMA.md), con RF-01–RF-33, RNF-01–RNF-18 y CU-01–CU-34. Se conserva únicamente como antecedente.

## 1. Requisitos Funcionales (RF-01 a RF-28)

* **RF-01:** Autenticar usuarios y control de sesiones *(M1 · Seguridad, Cuentas y Trazabilidad | Prioridad: Alta)*
* **RF-02:** Registrar cuentas individuales de usuario *(M1 · Seguridad, Cuentas y Trazabilidad | Prioridad: Media)*
* **RF-03:** Administrar cuentas, roles y permisos institucionales (RBAC) *(M1 · Seguridad, Cuentas y Trazabilidad | Prioridad: Alta)*
* **RF-04:** Transferir de forma controlada la autoridad de Dirección de Carrera *(M1 · Seguridad, Cuentas y Trazabilidad | Prioridad: Media)*
* **RF-05:** Gestionar oficios y correspondencia institucional *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-06:** Gestionar documentos y expedientes administrativos *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-07:** Controlar el ciclo de vida de trámites mediante State Machine *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-08:** Gestionar trámites y solicitudes estudiantiles *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-09:** Configurar tipos de trámite, requisitos documentales y plazos de atención *(M2 · Gestión Administrativa y Documental | Prioridad: Media)*
* **RF-10:** Gestionar planificación académica semestral (materias, grupos y cupos) *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-11:** Registrar y consultar migraciones entre planes de estudio *(M2 · Gestión Administrativa y Documental | Prioridad: Media)*
* **RF-12:** Gestionar carga docente y antecedentes de cobertura horaria *(M2 · Gestión Administrativa y Documental | Prioridad: Media)*
* **RF-13:** Gestionar registros históricos de titulados de la carrera *(M2 · Gestión Administrativa y Documental | Prioridad: Media)*
* **RF-14:** Gestionar investigaciones y trabajos de grado *(M2 · Gestión Administrativa y Documental | Prioridad: Media)*
* **RF-15:** Gestionar seguimiento del Plan Operativo Anual (POA) *(M2 · Gestión Administrativa y Documental | Prioridad: Media)*
* **RF-16:** Gestionar eventos, talleres y seminarios académicos institucionales *(M2 · Gestión Administrativa y Documental | Prioridad: Baja)*
* **RF-17:** Procesar documentos digitalizados mediante OCR (Requisito Estrella) *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-18:** Revisar y validar texto extraído mediante panel dual interactivo OCR (Requisito Estrella) *(M2 · Gestión Administrativa y Documental | Prioridad: Alta)*
* **RF-19:** Realizar búsqueda avanzada estructurada y parametrizada con filtros facetados *(M3 · Consulta, Analítica e Innovación | Prioridad: Media)*
* **RF-20:** Realizar búsqueda semántica por lenguaje natural e indexación vectorial *(M3 · Consulta, Analítica e Innovación | Prioridad: Baja)*
* **RF-21:** Consultar información mediante asistente inteligente interactivo (texto y voz) *(M3 · Consulta, Analítica e Innovación | Prioridad: Baja)*
* **RF-22:** Generar alertas administrativas automáticas por plazos y vencimientos *(M3 · Consulta, Analítica e Innovación | Prioridad: Media)*
* **RF-23:** Generar alertas predictivas de cupos mediante Machine Learning (Requisito Estrella) *(M3 · Consulta, Analítica e Innovación | Prioridad: Alta)*
* **RF-24:** Consultar y gestionar panel central de alertas predictivas y operativas (Requisito Estrella) *(M3 · Consulta, Analítica e Innovación | Prioridad: Alta)*
* **RF-25:** Ejecutar consolidación periódica de correspondencia mediante RPA *(M3 · Consulta, Analítica e Innovación | Prioridad: Media)*
* **RF-26:** Supervisar resultados, gestionar incidencias y compilar reportes PDF mediante RPA *(M3 · Consulta, Analítica e Innovación | Prioridad: Media)*
* **RF-27:** Visualizar Dashboard directivo consolidado y exportar reportes estadísticos *(M3 · Consulta, Analítica e Innovación | Prioridad: Media)*
* **RF-28:** Registrar y consultar bitácora de auditoría inmutable de operaciones *(M1 · Seguridad, Cuentas y Trazabilidad | Prioridad: Alta)*

---

## 2. Requisitos No Funcionales (RNF-01 a RNF-18)

* **RNF-01 (Usabilidad):** La interfaz web en React deberá aplicar principios de diseño consistentes con la identidad corporativa de la FICCT, tipografía legible y navegación intuitiva por menús contextuales. *(Prioridad: Media)*
* **RNF-02 (Compatibilidad):** La plataforma deberá operar de manera uniforme y sin desconfiguraciones visuales en versiones actuales de Google Chrome, Microsoft Edge y Mozilla Firefox. *(Prioridad: Alta)*
* **RNF-03 (Seguridad de Claves):** Las contraseñas de los usuarios deberán almacenarse en PostgreSQL aplicando funciones criptográficas de hash unidireccional salted (BCrypt con factor de costo 12). *(Prioridad: Alta)*
* **RNF-04 (Autorización Server-Side):** Toda solicitud HTTP hacia los endpoints protegidos deberá validar obligatoriamente la firma del JWT y los roles asignados en el backend Spring Boot. *(Prioridad: Alta)*
* **RNF-05 (Comunicación Cifrada):** En entorno de producción, todo el tráfico entre cliente y servidor deberá estar cifrado mediante el protocolo HTTPS con TLS 1.3. *(Prioridad: Alta)*
* **RNF-06 (Inmutabilidad de Auditoría):** Los registros de auditoría no podrán ser modificados ni eliminados a través de las interfaces ni servicios ordinarios de la aplicación. *(Prioridad: Alta)*
* **RNF-07 (Integridad transaccional):** Los cambios de estado de trámites y sus bitácoras asociadas deberán persistirse dentro de una única transacción atómica ACID (`@Transactional`). *(Prioridad: Alta)*
* **RNF-08 (Disponibilidad Operativa):** El sistema deberá mantener una disponibilidad del 99% durante la jornada administrativa habitual de la Dirección de Sistemas. *(Prioridad: Alta)*
* **RNF-09 (Respaldo de Información):** El sistema deberá contar con scripts automatizados de copia de seguridad diaria de la base de datos relacional y de los archivos digitalizados adjuntos. *(Prioridad: Alta)*
* **RNF-10 (Mantenibilidad):** El código fuente deberá desarrollarse bajo una separación estricta de capas (controladores, servicios, repositorios y microservicios), documentando contratos REST con OpenAPI/Swagger. *(Prioridad: Media)*
* **RNF-11 (Observabilidad y Logs):** Todos los componentes deberán generar registros técnicos de errores y eventos con niveles estandarizados (INFO, WARN, ERROR) sin incluir datos sensibles ni contraseñas. *(Prioridad: Media)*
* **RNF-12 (Privacidad de Datos):** Los servicios especializados de OCR y Machine Learning recibirán únicamente los parámetros y archivos estrictamente necesarios para su procesamiento. *(Prioridad: Alta)*
* **RNF-13 (Calidad y Supervisión OCR):** El motor de OCR deberá asociar un índice de confianza por palabra; cuando el nivel de legibilidad sea bajo, el documento se marcará visualmente para revisión prioritaria. *(Prioridad: Alta)*
* **RNF-14 (Explicabilidad Predictiva):** Toda alerta predictiva de déficit de cupos deberá exhibir los factores y variables determinantes que justificaron la estimación (probabilidad calculada, reprobaciones previas). *(Prioridad: Media)*
* **RNF-15 (Degradación Controlada):** Si el servicio de Python sufriera una caída, el backend en Spring Boot continuará permitiendo el registro y gestión manual de expedientes sin bloquear el acceso general. *(Prioridad: Alta)*
* **RNF-16 (Accesibilidad Básica):** Todos los controles interactivos de la interfaz deberán contar con etiquetas descriptivas, foco visual y soporte para navegación básica mediante teclado. *(Prioridad: Media)*
* **RNF-17 (Despliegue Reproducible):** La arquitectura completa (PostgreSQL, Spring Boot, React y FastAPI) deberá empaquetarse en contenedores reproducibles mediante Docker y Docker Compose. *(Prioridad: Media)*
* **RNF-18 (Aislamiento Institucional):** El sistema garantizará que toda la información corresponda estrictamente al dominio administrativo y académico de la Dirección de Carrera de Ingeniería en Sistemas. *(Prioridad: Alta)*

---

## 3. Requisitos de Interfaces (RI-01 a RI-11)

* **RI-01 (Interfaz de usuario web):** El sistema deberá presentar una interfaz web adaptable, orientada principalmente al uso desde computadoras de la Dirección.
* **RI-02 (API frontend-backend):** React deberá comunicarse con Spring Boot mediante servicios HTTP/REST utilizando estructuras JSON.
* **RI-03 (Backend-base de datos):** Spring Boot deberá controlar las operaciones principales de lectura y escritura sobre PostgreSQL.
* **RI-04 (Backend-servicio OCR):** Spring Boot deberá comunicarse con el servicio Python encargado del procesamiento OCR mediante una interfaz controlada.
* **RI-05 (Backend-servicio de alertas):** Spring Boot deberá proporcionar al servicio predictivo únicamente los datos necesarios para realizar el análisis correspondiente.
* **RI-06 (Backend-agente IA):** La comunicación con el agente de IA deberá realizarse mediante una interfaz controlada por el backend.
* **RI-07 (Interfaz de archivos):** El sistema deberá permitir cargar documentos en formatos autorizados y mantener su relación con los registros correspondientes.
* **RI-08 (Interfaz OCR):** El usuario deberá poder visualizar el documento original junto con el texto extraído cuando corresponda.
* **RI-09 (Interfaz de alertas):** El sistema deberá mostrar las alertas mediante dashboard, listado o indicadores visuales que permitan acceder a su información relacionada.
* **RI-10 (Interfaz de exportación):** Los reportes podrán exportarse a PDF y/o formatos compatibles con hojas de cálculo según el tipo de reporte.
* **RI-11 (Comunicación segura):** Las interfaces expuestas en producción deberán utilizar mecanismos seguros de comunicación.

---

## 4. Requisitos de Base de Datos (RBD-01 a RBD-15)

* **RBD-01:** La información estructurada principal deberá almacenarse utilizando PostgreSQL.
* **RBD-02:** Las relaciones entre las entidades deberán aplicar integridad referencial cuando corresponda.
* **RBD-03:** Los trámites deberán conservar el estado actual y un historial de los estados anteriores.
* **RBD-04:** Los documentos deberán conservar metadatos que permitan identificar su tipo, fecha, procedencia y registro relacionado.
* **RBD-05:** Los documentos procesados mediante OCR deberán mantener asociación con el texto extraído.
* **RBD-06:** Cuando el texto OCR sea corregido por un usuario autorizado, deberá mantenerse como mínimo la referencia al documento original y la versión utilizada para búsqueda.
* **RBD-07:** Las alertas deberán conservar fecha de generación, tipo, prioridad, estado y registro o módulo relacionado.
* **RBD-08:** Las alertas predictivas deberán conservar los datos de referencia suficientes para identificar el análisis o criterio que originó la alerta.
* **RBD-09:** Las operaciones auditables deberán registrar usuario o componente, fecha/hora, acción y entidad afectada.
* **RBD-10:** Los identificadores definidos como únicos por regla de negocio deberán protegerse mediante restricciones o validaciones equivalentes.
* **RBD-11:** Los registros deberán conservar fecha de creación y última modificación cuando corresponda.
* **RBD-12:** La eliminación física de información histórica y registros de auditoría no deberá estar disponible como operación ordinaria.
* **RBD-13:** Los campos utilizados frecuentemente en consultas deberán poder indexarse para mejorar el rendimiento de búsqueda.
* **RBD-14:** El texto extraído mediante OCR deberá poder utilizarse para búsqueda textual sin reemplazar el documento original.
* **RBD-15:** La base de datos deberá disponer de un procedimiento documentado de respaldo y restauración.

---

## 5. Restricciones de Diseño (RD-01 a RD-14)

* **RD-01:** El backend principal será desarrollado utilizando Java y Spring Boot.
* **RD-02:** La interfaz web será desarrollada utilizando React.
* **RD-03:** PostgreSQL será utilizado como sistema gestor de base de datos relacional.
* **RD-04:** Los servicios especializados para alertas predictivas y OCR se implementarán principalmente mediante Python y podrán utilizar FastAPI como interfaz de comunicación.
* **RD-05:** Los servicios especializados no tendrán acceso irrestricto a PostgreSQL.
* **RD-06:** La lógica de negocio, autorización y validación principal deberá mantenerse en el backend.
* **RD-07:** El ciclo de vida de los trámites deberá gestionarse mediante estados y transiciones explícitamente definidas.
* **RD-08:** El módulo OCR deberá mantener separado el archivo original del texto generado.
* **RD-09:** Las alertas predictivas deberán funcionar como mecanismo de apoyo y no como ejecutor automático de acciones administrativas.
* **RD-10:** El agente de IA se considerará un componente complementario y deberá integrarse mediante interfaces controladas.
* **RD-11:** La comunicación entre frontend y backend utilizará servicios HTTP/REST y datos estructurados, salvo que durante el diseño se justifique un mecanismo distinto.
* **RD-12:** El proyecto deberá utilizar Git para control de versiones.
* **RD-13:** Las credenciales y configuraciones sensibles no deberán almacenarse directamente en el repositorio de código fuente.
* **RD-14:** El despliegue deberá permitir separar al menos frontend, backend, base de datos y servicios especializados, aunque durante pruebas puedan ejecutarse en una misma infraestructura.

---

## 6. Requisitos de Rendimiento (RR-01 a RR-09)

* **RR-01 (Operaciones comunes):** Las operaciones de consulta o actualización que no invoquen servicios especializados deberán responder normalmente en un tiempo aproximado no superior a 3 segundos bajo condiciones normales de prueba.
* **RR-02 (Búsqueda estructurada):** Las búsquedas sobre registros administrativos deberán devolver la primera página de resultados en un tiempo aproximado no superior a 4 segundos bajo el conjunto de datos utilizado en pruebas.
* **RR-03 (Procesamiento OCR):** El procesamiento OCR deberá generar un resultado o mensaje de error controlado dentro de un tiempo razonable según el tamaño y calidad del documento.
* **RR-04 (Consulta de alertas):** El listado de alertas deberá cargarse en un tiempo similar al de las demás consultas administrativas.
* **RR-05 (Generación predictiva):** Los procesos de análisis predictivo deberán ejecutarse sin bloquear la navegación normal del usuario cuando su duración sea superior a una operación interactiva común.
* **RR-06 (Reportes):** Los reportes estándar deberán generarse dentro de un tiempo aceptable para el volumen de información utilizado durante las pruebas.
* **RR-07 (Usuarios concurrentes):** La primera versión deberá soportar simultáneamente a los usuarios previstos para la operación de la Dirección sin producir errores atribuibles a saturación.
* **RR-08 (Interfaz principal):** La pantalla principal autenticada deberá encontrarse disponible para interacción dentro de un tiempo razonable desde una red de prueba estable.
* **RR-09 (Recuperación ante fallo):** El sistema deberá permitir restaurar la información utilizando el respaldo disponible conforme al procedimiento definido.

---

## 7. Casos de Uso (CU-01 a CU-37)

* **CU-01:** Gestionar cuenta y acceso *(Prioridad: Fácil)*
* **CU-02:** Gestionar roles y permisos institucionales *(Prioridad: Medio)*
* **CU-03:** Consultar bitácora de auditoría *(Prioridad: Fácil)*
* **CU-04:** Transferir autoridad de Dirección *(Prioridad: Medio)*
* **CU-05:** Gestionar correspondencia institucional *(Prioridad: Medio)*
* **CU-06:** Gestionar seguimiento de correspondencia *(Prioridad: Medio)*
* **CU-07:** Gestionar documentos digitales *(Prioridad: Medio)*
* **CU-08:** Gestionar expedientes administrativos *(Prioridad: Medio)*
* **CU-09:** Registrar trámite o solicitud estudiantil *(Prioridad: Fácil)*
* **CU-10:** Gestionar requisitos y documentación del trámite *(Prioridad: Medio)*
* **CU-11:** Ejecutar actuaciones sobre un trámite (State Machine) *(Prioridad: Alto)*
* **CU-12:** Consultar seguimiento e historial de trámites *(Prioridad: Fácil)*
* **CU-13:** Gestionar planificación académica semestral *(Prioridad: Medio)*
* **CU-14:** Gestionar materias, grupos y cupos *(Prioridad: Medio)*
* **CU-15:** Gestionar registros de migración entre planes de estudio *(Prioridad: Alto)*
* **CU-16:** Gestionar carga docente y antecedentes de cobertura *(Prioridad: Medio)*
* **CU-17:** Gestionar registros de titulados *(Prioridad: Fácil)*
* **CU-18:** Gestionar investigaciones y trabajos de grado *(Prioridad: Medio)*
* **CU-19:** Gestionar seguimiento del POA *(Prioridad: Medio)*
* **CU-20:** Gestionar eventos y talleres institucionales *(Prioridad: Fácil)*
* **CU-21:** Procesar documentos mediante OCR *(Prioridad: Alto)*
* **CU-22:** Revisar y validar texto extraído mediante OCR *(Prioridad: Medio)*
* **CU-23:** Realizar búsqueda avanzada *(Prioridad: Medio)*
* **CU-24:** Realizar búsqueda semántica *(Prioridad: Alto)*
* **CU-25:** Consultar información mediante asistente inteligente *(Prioridad: Alto)*
* **CU-26:** Consultar Dashboard institucional *(Prioridad: Medio)*
* **CU-27:** Generar y exportar reportes *(Prioridad: Medio)*
* **CU-28:** Consultar alertas administrativas y predictivas *(Prioridad: Alto)*
* **CU-29:** Realizar Análisis Predictivo *(Prioridad: Alto)*
* **CU-30:** Registrar atención de alertas *(Prioridad: Fácil)*
* **CU-31:** Ejecutar consolidación de correspondencia mediante RPA *(Prioridad: Alto)*
* **CU-32:** Revisar y validar resultados de ejecución RPA *(Prioridad: Medio)*
* **CU-33:** Consultar registros mediante filtros convencionales *(Prioridad: Fácil)*
* **CU-34:** Generar informes PDF mediante RPA *(Prioridad: Medio)*
* **CU-35:** Preparar borradores de correo con documentos *(Prioridad: Medio)*
* **CU-36:** Consultar resultados e incidencias RPA *(Prioridad: Medio)*
* **CU-37:** Gestionar incidencias y reejecuciones RPA *(Prioridad: Alto)*
# Funciones de los Componentes Inteligentes y de Automatización en el Sistema

**Proyecto:** Sistema Web de Gestión Administrativa con Alertas Predictivas y Reconocimiento Óptico de Caracteres (OCR) — Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM).

En la arquitectura del sistema, estas cuatro tecnologías se alojan en la **Capa 4 (Microservicios Especializados en Python / FastAPI)**, desacopladas del backend central en Spring Boot. Esto garantiza **degradación controlada** (si alguno de estos servicios falla, el sistema administrativo principal sigue operando con normalidad) y **soberanía humana** (ninguno toma decisiones administrativas autónomas).

---

## 1. Reconocimiento Óptico de Caracteres (OCR)
*Clasificación: Valor Agregado Principal (Tecnología Estrella).*

### ¿Qué problema resuelve?
La Dirección de Carrera acumula resoluciones, oficios, certificados y actas históricas guardadas únicamente como imágenes escaneadas o fotografías (PDF rasterizados, JPG, PNG), cuyo contenido no se puede buscar ni copiar, obligando a revisiones manuales lentas.

### Funciones que cumple en el sistema
1. **Ingesta y preprocesamiento de imágenes (OpenCV):** Antes de leer el texto, limpia y optimiza el documento mediante conversión a escala de grises, reducción de ruido (filtro Gaussiano), binarización adaptativa (Método de Otsu) y corrección geométrica de inclinación (*Deskew*).
2. **Extracción automática de texto (Tesseract OCR):** Utiliza redes neuronales LSTM entrenadas en español (`spa.traineddata`) para transformar las imágenes de documentos mecanografiados en texto plano, calculando un porcentaje de confianza por palabra y por página.
3. **Validación humana supervisada (Visor Dual en React):** Muestra la imagen original a la izquierda y el texto extraído editable a la derecha (resaltando palabras dudosas) para que el personal administrativo corrija errores ortográficos, siglas o números de registro antes de aprobarlo.
4. **Indexación para búsqueda instantánea (PostgreSQL):** Solo cuando un humano valida el texto, un *trigger* en PostgreSQL (`trg_procesos_ocr_vector`) genera el vector de búsqueda (`tsvector`), permitiendo localizar cualquier expediente antiguo por palabras clave dentro de su contenido en milisegundos.

### Límites y reglas de seguridad
* Está calibrado para documentos **impresos o mecanografiados** (no garantiza lectura de escritura manuscrita).
* **Nunca reemplaza ni altera el archivo original**; el texto extraído se guarda por separado.
* Exige validación humana obligatoria antes de quedar indexado oficialmente.

---

## 2. Alertas Predictivas (Machine Learning)
*Clasificación: Valor Agregado Principal (Tecnología Estrella).*

### ¿Qué problema resuelve?
La planificación de grupos y cupos semestrales suele ser reactiva y empírica, provocando saturación y déficit de cupos en asignaturas de alta demanda durante las inscripciones.

### Funciones que cumple en el sistema
1. **Análisis de datos históricos:** Procesa series históricas de la carrera (últimos 4 semestres) usando `Pandas`, `NumPy` y `scikit-learn`, evaluando variables clave como:
   * Estudiantes habilitados por aprobación de prerrequisitos.
   * Tasas históricas de reprobación y abandono.
   * Estacionalidad (primer vs. segundo semestre).
   * Cupos ofertados planificados y demanda insatisfecha previa.
2. **Predicción de sobredemanda (Random Forest Classifier):** Calcula para cada asignatura la demanda estudiantil proyectada, el déficit estimado de cupos y la probabilidad de saturación.
3. **Semaforización y explicabilidad en el Dashboard:** Presenta el riesgo de forma visual para el Director de Carrera:
   * **ROJO (Crítico):** Probabilidad de sobredemanda $\ge 75\%$.
   * **AMARILLO (Advertencia):** Probabilidad entre $50\%$ y $74\%$.
   * **VERDE (Normal):** Probabilidad $< 50\%$.
   * Muestra los factores determinantes que explican por qué se generó la alerta.
4. **Complemento con Alertas Administrativas:** Convive en el mismo panel con las alertas operativas basadas en reglas (que avisan sobre trámites próximos a vencer o en mora).

### Límites y reglas de seguridad
* Exige una métrica de validación mínima de $F1 \ge 0.80$ para operar en producción.
* Tiene carácter **estrictamente consultivo**: advierte y sugiere acciones (como abrir un grupo paralelo), pero **nunca abre grupos ni modifica la oferta académica de forma automática**.

---

## 3. Automatización Robótica de Procesos (RPA)
*Clasificación: Componente Tecnológico Complementario.*

### ¿Qué problema resuelve?
Reduce la carga operativa del personal administrativo en tareas ofimáticas repetitivas y propensas a error humano, como recopilar correspondencia mensual o armar informes periódicos manualmente.

### Funciones que cumple en el sistema
1. **Consolidación periódica de correspondencia:** Mediante un trabajador automatizado en **Python + Playwright**, recopila, tabula y clasifica automáticamente los oficios recibidos y emitidos de un periodo, detectando duplicados o pendientes de respuesta.
2. **Generación masiva de informes PDF (Dossier Institucional):** Compila automáticamente reportes oficiales en formato PDF con el membrete institucional de la FICCT-UAGRM, firmándolos con un hash criptográfico **SHA-256** para garantizar su integridad.
3. **Preparación de borradores de correo:** Arma borradores de correo electrónico con plantillas y documentos adjuntos del repositorio, dejándolos listos para revisión.
4. **Monitoreo, bitácora y gestión de incidencias:** Registra cada ejecución (duración, registros procesados, errores) y permite reejecutar procesos fallidos.

### Límites y reglas de seguridad
* **Idempotencia:** Si ocurre un fallo o reintento, no duplica registros ni corrompe la base de datos.
* **Acceso mediado (mínimo privilegio):** El robot no accede directamente a PostgreSQL; consume datos únicamente a través de endpoints REST protegidos del backend Spring Boot.
* **Supervisión humana obligatoria:** No firma resoluciones, no aprueba trámites y **no envía correos automáticamente** sin la confirmación expresa de un funcionario.

---

## 4. Agente Inteligente (Asistente de Texto y Voz)
*Clasificación: Componente Tecnológico Complementario.*

### ¿Qué problema resuelve?
Evita que el Director, Coordinador o personal de apoyo tengan que navegar por múltiples menús y filtros complejos para obtener respuestas rápidas sobre trámites, normativa, docentes o cupos.

### Funciones que cumple en el sistema
1. **Interacción multimodal (Texto y Voz):** Permite escribir consultas en un chat o dictarlas por micrófono mediante Reconocimiento Automático del Habla (**ASR**), que transcribe el audio a texto.
2. **Comprensión de lenguaje natural (PLN / NLP):** Interpreta la intención del usuario (ej. *consultar estado de un trámite*, *filtrar cupos de una materia*, *buscar un documento*) y extrae entidades clave (código de expediente, sigla de materia, nombre de estudiante o fechas).
3. **Búsqueda semántica y respuestas contextualizadas:** Traduce la intención en consultas estructuradas hacia el backend y devuelve respuestas claras con enlaces directos a los registros correspondientes (con opción de lectura por voz).

### Límites y reglas de seguridad
* **Sin acceso directo a la base de datos:** No tiene credenciales de PostgreSQL ni puede generar o ejecutar consultas SQL libres.
* **Respeto estricto a roles (RBAC):** Todas sus consultas pasan por Spring Boot, por lo que solo muestra información que el usuario autenticado tiene permiso de ver.
* **Estrictamente consultivo:** No puede modificar estados de trámites, crear usuarios ni emitir resoluciones.

---

## Resumen Comparativo Rápido (Para la Defensa)

| Componente | Rol en el Proyecto | Tecnología Clave | Función Principal | Control Humano |
| :--- | :--- | :--- | :--- | :--- |
| **OCR** | Estrella | OpenCV + Tesseract (LSTM) | Extraer texto de escaneos/fotos para buscarlos por contenido. | Validación obligatoria en visor dual antes de indexar. |
| **Alertas Predictivas** | Estrella | Python + scikit-learn (Random Forest) | Anticipar déficits de cupos por materia antes de inscripciones. | Estrictamente consultivo; el Director decide si abre grupos. |
| **RPA** | Complementario | Python + Playwright | Consolidar correspondencia, generar PDFs y borradores de correo. | Revisión y aprobación humana antes de emitir o enviar. |
| **Agente Inteligente** | Complementario | PLN + ASR (Texto y Voz) | Responder consultas rápidas en lenguaje natural sobre el sistema. | Solo lectura/consulta; respeta permisos RBAC del usuario. |
# ARCHITECTURE_FASTAPI.md
# Arquitectura Objetivo y Estándares Técnicos de Servicios Especializados (`ai-worker-api`)

> **Alcance actualizado el 2026-12-13:** propuesta previa a DEC-F-025. Las secciones de RPA, asistente y voz están retiradas y no autorizan implementación. Solo considerar los componentes OCR/analítica que sigan vigentes en ADRs y en la especificación consolidada.

## 1. Propósito y Filosofía del Componente
El componente `ai-worker-api` se propone como servicio especializado de OCR y analítica del *Sistema Web de Gestión Administrativa para la Dirección de Carrera de Ingeniería en Sistemas (FICCT - UAGRM)*. Su alcance efectivo depende de ADRs aceptados y DEC-F-025.

### Responsabilidades Exclusivas:
1. **Visión Artificial y OCR:** Preprocesamiento de imágenes de documentos institucionales mediante OpenCV y extracción de texto con Tesseract OCR en español (`spa`).
2. **Machine Learning Predictivo:** Entrenamiento y ejecución de inferencia con `scikit-learn` (Random Forest Classifier) para predecir sobredemanda y déficit de cupos semestrales.
3. **Automatización Robótica de Procesos (RPA):** Orquestación de tareas repetitivas autorizadas, consolidación y preparación de reportes o borradores, con bitácora y supervisión humana. Playwright se utilizará para interfaces externas sin API; los datos propios se consultarán por la API autorizada.
4. **Asistente Inteligente NLP:** Interpretación de consultas escritas o dictadas y delegación al backend de operaciones de consulta permitidas para el usuario autenticado. La consulta por voz forma parte de la capacidad objetivo; la tecnología/proveedor ASR y el manejo del audio quedan por definir. El motor NLP/LLM también debe seleccionarse según privacidad y autorización institucional; no se enviarán datos sensibles a servicios externos sin aprobación.

### Principio de Aislamiento:
* `ai-worker-api` es un servicio **estrictamente interno**. Nunca expone puertos a internet ni atiende peticiones directas del frontend (`web-client`).
* Solo acepta solicitudes autorizadas desde `core-api`. Una clave compartida puede ser una protección adicional, no el único control de servicio.
* No accede directamente a PostgreSQL ni decide permisos de negocio. `core-api` aplica RBAC y entrega únicamente el contexto y los datos permitidos.
* El almacenamiento y la forma de entregar archivos al worker están pendientes de definición. Se usarán identificadores opacos o acceso temporal controlado; no rutas locales arbitrarias ni URL suministradas libremente por usuarios.
* Las tareas largas se modelarán como trabajos con identificador, estado, resultado, errores y reintentos controlados. La tecnología de cola y el número de procesos especializados quedan por definir.

---

## 2. Stack Tecnológico Propuesto

* **Lenguaje:** Python en una versión mantenida y compatible con las dependencias seleccionadas (tipado con `typing`). La versión exacta se confirmará antes de implementación.
* **Framework:** FastAPI y servidor ASGI Uvicorn en versiones mantenidas y compatibles.
* **Validación y Configuración:** Pydantic v2 (`pydantic-settings`).
* **Visión Artificial y OCR:**
  * `opencv-python-headless` (filtros, binarización y corrección de rotación).
  * `pytesseract` (Tesseract OCR con paquete de idioma español `tesseract-ocr-spa`).
  * `PyMuPDF` (`fitz`) / `pdf2image` (renderizado de PDFs a imágenes procesables).
* **Machine Learning y Analítica:** `scikit-learn`, `pandas`, `numpy`, `joblib`.
* **Automatización RPA y PDFs:** `playwright` solo cuando se requiera automatizar una interfaz externa; `WeasyPrint` o `ReportLab` para documentos generados por procesos autorizados.
* **Cliente HTTP y Pruebas:** `httpx`, `pytest`, `pytest-asyncio`.

---

## 3. Estructura de Directorios Estricta

```text
ai-worker-api/
│
├── app/
│   ├── core/                              # Configuraciones y utilidades de infraestructura
│   │   ├── config.py                      # Variables de entorno con Pydantic BaseSettings
│   │   ├── security.py                    # Autenticación de identidad de servicio
│   │   ├── logging.py                     # Configuración de logs estructurados (Loguru o logging)
│   │   └── lifespan.py                    # Gestión del ciclo de vida de la aplicación (arranque/apagado)
│   │
│   ├── api/                               # Controladores y rutas HTTP internas
│   │   └── v1/
│   │       ├── router.py                  # Agregador principal de rutas (/internal/v1)
│   │       ├── ocr.py                     # Endpoints de extracción OCR
│   │       ├── ml.py                      # Endpoints controlados de análisis e inferencia ML
│   │       ├── assistant.py               # Consulta en lenguaje natural, sin acceso directo a datos
│   │       ├── speech.py                  # Transcripción ASR; motor/proveedor por definir
│   │       └── rpa.py                     # Endpoints de ejecución y monitor de bots RPA
│   │
│   ├── schemas/                           # Modelos Pydantic v2 (Contratos de Request y Response)
│   │   ├── ocr_schema.py                  # OcrExtractRequest, OcrExtractResponse
│   │   ├── ml_schema.py                   # TrainModelResponse, PredictQuotaRequest, PredictQuotaResponse
│   │   ├── assistant_schema.py            # AssistantQueryRequest, AssistantQueryResponse
│   │   └── rpa_schema.py                  # RpaExecuteRequest, RpaExecuteResponse
│   │
│   ├── services/                          # Orquestadores de trabajos y coordinación especializada
│   │   ├── ocr_service.py                 # Obtiene archivo autorizado -> invoca motor -> formatea
│   │   ├── ml_service.py                  # Recibe datos autorizados -> evalúa/infiere -> versiona resultado
│   │   ├── assistant_service.py           # Interpreta consulta sobre contexto autorizado por core-api
│   │   ├── speech_service.py              # Convierte audio en texto según la opción ASR seleccionada
│   │   └── rpa_service.py                 # Ejecuta automatizaciones permitidas y registra su resultado
│   │
│   ├── engines/                           # Motores especializados de cómputo puro
│   │   ├── ocr/                           # Pipeline OpenCV + PyTesseract
│   │   │   ├── preprocessor.py            # Escala de grises, Otsu, Gaussian blur, deskew
│   │   │   └── extractor.py               # Extracción por página y cálculo de confianza
│   │   ├── ml/                            # Pipeline Scikit-Learn
│   │   │   ├── trainer.py                 # Entrenamiento y evaluación temporal del modelo
│   │   │   └── predictor.py               # Carga de .joblib e inferencia de demanda
│   │   ├── nlp/                           # Pipeline de procesamiento de lenguaje natural
│   │   │   └── query_matcher.py           # Extracción de entidades y clasificación de intención
│   │   ├── speech/                        # Motor ASR; proveedor por definir
│   │   └── rpa/                           # Automatización desatendida
│   │       ├── report_builder.py          # Renderizado HTML/CSS a PDF oficial
│   │       └── browser_worker.py          # Scripts headless de Playwright
│   │
│   ├── models/                            # Modelos versionados, con metadatos de entrenamiento y evaluación
│   └── utils/                             # Helpers (descargas con httpx, limpieza de archivos temporales)
│       ├── document_access.py             # Acceso controlado a documentos por identificador
│       └── file_cleaner.py                # Context managers para borrado seguro de temporales
│
├── tests/                                 # Pruebas automatizadas con pytest
│   ├── test_ocr.py
│   ├── test_ml.py
│   └── test_security.py
│
├── Dockerfile                             # Instalación de Python + dependencias C (tesseract, libgl)
└── requirements.txt                       # Dependencias reproducibles y compatibles con Python mantenido
```

---

## 4. Ejecución de trabajos y concurrencia

Las rutas de FastAPI validan solicitudes y crean o consultan trabajos; no deben mantener abierta una petición interactiva durante todo el OCR, la predicción, la generación de reportes o una automatización RPA.

- Las operaciones de I/O pueden usar `async` cuando sus bibliotecas lo soporten.
- Las tareas de CPU se ejecutan en procesos de trabajo separados o en un mecanismo de ejecución acotado, de acuerdo con su carga. `asyncio.to_thread` puede servir para cargas puntuales, pero no se fija como solución universal ni como cola durable.
- Los trabajos deben informar estado, resultado, errores controlados y trazabilidad. Los reintentos solo se permiten en tareas idempotentes o protegidas contra duplicados.
- El mecanismo durable de cola, la cantidad de workers y su despliegue quedan por definir. La arquitectura debe permitir aislar OCR, RPA y entrenamiento para que una carga intensiva no interrumpa las peticiones del resto.
- Las respuestas de error no deben exponer trazas, rutas, secretos ni excepciones internas; los detalles técnicos se registran en logs protegidos.

---

## 5. Especificación de los Motores Especializados (`engines/`)

### 5.1. Pipeline de Visión Artificial y OCR (`engines/ocr/`)
El pipeline debe evaluar cada documento y usar preprocesamiento cuando ayude a la lectura. Los pasos siguientes son opciones a comparar con muestras representativas, no una secuencia obligatoria para todos los archivos:

1. **Conversión a Escala de Grises:** `cv2.cvtColor(img, cv2.COLOR_BGR2GRAY)`.
2. **Filtro Gaussiano:** `cv2.GaussianBlur(gray, (3, 3), 0)` para reducir ruido de escaneo.
3. **Binarización Adaptativa u Otsu:** `cv2.threshold(blur, 0, 255, cv2.THRESH_BINARY + cv2.THRESH_OTSU)`.
4. **Corrección de Inclinación (Deskewing):** Detección del ángulo de las líneas de texto mediante transformada de Hough o `cv2.minAreaRect` y rotación de la matriz si el ángulo supera $\pm 0.5^\circ$.
5. **Extracción:** Primero intentar extraer texto embebido de PDF digitales; usar OCR para páginas escaneadas o imágenes.
6. **Invocación a Tesseract cuando se requiera OCR:**
   * Idioma configurado: `-l spa`.
   * PSM (Page Segmentation Mode): `PSM 3` (completamente automático) o `PSM 6` (bloque uniforme de texto).
   * Conservar confianza por palabra/página según la información que entregue el motor, además del texto extraído. La confianza es una señal de revisión, no garantía de exactitud.

---

### 5.2. Pipeline de Machine Learning Predictivo (`engines/ml/`)
* **Algoritmo Base:** `RandomForestClassifier` de Scikit-Learn (comparado contra `LogisticRegression`).
* **Variables candidatas:** Demanda insatisfecha, reprobación/abandono, estudiantes habilitados por prerrequisitos y cupos ofertados, únicamente cuando existan datos confiables y autorizados. La cantidad de semestres disponibles y la definición de demanda deben validarse antes de entrenar.
* **Evaluación:** Comparar el modelo con una línea base simple y evaluar con periodos temporales separados, evitando que datos futuros se filtren al entrenamiento. La métrica, umbral de aceptación y cantidad mínima de datos se definirán tras analizar la calidad y volumen del histórico.
* **Persistencia:** Versionar modelo, datos/periodos de entrenamiento, variables, métricas y fecha de evaluación. `joblib` es una opción de serialización, no un registro suficiente de procedencia por sí solo.
* **Inferencia de alertas:** Presentar probabilidad/estimación, factores, periodo de referencia e incertidumbre. Los umbrales visuales se definirán después de validar el modelo y nunca producirán cambios automáticos en cupos o grupos.

---

### 5.3. Pipeline de Automatización RPA (`engines/rpa/`)
* **Librería de navegador:** `playwright` en modo headless solo para interfaces externas que no dispongan de API autorizada.
* **Casos de Uso:**
  * **Consolidación de Correspondencia:** Obtener datos propios mediante la API autorizada; no automatizar la interfaz propia del sistema para extraer información que ya está disponible internamente.
  * **Generación de Reportes PDF:** Preparar reportes con plantillas institucionales y datos del backend. La generación de documentos es una tarea automatizada, pero no equivale por sí misma a una aprobación, firma oficial o envío.
* **Resiliencia:** Registrar cada ejecución y aplicar reintentos solo a tareas idempotentes o protegidas contra duplicados. Los errores técnicos detallados se guardan en logs protegidos y no se exponen al usuario.

---

## 6. Seguridad y Validación de Entrada

### 6.1. Autenticación entre servicios
Los endpoints internos solo aceptarán llamadas desde `core-api` a través de la red privada y con identidad de servicio autenticada. Una clave en cabecera puede ser un control adicional, gestionado como secreto, pero no el único mecanismo de seguridad. Los detalles de implementación quedan por definir.

La identidad de servicio se verificará mediante el mecanismo elegido para el entorno (por ejemplo, credenciales de servicio o certificados), evitando incluir secretos en el repositorio. La API solo aceptará el conjunto de operaciones internas requeridas.

### 6.2. Esquemas Pydantic v2
Todo DTO de entrada y salida debe definirse con tipado estricto, sin permitir campos extraños (`extra = "forbid"`):

```python
from pydantic import BaseModel, ConfigDict, Field

class OcrExtractRequest(BaseModel):
    documento_id: str = Field(..., min_length=1, description="Identificador autorizado del documento")
    tipo_mime: str = Field(..., pattern="^(application/pdf|image/jpeg|image/png)$")
    idioma: str = Field(default="spa", pattern="^(spa|eng)$")

    model_config = ConfigDict(extra="forbid")
```

`documento_id` debe ser un identificador opaco emitido por `core-api`; el servicio no debe aceptar rutas locales ni URL arbitrarias. `core-api` verifica acceso al documento y proporciona al worker una forma controlada y temporal de procesarlo.

---

## 7. Pruebas y Control de Calidad
Antes de dar por completado cualquier cambio en `ai-worker-api`, la IA debe verificar:
1. **Pruebas de OCR:** Procesamiento exitoso de una imagen de prueba simulada verificando que el texto devuelto contenga las palabras clave esperadas.
2. **Pruebas de ML:** Entrenamiento sintético verificando que el archivo `.joblib` se genere y que la inferencia devuelva probabilidades normalizadas entre $[0.0, 1.0]$.
3. **Pruebas de Seguridad:** Validar rechazo de llamadas sin identidad de servicio autorizada y ausencia de acceso directo a datos o archivos no autorizados.
4. **Comando de Verificación:**  
   `pytest -v` (todos los tests deben pasar exitosamente).

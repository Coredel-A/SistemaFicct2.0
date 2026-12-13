# Servicio OCR interno (Incremento 6). Python 3.13 + Tesseract 5 con idioma español, todo local:
# el contenedor no necesita red externa para procesar documentos.
FROM python:3.13-slim-trixie

RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-spa \
    && rm -rf /var/lib/apt/lists/*

ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
WORKDIR /servicio

COPY requirements.txt requirements-dev.txt ./
ARG CON_PRUEBAS=false
RUN pip install --no-cache-dir -r requirements.txt \
    && if [ "$CON_PRUEBAS" = "true" ]; then pip install --no-cache-dir -r requirements-dev.txt; fi

COPY ocr_servicio ./ocr_servicio
COPY tests ./tests
COPY pytest.ini ./

# Sin privilegios: el servicio solo escribe archivos temporales de página.
RUN useradd --system --uid 10001 ocr
USER ocr

EXPOSE 8000
CMD ["uvicorn", "ocr_servicio.app:app_desde_entorno", "--factory", "--host", "0.0.0.0", "--port", "8000"]

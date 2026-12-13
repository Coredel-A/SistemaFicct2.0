"""API interna del servicio OCR. Solo la consume la API central (ADR-001); no se expone al navegador.

- `GET /salud`: disponibilidad del motor.
- `POST /v1/extraer`: el cuerpo es la copia de trabajo del documento; `Content-Type` indica su tipo.
- `POST /v1/posiciones`: mismo cuerpo; devuelve cada palabra con su posición y, si la página usa
  recuadros de color, el texto de cada uno. Sirve para leer diagramas como una malla.
- `POST /v1/tablas`: mismo cuerpo; devuelve las palabras y el texto de cada celda de las tablas con
  líneas. Si la página tiene texto digital se usa ese texto, sin OCR.

Nada se guarda: la copia llega en memoria, cada página se escribe en un directorio temporal que se
borra al terminar y los registros solo contienen tamaños, páginas y tiempos (RNF-08, RNF-12).
"""

from __future__ import annotations

import hmac
import logging
import time
from collections.abc import Callable

from fastapi import FastAPI, Request
from fastapi.concurrency import run_in_threadpool
from fastapi.responses import JSONResponse
from PIL import Image

from . import documento, errores, recuadros, tablas, tesseract
from .configuracion import Configuracion

LOG = logging.getLogger("ocr_servicio")

CABECERA_TOKEN = "X-Token-Servicio"

Reconocedor = Callable[[Image.Image, int], tesseract.ResultadoPagina]
# Imagen y si es un solo recuadro.
Localizador = Callable[[Image.Image, bool], list[tesseract.Palabra]]

# Grados que hay que girar la página para leerla (0, 90, 180 o 270).
Orientador = Callable[[Image.Image], int]

# Un diagrama ocupa pocas páginas y cada recuadro se lee aparte. Valor técnico inicial.
PAGINAS_MAXIMAS_POSICIONES = 3
PAGINAS_MAXIMAS_TABLAS = 30
# Menos letras que estas son un sello o un pie de página sobre un escaneo.
LETRAS_MINIMAS_DIGITALES = 40


def crear_app(
    configuracion: Configuracion,
    reconocedor: Reconocedor | None = None,
    version_motor: Callable[[], str] | None = None,
    localizador: Localizador | None = None,
    orientador: Orientador | None = None,
) -> FastAPI:
    """Crea la aplicación. Las pruebas pueden sustituir el reconocedor por uno simulado."""

    def reconocer_con_tesseract(imagen: Image.Image, pagina: int) -> tesseract.ResultadoPagina:
        return tesseract.reconocer(
            imagen,
            pagina,
            configuracion.tesseract,
            configuracion.idioma,
            configuracion.tiempo_maximo_pagina_s,
        )

    def localizar_con_tesseract(imagen: Image.Image, bloque: bool) -> list[tesseract.Palabra]:
        return tesseract.reconocer_palabras(
            imagen,
            configuracion.tesseract,
            configuracion.idioma,
            configuracion.tiempo_maximo_pagina_s,
            bloque,
        )

    localizar = localizador or localizar_con_tesseract
    girador = orientador or (
        lambda imagen: tesseract.giro(
            imagen, configuracion.tesseract, configuracion.tiempo_maximo_pagina_s
        )
    )
    reconocer = reconocedor or reconocer_con_tesseract
    obtener_version = version_motor or (lambda: tesseract.version(configuracion.tesseract))

    app = FastAPI(title="Servicio OCR interno", docs_url=None, redoc_url=None, openapi_url=None)

    def autorizado(request: Request) -> bool:
        recibido = request.headers.get(CABECERA_TOKEN, "")
        return hmac.compare_digest(recibido.encode(), configuracion.token_servicio.encode())

    @app.exception_handler(errores.ErrorOcr)
    async def error_ocr(_: Request, e: errores.ErrorOcr) -> JSONResponse:
        return JSONResponse({"codigo": e.codigo, "mensaje": e.mensaje}, status_code=e.estado_http)

    @app.get("/salud")
    async def salud() -> JSONResponse:
        try:
            motor = await run_in_threadpool(obtener_version)
        except errores.ErrorOcr:
            return JSONResponse(
                {"estado": "NO_DISPONIBLE", "codigo": "MOTOR_NO_DISPONIBLE"}, status_code=503
            )
        return JSONResponse({"estado": "DISPONIBLE", "motor": motor, "idioma": configuracion.idioma})

    @app.post("/v1/extraer")
    async def extraer(request: Request) -> JSONResponse:
        return await _atender(request, _procesar)

    @app.post("/v1/posiciones")
    async def posiciones(request: Request) -> JSONResponse:
        return await _atender(request, _posiciones)

    @app.post("/v1/tablas")
    async def leer_tablas(request: Request) -> JSONResponse:
        return await _atender(request, _tablas)

    async def _atender(request: Request, proceso: Callable[[bytes, str], dict]) -> JSONResponse:
        if not autorizado(request):
            return JSONResponse(
                {"codigo": "NO_AUTORIZADO", "mensaje": "Falta o no coincide el token del servicio."},
                status_code=401,
            )
        tipo = request.headers.get("content-type", "").split(";")[0].strip().lower()
        if tipo not in documento.TIPOS_ADMITIDOS:
            raise errores.formato_no_admitido()
        declarado = request.headers.get("content-length")
        if declarado and declarado.isdigit() and int(declarado) > configuracion.tamano_maximo_bytes:
            raise errores.demasiado_grande(configuracion.tamano_maximo_bytes)
        contenido = bytearray()
        async for parte in request.stream():
            contenido.extend(parte)
            if len(contenido) > configuracion.tamano_maximo_bytes:
                raise errores.demasiado_grande(configuracion.tamano_maximo_bytes)
        if not contenido:
            raise errores.documento_ilegible()

        inicio = time.monotonic()
        # El trabajo intensivo corre fuera del bucle de eventos (ADR-002).
        respuesta = await run_in_threadpool(proceso, bytes(contenido), tipo)
        LOG.info(
            "Documento procesado: tipo=%s bytes=%d paginas=%d segundos=%.1f",
            tipo,
            len(contenido),
            respuesta["paginas"],
            time.monotonic() - inicio,
        )
        return JSONResponse(respuesta)

    def _procesar(contenido: bytes, tipo: str) -> dict:
        textos: list[str] = []
        segmentos: list[dict] = []
        paginas = 0
        for numero, imagen in enumerate(
            documento.paginas(
                contenido, tipo, configuracion.paginas_maximas, configuracion.resolucion_dpi
            ),
            start=1,
        ):
            paginas = numero
            resultado = reconocer(imagen, numero)
            textos.append(resultado.texto)
            segmentos.extend(
                {
                    "pagina": s.pagina,
                    "orden": s.orden,
                    "texto": s.texto,
                    "confianza": s.confianza,
                }
                for s in resultado.segmentos
            )
        return {
            "motor": obtener_version(),
            "idioma": configuracion.idioma,
            "paginas": paginas,
            # Páginas separadas por una línea en blanco doble.
            "texto": "\n\n\n".join(t for t in textos).strip(),
            "segmentos": segmentos,
        }

    def _posiciones(contenido: bytes, tipo: str) -> dict:
        salida = []
        limite = min(PAGINAS_MAXIMAS_POSICIONES, configuracion.paginas_maximas)
        for imagen in documento.paginas(
            contenido, tipo, limite, configuracion.resolucion_dpi, color=True
        ):
            cajas = []
            for c in recuadros.localizar(imagen):
                # Un recuadro ilegible se informa sin texto, para que no pase inadvertido.
                texto = ""
                for recorte in recuadros.recortes(imagen, c):
                    texto = " ".join(p.texto for p in localizar(recorte, True))
                    if sum(letra.isalpha() for letra in texto) >= 3:
                        break
                cajas.append({"texto": texto, "x": c.x, "y": c.y, "ancho": c.ancho, "alto": c.alto})
            salida.append(
                {
                    "ancho": imagen.width,
                    "alto": imagen.height,
                    "palabras": [vars(p) for p in localizar(imagen.convert("L"), False)],
                    "recuadros": cajas,
                }
            )
        return {"motor": obtener_version(), "paginas": len(salida), "contenido": salida}

    def _tablas(contenido: bytes, tipo: str) -> dict:
        salida = []
        limite = min(PAGINAS_MAXIMAS_TABLAS, configuracion.paginas_maximas)
        for imagen, palabras in documento.paginas_con_texto(
            contenido, tipo, limite, configuracion.resolucion_dpi
        ):
            digital = sum(c.isalpha() for p in palabras for c in p.texto) >= LETRAS_MINIMAS_DIGITALES
            if not digital:
                imagen = enderezar(imagen)
            horizontales, verticales = tablas.lineas(imagen, digital)
            if not digital:
                palabras = localizar(tablas.borrar_lineas(imagen, horizontales, verticales), False)
            salida.append(
                {
                    "digital": digital,
                    "ancho": imagen.width,
                    "alto": imagen.height,
                    "palabras": [vars(p) for p in palabras],
                    "celdas": [vars(c) for c in tablas.celdas(palabras, horizontales, verticales)],
                }
            )
        return {"motor": obtener_version(), "paginas": len(salida), "contenido": salida}

    def enderezar(imagen: Image.Image) -> Image.Image:
        giro = girador(imagen)
        if giro:
            imagen = imagen.rotate(giro, expand=True, fillcolor=255)
        grados = tablas.inclinacion(imagen)
        if abs(grados) < 0.1:
            return imagen
        return imagen.rotate(grados, fillcolor=255, resample=Image.Resampling.BICUBIC)

    return app


def app_desde_entorno() -> FastAPI:
    """Punto de entrada de uvicorn (`--factory`)."""
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s %(message)s")
    return crear_app(Configuracion.desde_entorno())

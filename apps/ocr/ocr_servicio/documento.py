"""Conversión de la copia de trabajo en imágenes de página, solo en memoria.

No se aplica preprocesamiento (binarización, enderezado): el pipeline OpenCV del documento heredado
OCR_PIPELINE_SPEC no está aprobado. Solo se convierte a escala de grises, salvo para buscar recuadros de color.
"""

from __future__ import annotations

import ctypes
import io
from collections.abc import Iterator

import pypdfium2 as pdfium
import pypdfium2.raw as pdfium_c
from PIL import Image, ImageSequence, UnidentifiedImageError

from . import errores
from .tesseract import Palabra

TIPOS_IMAGEN = {"image/png", "image/jpeg", "image/tiff"}
TIPO_PDF = "application/pdf"
TIPOS_ADMITIDOS = TIPOS_IMAGEN | {TIPO_PDF}


def paginas(
    contenido: bytes, tipo: str, paginas_maximas: int, dpi: int, color: bool = False
) -> Iterator[Image.Image]:
    """Devuelve cada página como imagen, en escala de grises salvo que se pida en color.

    Valida el tipo y el número de páginas.
    """
    modo = "RGB" if color else "L"
    if tipo not in TIPOS_ADMITIDOS:
        raise errores.formato_no_admitido()
    if tipo == TIPO_PDF:
        yield from _paginas_pdf(contenido, paginas_maximas, dpi, modo)
    else:
        yield from _paginas_imagen(contenido, tipo, paginas_maximas, modo)


def paginas_con_texto(
    contenido: bytes, tipo: str, paginas_maximas: int, dpi: int
) -> Iterator[tuple[Image.Image, list[Palabra]]]:
    """Cada página en grises con las palabras de su texto digital, en píxeles de la imagen.

    La lista va vacía si la página no tiene texto digital (un escaneo): hace falta el OCR.
    """
    if tipo != TIPO_PDF:
        for imagen in paginas(contenido, tipo, paginas_maximas, dpi):
            yield imagen, []
        return
    for imagen, pagina in _abrir_pdf(contenido, paginas_maximas, dpi, "L"):
        yield imagen, _palabras_digitales(pagina, imagen.size)


def _palabras_digitales(pagina: pdfium.PdfPage, tamano: tuple[int, int]) -> list[Palabra]:
    ancho, alto = tamano
    texto = pagina.get_textpage()
    palabras: list[Palabra] = []
    letras: list[str] = []
    caja: list[int] = []

    def cerrar() -> None:
        if letras:
            x0, y0, x1, y1 = caja
            palabras.append(Palabra("".join(letras), x0, y0, max(1, x1 - x0), max(1, y1 - y0)))
        letras.clear()
        caja.clear()

    x, y = ctypes.c_int(), ctypes.c_int()

    def punto(px: float, py: float) -> tuple[int, int]:
        # Incluye el giro de la página (una hoja horizontal suele estar girada).
        pdfium_c.FPDF_PageToDevice(pagina, 0, 0, ancho, alto, 0, px, py, x, y)
        return x.value, y.value

    try:
        for i in range(texto.count_chars()):
            letra = chr(pdfium_c.FPDFText_GetUnicode(texto, i))
            if letra.isspace() or not letra.isprintable():
                cerrar()
                continue
            izquierda, abajo, derecha, arriba = texto.get_charbox(i, loose=True)
            (ax, ay), (bx, by) = punto(izquierda, arriba), punto(derecha, abajo)
            x0, x1, y0, y1 = min(ax, bx), max(ax, bx), min(ay, by), max(ay, by)
            # Otra celda o renglón sin un espacio en medio.
            if caja and (x0 - caja[2] > (y1 - y0) or y0 >= caja[3] or y1 <= caja[1]):
                cerrar()
            letras.append(letra)
            if caja:
                caja[:] = min(caja[0], x0), min(caja[1], y0), max(caja[2], x1), max(caja[3], y1)
            else:
                caja[:] = x0, y0, x1, y1
        cerrar()
    finally:
        texto.close()
    return palabras


def _paginas_pdf(
    contenido: bytes, paginas_maximas: int, dpi: int, modo: str
) -> Iterator[Image.Image]:
    for imagen, _ in _abrir_pdf(contenido, paginas_maximas, dpi, modo):
        yield imagen


def _abrir_pdf(
    contenido: bytes, paginas_maximas: int, dpi: int, modo: str
) -> Iterator[tuple[Image.Image, pdfium.PdfPage]]:
    """Cada página y su imagen; la página se cierra al pedir la siguiente."""
    try:
        pdf = pdfium.PdfDocument(contenido)
    except pdfium.PdfiumError as e:
        raise errores.documento_ilegible() from e
    try:
        total = len(pdf)
        if total == 0:
            raise errores.documento_ilegible()
        if total > paginas_maximas:
            raise errores.demasiadas_paginas(paginas_maximas)
        for indice in range(total):
            pagina = pdf[indice]
            try:
                imagen = pagina.render(scale=dpi / 72, grayscale=modo == "L").to_pil()
                yield imagen.convert(modo), pagina
            finally:
                pagina.close()
    finally:
        pdf.close()


def _paginas_imagen(
    contenido: bytes, tipo: str, paginas_maximas: int, modo: str
) -> Iterator[Image.Image]:
    formato_esperado = {"image/png": "PNG", "image/jpeg": "JPEG", "image/tiff": "TIFF"}[tipo]
    try:
        imagen = Image.open(io.BytesIO(contenido))
        if imagen.format != formato_esperado:
            raise errores.documento_ilegible()
        total = getattr(imagen, "n_frames", 1)
        if total > paginas_maximas:
            raise errores.demasiadas_paginas(paginas_maximas)
        for cuadro in ImageSequence.Iterator(imagen):
            yield cuadro.convert(modo)
    except (UnidentifiedImageError, OSError, Image.DecompressionBombError) as e:
        raise errores.documento_ilegible() from e

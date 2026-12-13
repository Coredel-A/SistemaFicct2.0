"""Utilidades de prueba. Solo datos ficticios generados en memoria."""

from __future__ import annotations

import io

import pytest
from fastapi.testclient import TestClient
from PIL import Image, ImageDraw, ImageFont

from ocr_servicio import errores, tesseract
from ocr_servicio.app import crear_app
from ocr_servicio.configuracion import Configuracion

TOKEN = "token-ficticio-de-pruebas-0001"


def imagen_con_texto(texto: str, ancho: int = 1400, alto: int = 260) -> Image.Image:
    imagen = Image.new("L", (ancho, alto), color=255)
    dibujo = ImageDraw.Draw(imagen)
    fuente = ImageFont.load_default(size=56)
    dibujo.text((40, 80), texto, fill=0, font=fuente)
    return imagen


def png(texto: str = "Documento ficticio") -> bytes:
    salida = io.BytesIO()
    imagen_con_texto(texto).save(salida, format="PNG")
    return salida.getvalue()


def pdf(paginas: int = 1, texto: str = "Documento ficticio") -> bytes:
    salida = io.BytesIO()
    imagenes = [imagen_con_texto(f"{texto} {n}").convert("RGB") for n in range(1, paginas + 1)]
    imagenes[0].save(salida, format="PDF", save_all=True, append_images=imagenes[1:])
    return salida.getvalue()


class ReconocedorSimulado:
    """Devuelve una línea fija por página y registra cuántas páginas recibió."""

    def __init__(self) -> None:
        self.paginas: list[int] = []
        self.fallar = False

    def __call__(self, imagen: Image.Image, pagina: int) -> tesseract.ResultadoPagina:
        assert imagen.mode == "L"
        if self.fallar:
            raise errores.motor_fallido()
        self.paginas.append(pagina)
        return tesseract.ResultadoPagina(
            f"Texto simulado de la página {pagina}",
            [tesseract.Segmento(pagina, 1, f"Texto simulado de la página {pagina}", 87.5)],
        )


def localizador_simulado(imagen: Image.Image, bloque: bool) -> list[tesseract.Palabra]:
    if bloque:
        return [tesseract.Palabra("Materia", 1, 2, 3, 4), tesseract.Palabra("ficticia", 5, 2, 3, 4)]
    return [tesseract.Palabra("PRB101", 10, 20, 30, 40)]


def tabla(inclinacion: float = 0) -> Image.Image:
    """Tabla ficticia de 2 columnas y 2 filas, con líneas."""
    imagen = Image.new("L", (1200, 800), color=255)
    dibujo = ImageDraw.Draw(imagen)
    for y in (100, 200, 300):
        dibujo.line((100, y, 1100, y), fill=60, width=3)
    for x in (100, 600, 1100):
        dibujo.line((x, 100, x, 300), fill=60, width=3)
    fuente = ImageFont.load_default(size=40)
    for texto, x, y in (("Actividad", 130, 125), ("Monto", 630, 125), ("Curso", 130, 225), ("500", 630, 225)):
        dibujo.text((x, y), texto, fill=0, font=fuente)
    return imagen.rotate(inclinacion, fillcolor=255, resample=Image.Resampling.BICUBIC)


def pdf_digital(texto: str) -> bytes:
    """PDF de una página con texto digital."""
    contenido = f"BT /F1 12 Tf 72 700 Td ({texto}) Tj ET".encode("latin-1")
    objetos = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R"
        b" /Resources << /Font << /F1 5 0 R >> >> >>",
        b"<< /Length %d >>\nstream\n%s\nendstream" % (len(contenido), contenido),
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
    ]
    salida = b"%PDF-1.4\n"
    posiciones = []
    for n, objeto in enumerate(objetos, start=1):
        posiciones.append(len(salida))
        salida += b"%d 0 obj\n%s\nendobj\n" % (n, objeto)
    inicio = len(salida)
    salida += b"xref\n0 6\n0000000000 65535 f \n"
    salida += b"".join(b"%010d 00000 n \n" % p for p in posiciones)
    return salida + b"trailer << /Size 6 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % inicio


def diagrama(colores: list[str]) -> bytes:
    """Recuadros de color en fila, unidos por una línea, en PNG."""
    imagen = Image.new("RGB", (1000, 600), "white")
    dibujo = ImageDraw.Draw(imagen)
    dibujo.line((100, 130, 900, 130), fill="blue", width=1)
    for i, color in enumerate(colores):
        dibujo.rectangle((100 + 200 * i, 100, 200 + 200 * i, 160), fill=color, outline="black")
        dibujo.text((110 + 200 * i, 112), "Fisica", fill="black", font=ImageFont.load_default(size=24))
    salida = io.BytesIO()
    imagen.save(salida, format="PNG")
    return salida.getvalue()


@pytest.fixture
def reconocedor() -> ReconocedorSimulado:
    return ReconocedorSimulado()


@pytest.fixture
def cliente(reconocedor: ReconocedorSimulado) -> TestClient:
    configuracion = Configuracion(token_servicio=TOKEN, paginas_maximas=3, tamano_maximo_bytes=2_000_000)
    return TestClient(crear_app(
            configuracion,
            reconocedor,
            lambda: "motor-simulado 1.0",
            localizador_simulado,
            lambda imagen: 0,
        ))

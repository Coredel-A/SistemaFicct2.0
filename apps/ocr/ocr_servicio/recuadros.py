"""Recuadros de color de un diagrama (por ejemplo, las materias de una malla curricular).

Leer la página completa falla cuando el texto es pequeño y está entre recuadros y flechas. Aquí se
localiza cada zona de color y se recorta, para leerla por separado. Solo usa Pillow.
"""

from __future__ import annotations

from collections.abc import Iterator
from dataclasses import dataclass

from PIL import Image, ImageChops, ImageFilter, ImageOps

# Valores técnicos iniciales, en proporción a la página. Revisables.
ANCHO_ANALISIS = 1000
COLOR_MINIMO = 28
ANCHO_MINIMO, ANCHO_MAXIMO = 0.03, 0.30
ALTO_MINIMO, ALTO_MAXIMO = 0.018, 0.25
RELLENO_MINIMO = 0.4
RECUADROS_MAXIMOS = 150


@dataclass(frozen=True)
class Recuadro:
    x: int
    y: int
    ancho: int
    alto: int


def localizar(pagina: Image.Image) -> list[Recuadro]:
    """Zonas de color rellenas, con tamaño de recuadro. Vacío si la página no usa color."""
    if pagina.mode == "L":
        return []
    factor = max(1, round(pagina.width / ANCHO_ANALISIS))
    reducida = pagina.reduce(factor) if factor > 1 else pagina
    r, g, b = reducida.split()
    maximo = ImageChops.lighter(ImageChops.lighter(r, g), b)
    minimo = ImageChops.darker(ImageChops.darker(r, g), b)
    # Contraer y expandir borra las líneas de color que unen recuadros.
    mascara = (
        ImageChops.subtract(maximo, minimo)
        .point(lambda v: 255 if v > COLOR_MINIMO else 0)
        .filter(ImageFilter.MinFilter(3))
        .filter(ImageFilter.MaxFilter(3))
    )
    ancho, alto = mascara.size
    hallados = []
    for x0, y0, x1, y1, puntos in _zonas(bytearray(mascara.tobytes()), ancho, alto):
        w, h = x1 - x0 + 1, y1 - y0 + 1
        if (
            ANCHO_MINIMO <= w / ancho <= ANCHO_MAXIMO
            and ALTO_MINIMO <= h / alto <= ALTO_MAXIMO
            and puntos / (w * h) >= RELLENO_MINIMO
        ):
            hallados.append(Recuadro(x0 * factor, y0 * factor, w * factor, h * factor))
    hallados.sort(key=lambda c: (c.y, c.x))
    return hallados[:RECUADROS_MAXIMOS]


def recortes(pagina: Image.Image, c: Recuadro) -> Iterator[Image.Image]:
    """El recuadro completo y, si no se leyó, sin su franja superior (puede ser de otro color)."""
    yield _recortar(pagina, c)
    franja = c.alto // 4
    yield _recortar(pagina, Recuadro(c.x, c.y + franja, c.ancho, c.alto - franja))


def _recortar(pagina: Image.Image, c: Recuadro) -> Image.Image:
    """El recuadro en gris, ampliado si la página es pequeña y con más contraste."""
    borde = 2
    gris = pagina.crop(
        (c.x + borde, c.y + borde, c.x + c.ancho - borde, c.y + c.alto - borde)
    ).convert("L")
    escala = min(5, max(1, round(5 * ANCHO_ANALISIS / pagina.width)))
    if escala > 1:
        gris = gris.resize((gris.width * escala, gris.height * escala), Image.Resampling.LANCZOS)
    gris = ImageOps.autocontrast(gris, cutoff=1)
    return ImageOps.expand(gris, 20, fill=gris.getpixel((3, gris.height - 3)))


def _zonas(puntos: bytearray, ancho: int, alto: int):
    """Componentes conectados de la máscara: caja y cantidad de puntos de cada uno."""
    for inicio in range(ancho * alto):
        if not puntos[inicio]:
            continue
        puntos[inicio] = 0
        pila = [inicio]
        x0 = x1 = inicio % ancho
        y0 = y1 = inicio // ancho
        total = 0
        while pila:
            i = pila.pop()
            total += 1
            x, y = i % ancho, i // ancho
            x0, x1 = min(x0, x), max(x1, x)
            y0, y1 = min(y0, y), max(y1, y)
            for j, dentro in (
                (i - 1, x > 0),
                (i + 1, x < ancho - 1),
                (i - ancho, y > 0),
                (i + ancho, y < alto - 1),
            ):
                if dentro and puntos[j]:
                    puntos[j] = 0
                    pila.append(j)
        yield x0, y0, x1, y1, total

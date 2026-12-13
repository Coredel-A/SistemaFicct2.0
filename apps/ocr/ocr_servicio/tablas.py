"""Celdas de una tabla dibujada con líneas (por ejemplo, las actividades de un POA).

Se buscan las líneas horizontales y verticales de la página y cada palabra se asigna al espacio que
la encierra. Solo usa Pillow. Una tabla sin líneas no se reconoce: sus palabras se devuelven sueltas.
"""

from __future__ import annotations

import bisect
import re
from dataclasses import dataclass

from PIL import Image, ImageDraw

from .tesseract import Palabra

# Valores técnicos iniciales, en proporción al lado menor de la página. Revisables.
LARGO_MINIMO_H = 0.03
LARGO_MINIMO_V = 0.022
GROSOR_MAXIMO = 0.006
OSCURO = 140
# En un escaneo, un fondo gris con ruido no debe confundirse con líneas claras.
CLARO_DIGITAL, CLARO_ESCANEO = 205, 170


@dataclass(frozen=True)
class Linea:
    """Línea en una posición fija (y si es horizontal, x si es vertical), de `desde` a `hasta`."""

    posicion: int
    desde: int
    hasta: int
    grosor: int = 1


def lineas(pagina: Image.Image, digital: bool) -> tuple[list[Linea], list[Linea]]:
    """Líneas horizontales y verticales de una página en grises."""
    lado = min(pagina.size)
    grosor = max(3, round(lado * GROSOR_MAXIMO))
    horizontales, verticales = [], []
    # Con el umbral claro solo cuentan las líneas finas: lo demás son fondos de color.
    claro = CLARO_DIGITAL if digital else CLARO_ESCANEO
    for umbral, solo_finas in ((OSCURO, False), (claro, True)):
        mascara = pagina.point(lambda v, u=umbral: 1 if v < u else 0)
        horizontales += _bandas(mascara, round(lado * LARGO_MINIMO_H), grosor, solo_finas)
        girada = mascara.transpose(Image.Transpose.TRANSPOSE)
        verticales += _bandas(girada, round(lado * LARGO_MINIMO_V), grosor, solo_finas)
    tolerancia = max(3, round(lado * 0.004))
    h, v = _unir(horizontales, tolerancia), _unir(verticales, tolerancia)
    # Los trazos de letras grandes y los subrayados no tocan otra línea: no son de una tabla.
    v = _que_tocan(v, h, tolerancia * 2)
    return _que_tocan(h, v, tolerancia * 2), v


def borrar_lineas(pagina: Image.Image, h: list[Linea], v: list[Linea]) -> Image.Image:
    """La página sin las líneas, que el OCR confunde con letras."""
    limpia = pagina.copy()
    dibujo = ImageDraw.Draw(limpia)
    for linea in h:
        m = linea.grosor // 2 + 1
        dibujo.rectangle((linea.desde, linea.posicion - m, linea.hasta, linea.posicion + m), fill=255)
    for linea in v:
        m = linea.grosor // 2 + 1
        dibujo.rectangle((linea.posicion - m, linea.desde, linea.posicion + m, linea.hasta), fill=255)
    return limpia


def celdas(palabras: list[Palabra], h: list[Linea], v: list[Linea]) -> list[Palabra]:
    """Texto de cada celda, con la posición de la celda. Omite las palabras fuera de una tabla."""
    por_celda: dict[tuple[int, int, int, int], list[Palabra]] = {}
    for p in palabras:
        x, y = p.x + p.ancho / 2, p.y + p.alto / 2
        arriba, abajo = _vecinas(h, y, x)
        izquierda, derecha = _vecinas(v, x, y)
        if None in (arriba, abajo, izquierda, derecha):
            continue
        por_celda.setdefault((izquierda, arriba, derecha, abajo), []).append(p)
    salida = [
        Palabra(_en_orden(ps), x0, y0, x1 - x0, y1 - y0) for (x0, y0, x1, y1), ps in por_celda.items()
    ]
    salida.sort(key=lambda c: (c.y, c.x))
    return salida


def inclinacion(pagina: Image.Image) -> float:
    """Grados que hay que girar la página para enderezarla, entre -4 y 4."""
    reducida = pagina.reduce(max(1, pagina.width // 900))

    def contraste(grados: float) -> int:
        girada = reducida.rotate(grados, fillcolor=255, resample=Image.Resampling.BILINEAR)
        perfil = girada.resize((1, girada.height), Image.Resampling.BOX).tobytes()
        return sum((a - b) ** 2 for a, b in zip(perfil, perfil[1:]))

    mejor = max((g / 2 for g in range(-8, 9)), key=lambda g: (contraste(g), -abs(g)))
    return max((mejor + g / 10 for g in range(-4, 5)), key=lambda g: (contraste(g), -abs(g)))


def _bandas(mascara: Image.Image, largo: int, grosor: int, solo_finas: bool) -> list[Linea]:
    ancho, alto = mascara.size
    puntos = mascara.tobytes()
    patron = re.compile(b"\x01{%d,}" % largo)
    abiertas: list[list[int]] = []  # x0, x1, primera fila, última fila
    cerradas: list[list[int]] = []
    for y in range(alto):
        siguientes = []
        tramos = [(m.start(), m.end() - 1) for m in patron.finditer(puntos, y * ancho, (y + 1) * ancho)]
        for inicio, fin in tramos:
            x0, x1 = inicio - y * ancho, fin - y * ancho
            banda = next((b for b in abiertas if b[0] <= x1 and x0 <= b[1]), None)
            if banda is None:
                banda = [x0, x1, y, y]
                abiertas.append(banda)
            else:
                banda[0], banda[1], banda[3] = min(banda[0], x0), max(banda[1], x1), y
        for b in abiertas:
            (siguientes if y - b[3] <= 1 else cerradas).append(b)
        abiertas = siguientes
    salida = []
    for x0, x1, y0, y1 in cerradas + abiertas:
        if y1 - y0 + 1 <= grosor:
            salida.append(Linea((y0 + y1) // 2, x0, x1, y1 - y0 + 1))
        elif not solo_finas:
            # Un fondo oscuro: sus bordes delimitan celdas.
            salida += [Linea(y0, x0, x1), Linea(y1, x0, x1)]
    return salida


def _unir(halladas: list[Linea], tolerancia: int) -> list[Linea]:
    """Lleva las líneas casi iguales a una misma posición y une sus tramos."""
    grupos: list[list[Linea]] = []
    for linea in sorted(halladas, key=lambda n: n.posicion):
        if grupos and linea.posicion - grupos[-1][-1].posicion <= tolerancia:
            grupos[-1].append(linea)
        else:
            grupos.append([linea])
    salida = []
    for grupo in grupos:
        posicion = round(sum(n.posicion for n in grupo) / len(grupo))
        grosor = max(n.grosor for n in grupo)
        desde = hasta = None
        for linea in sorted(grupo, key=lambda n: n.desde):
            if hasta is not None and linea.desde - hasta <= tolerancia * 3:
                hasta = max(hasta, linea.hasta)
                continue
            if hasta is not None:
                salida.append(Linea(posicion, desde, hasta, grosor))
            desde, hasta = linea.desde, linea.hasta
        salida.append(Linea(posicion, desde, hasta, grosor))
    return salida


def _que_tocan(lineas_: list[Linea], otras: list[Linea], tolerancia: int) -> list[Linea]:
    return [
        n
        for n in lineas_
        if any(
            n.desde - tolerancia <= o.posicion <= n.hasta + tolerancia
            and o.desde - tolerancia <= n.posicion <= o.hasta + tolerancia
            for o in otras
        )
    ]


def _vecinas(ordenadas: list[Linea], posicion: float, cruce: float) -> tuple[int | None, int | None]:
    """Posición de las líneas más próximas a cada lado que pasan por `cruce`."""
    corte = bisect.bisect_left(ordenadas, posicion, key=lambda n: n.posicion)

    def pasa(linea: Linea) -> bool:
        return linea.desde - 2 <= cruce <= linea.hasta + 2

    antes = next((n.posicion for n in reversed(ordenadas[:corte]) if pasa(n)), None)
    despues = next((n.posicion for n in ordenadas[corte:] if pasa(n)), None)
    return antes, despues


def _en_orden(palabras: list[Palabra]) -> str:
    """Las palabras de una celda por renglón y de izquierda a derecha."""
    renglones: list[list[Palabra]] = []
    for p in sorted(palabras, key=lambda p: p.y + p.alto / 2):
        if renglones:
            previo = renglones[-1][-1]
            if abs((p.y + p.alto / 2) - (previo.y + previo.alto / 2)) <= max(p.alto, previo.alto) * 0.5:
                renglones[-1].append(p)
                continue
        renglones.append([p])
    return " ".join(p.texto for r in renglones for p in sorted(r, key=lambda p: p.x))

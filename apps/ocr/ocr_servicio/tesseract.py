"""Invocación local de Tesseract (sin red) y lectura de su salida TSV.

La confianza se devuelve tal como la calcula Tesseract (0–100 por palabra; se promedia por línea).
No se aplica ningún umbral: los umbrales no están aprobados (FRONTEND_UI_UX_STANDARDS §5).
"""

from __future__ import annotations

import subprocess
import tempfile
from dataclasses import dataclass
from pathlib import Path

from PIL import Image

from . import errores


@dataclass(frozen=True)
class Segmento:
    pagina: int
    orden: int
    texto: str
    # None si el motor no informó confianza para ninguna palabra de la línea.
    confianza: float | None


@dataclass(frozen=True)
class Palabra:
    texto: str
    x: int
    y: int
    ancho: int
    alto: int


@dataclass(frozen=True)
class ResultadoPagina:
    texto: str
    segmentos: list[Segmento]


def version(ejecutable: str) -> str:
    """Primera línea de `tesseract --version` (p. ej. «tesseract 5.5.0»)."""
    try:
        salida = subprocess.run(
            [ejecutable, "--version"], capture_output=True, text=True, timeout=10, check=True
        )
    except (OSError, subprocess.SubprocessError) as e:
        raise errores.motor_fallido() from e
    lineas = (salida.stdout or salida.stderr).strip().splitlines()
    return lineas[0].strip() if lineas else "tesseract"


def reconocer(
    imagen: Image.Image, pagina: int, ejecutable: str, idioma: str, tiempo_maximo_s: int
) -> ResultadoPagina:
    """Ejecuta Tesseract sobre una página. La imagen temporal se borra al terminar."""
    return leer_tsv(_tsv(imagen, ejecutable, idioma, tiempo_maximo_s, "3"), pagina)


def reconocer_palabras(
    imagen: Image.Image, ejecutable: str, idioma: str, tiempo_maximo_s: int, bloque: bool
) -> list[Palabra]:
    """Palabras con su posición. `bloque` indica que la imagen es un solo texto (un recuadro)."""
    tsv = _tsv(imagen, ejecutable, idioma, tiempo_maximo_s, "6" if bloque else "3")
    palabras = []
    for fila in tsv.splitlines()[1:]:
        columnas = fila.split("\t")
        if len(columnas) < 12 or columnas[0] != "5" or not columnas[11].strip():
            continue
        palabras.append(Palabra(columnas[11].strip(), *(int(c) for c in columnas[6:10])))
    return palabras


def giro(imagen: Image.Image, ejecutable: str, tiempo_maximo_s: int) -> int:
    """Grados, contra las agujas del reloj, para poner derecha una página acostada o invertida.

    Solo gira si Tesseract está seguro; ante la duda o un error deja la página como está.
    """
    with tempfile.TemporaryDirectory(prefix="ocr-pagina-") as directorio:
        ruta = Path(directorio) / "pagina.png"
        imagen.save(ruta, format="PNG")
        try:
            salida = subprocess.run(
                [ejecutable, str(ruta), "stdout", "-l", "osd", "--psm", "0"],
                capture_output=True,
                text=True,
                timeout=tiempo_maximo_s,
                check=False,
            )
        except (OSError, subprocess.SubprocessError):
            return 0
    datos = dict(
        (c.strip(), v.strip()) for c, _, v in (f.partition(":") for f in salida.stdout.splitlines())
    )
    try:
        if float(datos.get("Orientation confidence", "0")) < 2:
            return 0
        return (360 - int(datos.get("Rotate", "0"))) % 360
    except ValueError:
        return 0


def _tsv(imagen: Image.Image, ejecutable: str, idioma: str, tiempo_maximo_s: int, psm: str) -> str:
    with tempfile.TemporaryDirectory(prefix="ocr-pagina-") as directorio:
        ruta = Path(directorio) / "pagina.png"
        imagen.save(ruta, format="PNG")
        try:
            salida = subprocess.run(
                [ejecutable, str(ruta), "stdout", "-l", idioma, "--psm", psm, "tsv"],
                capture_output=True,
                timeout=tiempo_maximo_s,
                check=False,
            )
        except subprocess.TimeoutExpired as e:
            raise errores.tiempo_agotado() from e
        except OSError as e:
            raise errores.motor_fallido() from e
    if salida.returncode != 0:
        raise errores.motor_fallido()
    return salida.stdout.decode("utf-8", errors="replace")


def leer_tsv(tsv: str, pagina: int) -> ResultadoPagina:
    """Agrupa las palabras (nivel 5) por bloque, párrafo y línea, conservando el orden."""
    lineas: dict[tuple[int, int, int], list[tuple[str, float]]] = {}
    filas = tsv.splitlines()
    for fila in filas[1:]:  # La primera fila es el encabezado.
        columnas = fila.split("\t")
        if len(columnas) < 12 or columnas[0] != "5":
            continue
        texto = columnas[11].strip()
        if not texto:
            continue
        clave = (int(columnas[2]), int(columnas[3]), int(columnas[4]))
        try:
            confianza = float(columnas[10])
        except ValueError:
            confianza = -1.0
        lineas.setdefault(clave, []).append((texto, confianza))

    segmentos: list[Segmento] = []
    partes: list[str] = []
    parrafo_anterior: tuple[int, int] | None = None
    for orden, (clave, palabras) in enumerate(lineas.items(), start=1):
        texto_linea = " ".join(p for p, _ in palabras)
        validas = [c for _, c in palabras if c >= 0]
        confianza = round(sum(validas) / len(validas), 2) if validas else None
        segmentos.append(Segmento(pagina, orden, texto_linea, confianza))
        parrafo = (clave[0], clave[1])
        if parrafo_anterior is not None and parrafo != parrafo_anterior:
            partes.append("")  # Línea en blanco entre párrafos.
        partes.append(texto_linea)
        parrafo_anterior = parrafo
    return ResultadoPagina("\n".join(partes), segmentos)

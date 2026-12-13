"""Lectura de tablas: líneas, celdas, inclinación y texto digital. Solo datos ficticios."""

from __future__ import annotations

import io

import pytest

from ocr_servicio import tablas
from ocr_servicio.tesseract import Palabra

from .conftest import TOKEN, pdf, pdf_digital, png, tabla


def pedir(cliente, contenido: bytes, tipo: str = "application/pdf", token: str = TOKEN):
    return cliente.post(
        "/v1/tablas", content=contenido, headers={"Content-Type": tipo, "X-Token-Servicio": token}
    )


def test_cada_palabra_queda_en_su_celda_y_lo_de_fuera_se_omite():
    h, v = tablas.lineas(tabla(), digital=True)
    assert [n.posicion for n in h] == pytest.approx([100, 200, 300], abs=2)
    assert [n.posicion for n in v] == pytest.approx([100, 600, 1100], abs=2)
    palabras = [
        Palabra("ficticio", 250, 225, 100, 30),
        Palabra("Curso", 130, 224, 100, 30),
        Palabra("500", 630, 225, 60, 30),
        Palabra("pie", 130, 500, 60, 30),
    ]
    assert [c.texto for c in tablas.celdas(palabras, h, v)] == ["Curso ficticio", "500"]


@pytest.mark.parametrize("grados", [-2.0, 0.0, 1.5])
def test_endereza_un_escaneo_inclinado(grados):
    assert tablas.inclinacion(tabla(grados)) == pytest.approx(-grados, abs=0.3)


def test_borra_las_lineas_sin_borrar_el_texto():
    original = tabla()
    limpia = tablas.borrar_lineas(original, *tablas.lineas(original, digital=False))
    assert limpia.getpixel((350, 100)) == 255
    assert limpia.crop((120, 120, 400, 190)).tobytes() == original.crop((120, 120, 400, 190)).tobytes()


def test_el_texto_digital_se_usa_sin_ocr(cliente):
    texto = "Actividad ficticia de la carrera con texto digital suficiente"
    pagina = pedir(cliente, pdf_digital(texto)).json()["contenido"][0]
    assert pagina["digital"] is True
    assert " ".join(p["texto"] for p in pagina["palabras"]) == texto


def test_un_escaneo_se_lee_con_ocr(cliente):
    salida = io.BytesIO()
    tabla().convert("RGB").save(salida, format="PDF")
    pagina = pedir(cliente, salida.getvalue()).json()["contenido"][0]
    assert pagina["digital"] is False
    assert [p["texto"] for p in pagina["palabras"]] == ["PRB101"]


def test_exige_token_y_limita_las_paginas(cliente):
    assert pedir(cliente, png(), "image/png", "otro-token-ficticio-000").status_code == 401
    assert pedir(cliente, pdf(paginas=4)).status_code == 422

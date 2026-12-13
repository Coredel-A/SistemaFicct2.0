"""Prueba con Tesseract real. Se omite donde no está instalado (se ejecuta en el contenedor)."""

from __future__ import annotations

import shutil

import pytest
from fastapi.testclient import TestClient

from ocr_servicio.app import crear_app
from ocr_servicio.configuracion import Configuracion

from .conftest import TOKEN, diagrama, pdf, png

pytestmark = pytest.mark.skipif(shutil.which("tesseract") is None, reason="Tesseract no instalado")


@pytest.fixture
def cliente_real() -> TestClient:
    return TestClient(crear_app(Configuracion(token_servicio=TOKEN)))


@pytest.mark.parametrize(
    ("contenido", "tipo"),
    [(png("Resolucion ficticia numero 42"), "image/png"),
     (pdf(1, "Resolucion ficticia numero"), "application/pdf")],
)
def test_reconoce_texto_impreso(cliente_real, contenido, tipo):
    respuesta = cliente_real.post(
        "/v1/extraer", content=contenido, headers={"Content-Type": tipo, "X-Token-Servicio": TOKEN}
    )
    assert respuesta.status_code == 200, respuesta.text
    cuerpo = respuesta.json()
    assert cuerpo["motor"].startswith("tesseract")
    assert "ficticia" in cuerpo["texto"].lower()
    assert cuerpo["segmentos"], "debe informar segmentos con confianza"
    assert all(s["confianza"] is None or 0 <= s["confianza"] <= 100 for s in cuerpo["segmentos"])


def test_salud_con_motor_real(cliente_real):
    respuesta = cliente_real.get("/salud")
    assert respuesta.status_code == 200
    assert respuesta.json()["motor"].startswith("tesseract")


def test_lee_el_texto_de_los_recuadros(cliente_real):
    respuesta = cliente_real.post(
        "/v1/posiciones",
        content=diagrama(["orange", "yellow"]),
        headers={"Content-Type": "image/png", "X-Token-Servicio": TOKEN},
    )
    assert respuesta.status_code == 200, respuesta.text
    textos = [c["texto"].lower() for c in respuesta.json()["contenido"][0]["recuadros"]]
    assert textos == ["fisica", "fisica"]

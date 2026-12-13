"""Contrato del servicio OCR con un motor simulado: autorización, formatos, límites y errores."""

from __future__ import annotations

import pytest

from ocr_servicio.configuracion import Configuracion, ConfiguracionInvalida
from ocr_servicio.tesseract import leer_tsv

from .conftest import TOKEN, diagrama, pdf, png


def extraer(cliente, contenido: bytes, tipo: str, token: str | None = TOKEN):
    cabeceras = {"Content-Type": tipo}
    if token is not None:
        cabeceras["X-Token-Servicio"] = token
    return cliente.post("/v1/extraer", content=contenido, headers=cabeceras)


def test_sin_token_o_con_token_distinto_se_rechaza(cliente, reconocedor):
    assert extraer(cliente, png(), "image/png", token=None).status_code == 401
    respuesta = extraer(cliente, png(), "image/png", token="otro-token-ficticio-000")
    assert respuesta.status_code == 401
    assert respuesta.json()["codigo"] == "NO_AUTORIZADO"
    assert reconocedor.paginas == []


def test_imagen_png_devuelve_texto_segmentos_y_motor(cliente, reconocedor):
    respuesta = extraer(cliente, png(), "image/png")
    assert respuesta.status_code == 200
    cuerpo = respuesta.json()
    assert cuerpo["paginas"] == 1
    assert cuerpo["motor"] == "motor-simulado 1.0"
    assert cuerpo["texto"] == "Texto simulado de la página 1"
    assert cuerpo["segmentos"] == [
        {"pagina": 1, "orden": 1, "texto": "Texto simulado de la página 1", "confianza": 87.5}
    ]


def test_pdf_se_procesa_por_paginas(cliente, reconocedor):
    respuesta = extraer(cliente, pdf(paginas=2), "application/pdf")
    assert respuesta.status_code == 200
    assert respuesta.json()["paginas"] == 2
    assert reconocedor.paginas == [1, 2]


@pytest.mark.parametrize(
    "tipo",
    [
        "text/csv",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.oasis.opendocument.spreadsheet",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    ],
)
def test_hojas_de_calculo_y_textos_no_se_tratan_como_ocr(cliente, reconocedor, tipo):
    respuesta = extraer(cliente, b"nombre;cantidad\nficticio;3\n", tipo)
    assert respuesta.status_code == 415
    assert respuesta.json()["codigo"] == "FORMATO_NO_ADMITIDO"
    assert reconocedor.paginas == []


def test_contenido_que_no_coincide_con_el_tipo_es_ilegible(cliente):
    respuesta = extraer(cliente, b"%PDF-1.7 roto", "image/png")
    assert respuesta.status_code == 422
    assert respuesta.json()["codigo"] == "DOCUMENTO_ILEGIBLE"
    respuesta = extraer(cliente, b"no es un pdf", "application/pdf")
    assert respuesta.status_code == 422
    assert respuesta.json()["codigo"] == "DOCUMENTO_ILEGIBLE"


def test_limite_de_paginas(cliente, reconocedor):
    respuesta = extraer(cliente, pdf(paginas=4), "application/pdf")
    assert respuesta.status_code == 422
    assert respuesta.json()["codigo"] == "DEMASIADAS_PAGINAS"
    assert reconocedor.paginas == []


def test_limite_de_tamano(cliente):
    respuesta = extraer(cliente, b"\x89PNG" + b"0" * 2_100_000, "image/png")
    assert respuesta.status_code == 413
    assert respuesta.json()["codigo"] == "ARCHIVO_DEMASIADO_GRANDE"


def test_falla_del_motor_se_informa_con_codigo(cliente, reconocedor):
    reconocedor.fallar = True
    respuesta = extraer(cliente, png(), "image/png")
    assert respuesta.status_code == 500
    assert respuesta.json()["codigo"] == "ERROR_MOTOR"


def test_salud_informa_el_motor(cliente):
    respuesta = cliente.get("/salud")
    assert respuesta.status_code == 200
    assert respuesta.json()["estado"] == "DISPONIBLE"


def test_sin_token_configurado_el_servicio_no_arranca(monkeypatch):
    monkeypatch.delenv("OCR_TOKEN_SERVICIO", raising=False)
    with pytest.raises(ConfiguracionInvalida):
        Configuracion.desde_entorno()
    monkeypatch.setenv("OCR_TOKEN_SERVICIO", "corto")
    with pytest.raises(ConfiguracionInvalida):
        Configuracion.desde_entorno()


def test_lectura_del_tsv_agrupa_lineas_y_promedia_confianza():
    tsv = "\n".join(
        [
            "level\tpage_num\tblock_num\tpar_num\tline_num\tword_num\tleft\ttop\twidth\theight\tconf\ttext",
            "1\t1\t0\t0\t0\t0\t0\t0\t100\t100\t-1\t",
            "5\t1\t1\t1\t1\t1\t0\t0\t10\t10\t90\tOficio",
            "5\t1\t1\t1\t1\t2\t0\t0\t10\t10\t70\tficticio",
            "5\t1\t1\t1\t2\t1\t0\t0\t10\t10\t50\tsegunda",
            "5\t1\t2\t1\t1\t1\t0\t0\t10\t10\t-1\tilegible",
            "5\t1\t2\t1\t1\t2\t0\t0\t10\t10\t95\t ",
        ]
    )
    resultado = leer_tsv(tsv, pagina=3)
    assert resultado.texto == "Oficio ficticio\nsegunda\n\nilegible"
    assert [(s.pagina, s.orden, s.texto, s.confianza) for s in resultado.segmentos] == [
        (3, 1, "Oficio ficticio", 80.0),
        (3, 2, "segunda", 50.0),
        (3, 3, "ilegible", None),
    ]


def posiciones(cliente, contenido: bytes, tipo: str = "image/png", token: str = TOKEN):
    return cliente.post(
        "/v1/posiciones",
        content=contenido,
        headers={"Content-Type": tipo, "X-Token-Servicio": token},
    )


def test_posiciones_lee_cada_recuadro_de_color_por_separado(cliente):
    respuesta = posiciones(cliente, diagrama(["orange", "yellow", "white"]))
    assert respuesta.status_code == 200
    pagina = respuesta.json()["contenido"][0]
    assert (pagina["ancho"], pagina["alto"]) == (1000, 600)
    assert pagina["palabras"] == [
        {"texto": "PRB101", "x": 10, "y": 20, "ancho": 30, "alto": 40}
    ]
    # La línea azul no une los recuadros y el blanco no cuenta como color.
    assert [c["texto"] for c in pagina["recuadros"]] == ["Materia ficticia"] * 2
    assert [abs(c["x"] - x) <= 3 for c, x in zip(pagina["recuadros"], (100, 300))] == [True, True]


def test_posiciones_exige_token_y_limita_las_paginas(cliente):
    assert posiciones(cliente, png(), token="otro-token-ficticio-000").status_code == 401
    assert posiciones(cliente, png()).json()["contenido"][0]["recuadros"] == []
    assert posiciones(cliente, pdf(paginas=4), "application/pdf").status_code == 422

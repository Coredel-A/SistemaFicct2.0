"""Configuración por variables de entorno. Valores técnicos iniciales, revisables."""

from __future__ import annotations

import os
from dataclasses import dataclass


class ConfiguracionInvalida(RuntimeError):
    """La configuración obligatoria falta o no es válida: el servicio no arranca."""


@dataclass(frozen=True)
class Configuracion:
    # Token compartido con la API central. Provisional, solo desarrollo: la autenticación
    # servicio-a-servicio definitiva sigue pendiente (ADR-001).
    token_servicio: str
    tesseract: str = "tesseract"
    idioma: str = "spa"
    # Máximo por archivo: algo mayor que el máximo de adjuntos de la API (25 MiB, DEC-T-002).
    tamano_maximo_bytes: int = 26 * 1024 * 1024
    paginas_maximas: int = 50
    resolucion_dpi: int = 300
    tiempo_maximo_pagina_s: int = 120

    @staticmethod
    def desde_entorno() -> "Configuracion":
        token = os.environ.get("OCR_TOKEN_SERVICIO", "").strip()
        if len(token) < 16:
            raise ConfiguracionInvalida(
                "Defina OCR_TOKEN_SERVICIO (al menos 16 caracteres) para iniciar el servicio OCR."
            )
        return Configuracion(
            token_servicio=token,
            tesseract=os.environ.get("OCR_TESSERACT", "tesseract"),
            idioma=os.environ.get("OCR_IDIOMA", "spa"),
            tamano_maximo_bytes=_entero("OCR_TAMANO_MAXIMO_BYTES", 26 * 1024 * 1024),
            paginas_maximas=_entero("OCR_PAGINAS_MAXIMAS", 50),
            resolucion_dpi=_entero("OCR_RESOLUCION_DPI", 300),
            tiempo_maximo_pagina_s=_entero("OCR_TIEMPO_MAXIMO_PAGINA_S", 120),
        )


def _entero(nombre: str, defecto: int) -> int:
    valor = os.environ.get(nombre)
    if valor is None or valor.strip() == "":
        return defecto
    try:
        numero = int(valor)
    except ValueError as e:
        raise ConfiguracionInvalida(f"{nombre} debe ser un número entero.") from e
    if numero <= 0:
        raise ConfiguracionInvalida(f"{nombre} debe ser mayor que cero.")
    return numero

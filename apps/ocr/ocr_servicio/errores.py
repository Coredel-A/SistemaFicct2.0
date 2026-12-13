"""Errores con código estable para la API central. Los mensajes no incluyen contenido del documento."""

from __future__ import annotations


class ErrorOcr(Exception):
    def __init__(self, estado_http: int, codigo: str, mensaje: str) -> None:
        super().__init__(mensaje)
        self.estado_http = estado_http
        self.codigo = codigo
        self.mensaje = mensaje


def formato_no_admitido() -> ErrorOcr:
    return ErrorOcr(
        415,
        "FORMATO_NO_ADMITIDO",
        "El servicio OCR solo procesa PDF e imágenes JPEG, PNG o TIFF.",
    )


def documento_ilegible() -> ErrorOcr:
    return ErrorOcr(
        422,
        "DOCUMENTO_ILEGIBLE",
        "No se pudo abrir el documento (dañado, protegido con contraseña o con un formato no"
        " reconocido).",
    )


def demasiadas_paginas(maximo: int) -> ErrorOcr:
    return ErrorOcr(
        422,
        "DEMASIADAS_PAGINAS",
        f"El documento supera el máximo de {maximo} páginas que procesa el servicio OCR.",
    )


def demasiado_grande(maximo_bytes: int) -> ErrorOcr:
    return ErrorOcr(
        413,
        "ARCHIVO_DEMASIADO_GRANDE",
        f"El documento supera el máximo de {maximo_bytes // (1024 * 1024)} MiB del servicio OCR.",
    )


def tiempo_agotado() -> ErrorOcr:
    return ErrorOcr(504, "TIEMPO_AGOTADO", "El motor OCR no terminó a tiempo una de las páginas.")


def motor_fallido() -> ErrorOcr:
    return ErrorOcr(500, "ERROR_MOTOR", "El motor OCR terminó con un error al procesar el documento.")

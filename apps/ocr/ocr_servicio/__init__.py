"""Servicio OCR interno (Incremento 6, MOD-13).

Recibe una copia de trabajo de un documento desde la API central, extrae su texto con Tesseract
instalado en el mismo contenedor y devuelve el texto candidato con la confianza por línea. No
guarda archivos ni texto, no accede a la base de datos y no se comunica con servicios externos
(RNF-09, RNF-12).
"""

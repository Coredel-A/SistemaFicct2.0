package bo.edu.uagrm.ficct.api;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Archivos mínimos y ficticios con las firmas de cada formato, generados en memoria. */
final class ArchivosDePrueba {

  private ArchivosDePrueba() {}

  static byte[] pdf() {
    return ascii(
        "%PDF-1.7\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%EOF\n");
  }

  static byte[] pdfCifrado() {
    return ascii("%PDF-1.7\ntrailer << /Root 1 0 R /Encrypt 5 0 R >>\n%%EOF\n");
  }

  static byte[] png() {
    return new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 0x0D};
  }

  static byte[] jpeg() {
    return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F'};
  }

  static byte[] tiff() {
    return new byte[] {'I', 'I', 0x2A, 0x00, 8, 0, 0, 0};
  }

  static byte[] csv() {
    return "nombre;cantidad\nficticio;3\nnúmero;4\n".getBytes(StandardCharsets.UTF_8);
  }

  static byte[] ejecutable() {
    return new byte[] {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0};
  }

  static byte[] script() {
    return ascii("#!/bin/sh\necho ficticio\n");
  }

  static byte[] gzip() {
    return new byte[] {0x1F, (byte) 0x8B, 8, 0, 0, 0, 0, 0};
  }

  static byte[] ole() {
    return new byte[] {
      (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1
    };
  }

  static byte[] docx() {
    return zip(
        false,
        Map.of(
            "[Content_Types].xml", "<Types/>",
            "word/document.xml", "<w:document/>"));
  }

  static byte[] docxConMacros() {
    return zip(
        false,
        Map.of(
            "[Content_Types].xml", "<Types/>",
            "word/document.xml", "<w:document/>",
            "word/vbaProject.bin", "macro"));
  }

  static byte[] xlsx() {
    return zip(false, Map.of("[Content_Types].xml", "<Types/>", "xl/workbook.xml", "<workbook/>"));
  }

  static byte[] odt() {
    return zip(
        true,
        Map.of(
            "mimetype", "application/vnd.oasis.opendocument.text",
            "META-INF/manifest.xml", "<manifest/>",
            "content.xml", "<office:document-content/>"));
  }

  static byte[] ods() {
    return zip(
        true,
        Map.of(
            "mimetype", "application/vnd.oasis.opendocument.spreadsheet",
            "content.xml", "<office:document-content/>"));
  }

  static byte[] odtCifrado() {
    return zip(
        true,
        Map.of(
            "mimetype", "application/vnd.oasis.opendocument.text",
            "META-INF/manifest.xml", "<manifest><encryption-data/></manifest>"));
  }

  static byte[] zipGenerico() {
    return zip(false, Map.of("carpeta/nota.txt", "contenido ficticio"));
  }

  static byte[] tamano(int bytes) {
    byte[] datos = new byte[bytes];
    byte[] cabecera = pdf();
    System.arraycopy(cabecera, 0, datos, 0, Math.min(cabecera.length, bytes));
    for (int i = cabecera.length; i < bytes; i++) {
      datos[i] = ' ';
    }
    return datos;
  }

  /** ZIP con las entradas indicadas; si {@code odf}, "mimetype" va primero y sin comprimir. */
  private static byte[] zip(boolean odf, Map<String, String> entradas) {
    try (ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ZipOutputStream zip = new ZipOutputStream(salida)) {
      if (odf) {
        byte[] mime = entradas.get("mimetype").getBytes(StandardCharsets.US_ASCII);
        ZipEntry entrada = new ZipEntry("mimetype");
        entrada.setMethod(ZipEntry.STORED);
        entrada.setSize(mime.length);
        CRC32 crc = new CRC32();
        crc.update(mime);
        entrada.setCrc(crc.getValue());
        zip.putNextEntry(entrada);
        zip.write(mime);
        zip.closeEntry();
      }
      for (var e : entradas.entrySet()) {
        if (odf && e.getKey().equals("mimetype")) {
          continue;
        }
        zip.putNextEntry(new ZipEntry(e.getKey()));
        zip.write(e.getValue().getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
      }
      zip.finish();
      return salida.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static byte[] ascii(String texto) {
    return texto.getBytes(StandardCharsets.US_ASCII);
  }
}

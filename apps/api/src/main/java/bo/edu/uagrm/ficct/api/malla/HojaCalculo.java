package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Texto de las celdas de una hoja XLSX o CSV. Solo lee valores: no calcula fórmulas, no sigue
 * vínculos ni resuelve entidades externas, y limita lo que descomprime.
 */
final class HojaCalculo {

  private static final int FILAS_MAXIMAS = 3000;
  private static final int COLUMNAS_MAXIMAS = 100;
  private static final int HOJAS_MAXIMAS = 20;
  private static final int ENTRADA_MAXIMA = 16 * 1024 * 1024;

  private HojaCalculo() {}

  /** Una tabla por hoja; las celdas vacías son "". */
  static List<List<List<String>>> leer(Path archivo, FormatoDocumento formato) throws IOException {
    return formato == FormatoDocumento.CSV ? List.of(csv(archivo)) : xlsx(archivo);
  }

  // ---------- XLSX ----------

  private static List<List<List<String>>> xlsx(Path archivo) throws IOException {
    try (ZipFile zip = new ZipFile(archivo.toFile())) {
      List<String> compartidos = new ArrayList<>();
      ZipEntry textos = zip.getEntry("xl/sharedStrings.xml");
      if (textos != null) {
        recorrer(zip, textos, "si", x -> compartidos.add(texto(x, "si")));
      }
      List<? extends ZipEntry> hojas =
          zip.stream()
              .filter(e -> e.getName().matches("xl/worksheets/sheet\\d{1,4}\\.xml"))
              .sorted(Comparator.comparingInt(e -> numero(e.getName())))
              .limit(HOJAS_MAXIMAS)
              .toList();
      List<List<List<String>>> tablas = new ArrayList<>();
      for (ZipEntry hoja : hojas) {
        List<List<String>> filas = new ArrayList<>();
        recorrer(zip, hoja, "c", x -> celda(x, filas, compartidos));
        tablas.add(filas);
      }
      return tablas;
    } catch (XMLStreamException | NumberFormatException e) {
      throw new IOException("Hoja de cálculo no válida", e);
    }
  }

  private static int numero(String nombre) {
    return Integer.parseInt(nombre.replaceAll("\\D", ""));
  }

  @FunctionalInterface
  private interface Elemento {
    void leer(XMLStreamReader x) throws XMLStreamException;
  }

  private static void recorrer(ZipFile zip, ZipEntry entrada, String nombre, Elemento accion)
      throws IOException, XMLStreamException {
    byte[] xml;
    try (InputStream flujo = zip.getInputStream(entrada)) {
      xml = flujo.readNBytes(ENTRADA_MAXIMA + 1);
    }
    if (xml.length > ENTRADA_MAXIMA) {
      throw new IOException("Hoja de cálculo demasiado grande");
    }
    XMLInputFactory fabrica = XMLInputFactory.newDefaultFactory();
    fabrica.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    fabrica.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    XMLStreamReader x = fabrica.createXMLStreamReader(new ByteArrayInputStream(xml));
    while (x.hasNext()) {
      if (x.next() == XMLStreamConstants.START_ELEMENT && x.getLocalName().equals(nombre)) {
        accion.leer(x);
      }
    }
  }

  private static void celda(XMLStreamReader x, List<List<String>> filas, List<String> compartidos)
      throws XMLStreamException {
    String referencia = x.getAttributeValue(null, "r");
    String tipo = x.getAttributeValue(null, "t");
    String valor = texto(x, "c").strip();
    if (referencia == null || valor.isEmpty()) {
      return;
    }
    int columna = 0;
    int i = 0;
    while (i < referencia.length()
        && Character.isLetter(referencia.charAt(i))
        && columna <= COLUMNAS_MAXIMAS) {
      columna = columna * 26 + (Character.toUpperCase(referencia.charAt(i++)) - 'A' + 1);
    }
    if (columna < 1 || columna > COLUMNAS_MAXIMAS) {
      return;
    }
    int fila = Integer.parseInt(referencia.substring(i));
    if (fila < 1 || fila > FILAS_MAXIMAS) {
      return;
    }
    if ("s".equals(tipo)) {
      int indice = Integer.parseInt(valor);
      valor = indice >= 0 && indice < compartidos.size() ? compartidos.get(indice).strip() : "";
    }
    while (filas.size() < fila) {
      filas.add(new ArrayList<>());
    }
    List<String> celdas = filas.get(fila - 1);
    while (celdas.size() < columna) {
      celdas.add("");
    }
    celdas.set(columna - 1, valor);
  }

  /** Texto de {@code <v>} y {@code <t>} hasta el cierre del elemento; omite fórmulas y fonética. */
  private static String texto(XMLStreamReader x, String fin) throws XMLStreamException {
    StringBuilder salida = new StringBuilder();
    boolean dentro = false;
    boolean fonetica = false;
    while (x.hasNext()) {
      int evento = x.next();
      if (evento == XMLStreamConstants.START_ELEMENT) {
        String nombre = x.getLocalName();
        fonetica = fonetica || nombre.equals("rPh");
        dentro = !fonetica && (nombre.equals("t") || nombre.equals("v"));
      } else if (evento == XMLStreamConstants.END_ELEMENT) {
        dentro = false;
        if (x.getLocalName().equals("rPh")) {
          fonetica = false;
        } else if (x.getLocalName().equals(fin)) {
          break;
        }
      } else if (dentro && x.isCharacters()) {
        salida.append(x.getText());
      }
    }
    return salida.toString();
  }

  // ---------- CSV ----------

  private static List<List<String>> csv(Path archivo) throws IOException {
    String texto = decodificar(Files.readAllBytes(archivo)).replace("\r\n", "\n");
    char separador = cuenta(texto, ';') >= cuenta(texto, ',') ? ';' : ',';
    List<List<String>> filas = new ArrayList<>();
    List<String> fila = new ArrayList<>();
    StringBuilder celda = new StringBuilder();
    boolean comillas = false;
    for (int i = 0; i < texto.length() && filas.size() < FILAS_MAXIMAS; i++) {
      char c = texto.charAt(i);
      if (comillas) {
        if (c != '"') {
          celda.append(c);
        } else if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
          celda.append('"');
          i++;
        } else {
          comillas = false;
        }
      } else if (c == '"') {
        comillas = true;
      } else if (c == separador || c == '\n') {
        fila.add(celda.toString().strip());
        celda.setLength(0);
        if (c == '\n') {
          filas.add(fila);
          fila = new ArrayList<>();
        }
      } else {
        celda.append(c);
      }
    }
    fila.add(celda.toString().strip());
    filas.add(fila);
    return filas;
  }

  private static long cuenta(String texto, char c) {
    return texto.chars().filter(x -> x == c).count();
  }

  private static String decodificar(byte[] datos) {
    try {
      String texto = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(datos)).toString();
      return texto.startsWith("﻿") ? texto.substring(1) : texto;
    } catch (CharacterCodingException e) {
      return new String(datos, Charset.forName("windows-1252"));
    }
  }
}

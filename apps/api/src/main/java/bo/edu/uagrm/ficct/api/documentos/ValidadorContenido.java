package bo.edu.uagrm.ficct.api.documentos;

import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Determina el formato real de un archivo por su contenido (DEC-T-002) y rechaza ejecutables,
 * scripts, comprimidos, documentos con macros y documentos protegidos con contraseña. Nunca ejecuta
 * ni interpreta el archivo: solo lee firmas, el índice de los contenedores ZIP y entradas pequeñas.
 */
@Component
public class ValidadorContenido {

  /** Límite de lectura descomprimida de una entrada de un contenedor (contra bombas ZIP). */
  private static final int LECTURA_MAXIMA_ENTRADA = 2 * 1024 * 1024;

  private static final int ENTRADAS_MAXIMAS_ZIP = 20_000;

  private static final byte[] PDF = ascii("%PDF-");
  private static final byte[] PDF_CIFRADO = ascii("/Encrypt");
  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
  private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
  private static final byte[] TIFF_LE = {'I', 'I', 0x2A, 0x00};
  private static final byte[] TIFF_BE = {'M', 'M', 0x00, 0x2A};
  private static final byte[] ZIP = {'P', 'K', 0x03, 0x04};
  private static final byte[] OLE = {
    (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1
  };

  private static final byte[][] EJECUTABLES = {
    {'M', 'Z'}, // Windows PE
    {0x7F, 'E', 'L', 'F'}, // ELF
    {(byte) 0xCF, (byte) 0xFA, (byte) 0xED, (byte) 0xFE}, // Mach-O
    {(byte) 0xCE, (byte) 0xFA, (byte) 0xED, (byte) 0xFE},
    {(byte) 0xFE, (byte) 0xED, (byte) 0xFA, (byte) 0xCE},
    {(byte) 0xFE, (byte) 0xED, (byte) 0xFA, (byte) 0xCF},
    {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE}, // Mach-O universal / clase Java
    {'#', '!'} // script con intérprete
  };

  private static final byte[][] COMPRIMIDOS = {
    {0x1F, (byte) 0x8B}, // gzip
    {'R', 'a', 'r', '!'},
    {'7', 'z', (byte) 0xBC, (byte) 0xAF, 0x27, 0x1C},
    {'B', 'Z', 'h'},
    {(byte) 0xFD, '7', 'z', 'X', 'Z', 0x00},
    {'P', 'K', 0x05, 0x06}, // ZIP vacío
    {'P', 'K', 0x07, 0x08} // ZIP multiparte
  };

  /**
   * Valida el archivo y devuelve su formato.
   *
   * @throws ErrorOperacion con estado 400 o 415 y un código estable si no se admite
   */
  public FormatoDocumento validar(Path archivo, String nombreOriginal) throws IOException {
    if (Files.size(archivo) == 0) {
      throw ErrorOperacion.datosInvalidos("ARCHIVO_VACIO", "El archivo está vacío.");
    }
    String extension = extension(nombreOriginal);
    byte[] cabecera = leerCabecera(archivo);
    FormatoDocumento formato = detectar(archivo, cabecera, extension);
    if (!formato.admiteExtension(extension)) {
      throw rechazo(
          "EXTENSION_NO_COINCIDE",
          "La extensión «."
              + extension
              + "» no corresponde al contenido real del archivo ("
              + formato.name()
              + ").");
    }
    return formato;
  }

  private FormatoDocumento detectar(Path archivo, byte[] cabecera, String extension)
      throws IOException {
    for (byte[] firma : EJECUTABLES) {
      if (empiezaCon(cabecera, firma)) {
        throw rechazo("ARCHIVO_EJECUTABLE", "No se admiten programas ni scripts.");
      }
    }
    for (byte[] firma : COMPRIMIDOS) {
      if (empiezaCon(cabecera, firma)) {
        throw rechazo("ARCHIVO_COMPRIMIDO", "No se admiten archivos comprimidos.");
      }
    }
    if (empiezaCon(cabecera, OLE)) {
      throw rechazo(
          "FORMATO_NO_ADMITIDO",
          "Formato no admitido: documento de Office protegido con contraseña o en formato antiguo"
              + " (.doc, .xls).");
    }
    if (empiezaCon(cabecera, PDF)) {
      if (contiene(archivo, PDF_CIFRADO)) {
        throw rechazo(
            "DOCUMENTO_PROTEGIDO",
            "No se admiten documentos protegidos con contraseña o cifrados.");
      }
      return FormatoDocumento.PDF;
    }
    if (empiezaCon(cabecera, PNG)) {
      return FormatoDocumento.PNG;
    }
    if (empiezaCon(cabecera, JPEG)) {
      return FormatoDocumento.JPEG;
    }
    if (empiezaCon(cabecera, TIFF_LE) || empiezaCon(cabecera, TIFF_BE)) {
      return FormatoDocumento.TIFF;
    }
    if (empiezaCon(cabecera, ZIP)) {
      return inspeccionarContenedor(archivo);
    }
    if ("csv".equals(extension) && esTextoPlano(archivo)) {
      return FormatoDocumento.CSV;
    }
    throw rechazo(
        "FORMATO_NO_ADMITIDO",
        "Formato no admitido. Se aceptan PDF, DOCX, ODT, XLSX, ODS, CSV, JPG, PNG y TIFF.");
  }

  /** Distingue documentos de oficina (contenedores ZIP) de archivos comprimidos genéricos. */
  private FormatoDocumento inspeccionarContenedor(Path archivo) throws IOException {
    try (ZipFile zip = new ZipFile(archivo.toFile())) {
      if (zip.size() > ENTRADAS_MAXIMAS_ZIP) {
        throw rechazo("FORMATO_NO_ADMITIDO", "El documento tiene una estructura no admitida.");
      }
      ZipEntry tipoMime = zip.getEntry("mimetype");
      if (tipoMime != null) {
        return inspeccionarOpenDocument(zip, tipoMime);
      }
      if (zip.getEntry("[Content_Types].xml") != null) {
        return inspeccionarOfficeOpenXml(zip);
      }
    } catch (ZipException e) {
      throw rechazo("FORMATO_NO_ADMITIDO", "El archivo está dañado o no se puede leer.");
    }
    throw rechazo("ARCHIVO_COMPRIMIDO", "No se admiten archivos comprimidos.");
  }

  private FormatoDocumento inspeccionarOpenDocument(ZipFile zip, ZipEntry tipoMime)
      throws IOException {
    String mime = new String(leerEntrada(zip, tipoMime, 256), StandardCharsets.US_ASCII).strip();
    FormatoDocumento formato =
        switch (mime) {
          case "application/vnd.oasis.opendocument.text" -> FormatoDocumento.ODT;
          case "application/vnd.oasis.opendocument.spreadsheet" -> FormatoDocumento.ODS;
          default ->
              throw rechazo(
                  "FORMATO_NO_ADMITIDO",
                  "Formato no admitido: documento OpenDocument de otro tipo.");
        };
    ZipEntry manifiesto = zip.getEntry("META-INF/manifest.xml");
    if (manifiesto != null) {
      String contenido =
          new String(leerEntrada(zip, manifiesto, LECTURA_MAXIMA_ENTRADA), StandardCharsets.UTF_8);
      if (contenido.contains("encryption-data")) {
        throw rechazo(
            "DOCUMENTO_PROTEGIDO",
            "No se admiten documentos protegidos con contraseña o cifrados.");
      }
    }
    if (tieneEntradaQueEmpiezaCon(zip, "Basic/") || tieneEntradaQueEmpiezaCon(zip, "Scripts/")) {
      throw rechazo("DOCUMENTO_CON_MACROS", "No se admiten documentos con macros o scripts.");
    }
    return formato;
  }

  private FormatoDocumento inspeccionarOfficeOpenXml(ZipFile zip) {
    Enumeration<? extends ZipEntry> entradas = zip.entries();
    while (entradas.hasMoreElements()) {
      String nombre = entradas.nextElement().getName().toLowerCase(Locale.ROOT);
      if (nombre.endsWith("vbaproject.bin") || nombre.endsWith(".bin") && nombre.contains("vba")) {
        throw rechazo("DOCUMENTO_CON_MACROS", "No se admiten documentos con macros o scripts.");
      }
    }
    if (zip.getEntry("word/document.xml") != null) {
      return FormatoDocumento.DOCX;
    }
    if (zip.getEntry("xl/workbook.xml") != null) {
      return FormatoDocumento.XLSX;
    }
    throw rechazo(
        "FORMATO_NO_ADMITIDO", "Formato no admitido: solo documentos DOCX u hojas XLSX de Office.");
  }

  private static boolean tieneEntradaQueEmpiezaCon(ZipFile zip, String prefijo) {
    return zip.stream().anyMatch(entrada -> entrada.getName().startsWith(prefijo));
  }

  private static byte[] leerEntrada(ZipFile zip, ZipEntry entrada, int maximo) throws IOException {
    try (InputStream in = zip.getInputStream(entrada)) {
      return in.readNBytes(maximo);
    }
  }

  /** Texto sin bytes nulos ni caracteres de control binarios (CSV en UTF-8 o Windows-1252). */
  private static boolean esTextoPlano(Path archivo) throws IOException {
    try (InputStream in = Files.newInputStream(archivo)) {
      byte[] bloque = new byte[64 * 1024];
      int leidos;
      while ((leidos = in.read(bloque)) > 0) {
        for (int i = 0; i < leidos; i++) {
          int b = bloque[i] & 0xFF;
          if (b < 0x20 && b != '\t' && b != '\n' && b != '\r' && b != '\f') {
            return false;
          }
        }
      }
    }
    return true;
  }

  /** Busca una secuencia de bytes en todo el archivo, por bloques. */
  private static boolean contiene(Path archivo, byte[] patron) throws IOException {
    try (InputStream in = Files.newInputStream(archivo)) {
      byte[] bloque = new byte[64 * 1024 + patron.length];
      int conservados = 0;
      int leidos;
      while ((leidos = in.read(bloque, conservados, bloque.length - conservados)) > 0) {
        int total = conservados + leidos;
        if (indiceDe(bloque, total, patron) >= 0) {
          return true;
        }
        conservados = Math.min(patron.length - 1, total);
        System.arraycopy(bloque, total - conservados, bloque, 0, conservados);
      }
    }
    return false;
  }

  private static int indiceDe(byte[] datos, int longitud, byte[] patron) {
    externo:
    for (int i = 0; i <= longitud - patron.length; i++) {
      for (int j = 0; j < patron.length; j++) {
        if (datos[i + j] != patron[j]) {
          continue externo;
        }
      }
      return i;
    }
    return -1;
  }

  private static byte[] leerCabecera(Path archivo) throws IOException {
    try (InputStream in = Files.newInputStream(archivo)) {
      return in.readNBytes(16);
    }
  }

  private static boolean empiezaCon(byte[] datos, byte[] firma) {
    return datos.length >= firma.length && Arrays.equals(Arrays.copyOf(datos, firma.length), firma);
  }

  static String extension(String nombre) {
    if (nombre == null) {
      return "";
    }
    int punto = nombre.lastIndexOf('.');
    return punto < 0 ? "" : nombre.substring(punto + 1).toLowerCase(Locale.ROOT);
  }

  private static ErrorOperacion rechazo(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.UNSUPPORTED_MEDIA_TYPE, codigo, mensaje);
  }

  private static byte[] ascii(String texto) {
    return texto.getBytes(StandardCharsets.US_ASCII);
  }
}

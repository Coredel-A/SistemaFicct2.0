package bo.edu.uagrm.ficct.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.documentos.ValidadorContenido;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** DEC-T-002: formatos admitidos por contenido real y rechazos (sin contexto de Spring). */
class ValidadorContenidoTests {

  private final ValidadorContenido validador = new ValidadorContenido();

  @TempDir Path carpeta;

  private Path archivo(byte[] contenido) throws Exception {
    return Files.write(Files.createTempFile(carpeta, "prueba", ".bin"), contenido);
  }

  static Stream<Arguments> admitidos() {
    return Stream.of(
        Arguments.of("oficio.pdf", ArchivosDePrueba.pdf(), FormatoDocumento.PDF),
        Arguments.of("OFICIO.PDF", ArchivosDePrueba.pdf(), FormatoDocumento.PDF),
        Arguments.of("nota.docx", ArchivosDePrueba.docx(), FormatoDocumento.DOCX),
        Arguments.of("nota.odt", ArchivosDePrueba.odt(), FormatoDocumento.ODT),
        Arguments.of("tabla.xlsx", ArchivosDePrueba.xlsx(), FormatoDocumento.XLSX),
        Arguments.of("tabla.ods", ArchivosDePrueba.ods(), FormatoDocumento.ODS),
        Arguments.of("tabla.csv", ArchivosDePrueba.csv(), FormatoDocumento.CSV),
        Arguments.of("foto.jpg", ArchivosDePrueba.jpeg(), FormatoDocumento.JPEG),
        Arguments.of("foto.jpeg", ArchivosDePrueba.jpeg(), FormatoDocumento.JPEG),
        Arguments.of("imagen.png", ArchivosDePrueba.png(), FormatoDocumento.PNG),
        Arguments.of("escaneo.tif", ArchivosDePrueba.tiff(), FormatoDocumento.TIFF),
        Arguments.of("escaneo.tiff", ArchivosDePrueba.tiff(), FormatoDocumento.TIFF));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("admitidos")
  void admite_los_formatos_propuestos(String nombre, byte[] contenido, FormatoDocumento esperado)
      throws Exception {
    assertThat(validador.validar(archivo(contenido), nombre)).isEqualTo(esperado);
  }

  static Stream<Arguments> rechazados() {
    return Stream.of(
        Arguments.of("programa.exe", ArchivosDePrueba.ejecutable(), "ARCHIVO_EJECUTABLE"),
        Arguments.of("oficio.pdf", ArchivosDePrueba.ejecutable(), "ARCHIVO_EJECUTABLE"),
        Arguments.of("script.csv", ArchivosDePrueba.script(), "ARCHIVO_EJECUTABLE"),
        Arguments.of("datos.zip", ArchivosDePrueba.zipGenerico(), "ARCHIVO_COMPRIMIDO"),
        Arguments.of("datos.docx", ArchivosDePrueba.zipGenerico(), "ARCHIVO_COMPRIMIDO"),
        Arguments.of("datos.gz", ArchivosDePrueba.gzip(), "ARCHIVO_COMPRIMIDO"),
        Arguments.of("protegido.pdf", ArchivosDePrueba.pdfCifrado(), "DOCUMENTO_PROTEGIDO"),
        Arguments.of("protegido.odt", ArchivosDePrueba.odtCifrado(), "DOCUMENTO_PROTEGIDO"),
        Arguments.of("protegido.docx", ArchivosDePrueba.ole(), "FORMATO_NO_ADMITIDO"),
        Arguments.of("antiguo.doc", ArchivosDePrueba.ole(), "FORMATO_NO_ADMITIDO"),
        Arguments.of("macros.docx", ArchivosDePrueba.docxConMacros(), "DOCUMENTO_CON_MACROS"),
        Arguments.of("imagen.pdf", ArchivosDePrueba.png(), "EXTENSION_NO_COINCIDE"),
        Arguments.of("oficio.docx", ArchivosDePrueba.pdf(), "EXTENSION_NO_COINCIDE"),
        Arguments.of("sin-extension", ArchivosDePrueba.pdf(), "EXTENSION_NO_COINCIDE"),
        Arguments.of("binario.csv", new byte[] {'a', 0, 'b'}, "FORMATO_NO_ADMITIDO"),
        Arguments.of("nota.txt", "texto".getBytes(), "FORMATO_NO_ADMITIDO"),
        Arguments.of("pagina.html", "<html></html>".getBytes(), "FORMATO_NO_ADMITIDO"));
  }

  @ParameterizedTest(name = "{0} → {2}")
  @MethodSource("rechazados")
  void rechaza_contenido_no_admitido(String nombre, byte[] contenido, String codigo)
      throws Exception {
    Path ruta = archivo(contenido);
    assertThatThrownBy(() -> validador.validar(ruta, nombre))
        .isInstanceOf(ErrorOperacion.class)
        .extracting(e -> ((ErrorOperacion) e).codigo())
        .isEqualTo(codigo);
  }

  @Test
  void rechaza_archivos_vacios() throws Exception {
    Path vacio = archivo(new byte[0]);
    assertThatThrownBy(() -> validador.validar(vacio, "vacio.pdf"))
        .isInstanceOf(ErrorOperacion.class)
        .extracting(e -> ((ErrorOperacion) e).codigo())
        .isEqualTo("ARCHIVO_VACIO");
  }
}

package bo.edu.uagrm.ficct.api.ocr;

import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Puerto del motor OCR (ADR-015). Recibe solo la <strong>copia de trabajo</strong> del documento,
 * nunca la ruta ni la clave del original, y devuelve el texto candidato.
 */
public interface MotorOcr {

  /** Formatos que se procesan con OCR. Hojas de cálculo y textos no se tratan como OCR. */
  Set<FormatoDocumento> FORMATOS_ADMITIDOS =
      Set.copyOf(
          EnumSet.of(
              FormatoDocumento.PDF,
              FormatoDocumento.JPEG,
              FormatoDocumento.PNG,
              FormatoDocumento.TIFF));

  /** Línea reconocida con la confianza que informa el motor (0–100), o nula si no la informa. */
  record Segmento(int pagina, int orden, String texto, BigDecimal confianza) {}

  record Resultado(String motor, int paginas, String texto, List<Segmento> segmentos) {}

  /**
   * Extrae el texto de la copia de trabajo.
   *
   * @throws FalloOcr con un código estable si el motor no está disponible o no puede procesarla
   */
  Resultado extraer(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr;

  /** Texto con su posición en la página, en píxeles desde arriba a la izquierda. */
  record Trozo(String texto, int x, int y, int ancho, int alto) {
    public double centroX() {
      return x + ancho / 2.0;
    }

    public double centroY() {
      return y + alto / 2.0;
    }
  }

  /** Palabras de una página y, si usa recuadros de color, el texto de cada uno. */
  record PaginaLeida(List<Trozo> palabras, List<Trozo> recuadros) {}

  /**
   * Extrae el texto con su posición, para tablas y diagramas. Admite pocas páginas.
   *
   * @throws FalloOcr con un código estable si el motor no está disponible o no puede procesarla
   */
  List<PaginaLeida> posiciones(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr;

  /**
   * Palabras de una página y texto de cada celda de sus tablas con líneas. {@code digital} indica
   * que el texto es el del propio documento, sin OCR.
   */
  record PaginaTabla(boolean digital, List<Trozo> palabras, List<Trozo> celdas) {}

  /**
   * Extrae las tablas de un documento. Usa el texto digital del PDF, si lo tiene.
   *
   * @throws FalloOcr con un código estable si el motor no está disponible o no puede procesarla
   */
  List<PaginaTabla> tablas(Path copiaTrabajo, FormatoDocumento formato) throws FalloOcr;

  /** Falla del procesamiento con código estable y mensaje para la persona usuaria. */
  final class FalloOcr extends Exception {
    private final String codigo;

    public FalloOcr(String codigo, String mensaje) {
      super(mensaje);
      this.codigo = codigo;
    }

    public String codigo() {
      return codigo;
    }
  }
}

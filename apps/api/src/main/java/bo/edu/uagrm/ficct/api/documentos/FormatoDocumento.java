package bo.edu.uagrm.ficct.api.documentos;

import java.util.List;
import java.util.Locale;

/**
 * Formatos admitidos para adjuntos. <strong>Propuesta inicial revisable</strong> de DEC-T-002
 * (PDF/PDF-A, DOCX, ODT, XLSX, ODS, CSV, JPG/JPEG, PNG y TIFF); puede cambiar tras validar con
 * Dirección/soporte técnico. El formato se determina por el contenido real del archivo y la
 * extensión debe coincidir con él.
 */
public enum FormatoDocumento {
  PDF("application/pdf", "pdf"),
  DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
  ODT("application/vnd.oasis.opendocument.text", "odt"),
  XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
  ODS("application/vnd.oasis.opendocument.spreadsheet", "ods"),
  CSV("text/csv", "csv"),
  JPEG("image/jpeg", "jpg", "jpeg"),
  PNG("image/png", "png"),
  TIFF("image/tiff", "tif", "tiff");

  private final String tipoContenido;
  private final List<String> extensiones;

  FormatoDocumento(String tipoContenido, String... extensiones) {
    this.tipoContenido = tipoContenido;
    this.extensiones = List.of(extensiones);
  }

  public String tipoContenido() {
    return tipoContenido;
  }

  public List<String> extensiones() {
    return extensiones;
  }

  public boolean admiteExtension(String extension) {
    return extensiones.contains(extension.toLowerCase(Locale.ROOT));
  }
}

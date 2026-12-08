package bo.edu.uagrm.ficct.api.correspondencia;

import java.util.Arrays;
import java.util.Optional;

/**
 * Metadatos de un oficio que se pueden corregir (con historial). El tipo, la fecha de registro, el
 * autor, la fecha de seguimiento (que tiene su propia operación) y la anulación no se corrigen por
 * esta vía.
 *
 * <p>Las columnas proceden de esta lista cerrada: nunca de datos de la solicitud.
 */
public enum CampoCorrespondencia {
  REFERENCIA_EXTERNA("referenciaExterna", "referencia_externa", "Referencia o número", 200, false),
  ASUNTO("asunto", "asunto", "Asunto", 500, false),
  RESUMEN("resumen", "resumen", "Resumen", 4000, false),
  REMITENTE("remitente", "remitente", "Origen o remitente", 300, false),
  DESTINATARIO("destinatario", "destinatario", "Destino o destinatario", 300, false),
  UNIDAD_RELACIONADA("unidadRelacionada", "unidad_relacionada", "Unidad relacionada", 300, false),
  FECHA_DOCUMENTO("fechaDocumento", "fecha_documento", "Fecha del documento", 0, true),
  FECHA_RECEPCION("fechaRecepcion", "fecha_recepcion", "Fecha de recepción", 0, true),
  FECHA_EMISION("fechaEmision", "fecha_emision", "Fecha de emisión", 0, true);

  private final String nombre;
  private final String columna;
  private final String etiqueta;
  private final int longitudMaxima;
  private final boolean esFecha;

  CampoCorrespondencia(
      String nombre, String columna, String etiqueta, int longitudMaxima, boolean esFecha) {
    this.nombre = nombre;
    this.columna = columna;
    this.etiqueta = etiqueta;
    this.longitudMaxima = longitudMaxima;
    this.esFecha = esFecha;
  }

  /** Nombre en la API (JSON). */
  public String nombre() {
    return nombre;
  }

  String columna() {
    return columna;
  }

  public String etiqueta() {
    return etiqueta;
  }

  int longitudMaxima() {
    return longitudMaxima;
  }

  boolean esFecha() {
    return esFecha;
  }

  static Optional<CampoCorrespondencia> porNombre(String nombre) {
    return Arrays.stream(values()).filter(c -> c.nombre.equals(nombre)).findFirst();
  }
}

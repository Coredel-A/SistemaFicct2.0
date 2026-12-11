package bo.edu.uagrm.ficct.api.solicitudes;

/**
 * Entradas del historial de una solicitud. <strong>Catálogo inicial revisable</strong> (DEC-F-022):
 * no son estados ni transiciones (DEC-T-005 pendiente) y ninguna representa una decisión. Las
 * derivaciones y respuestas externas se distinguen como eventos de otra unidad.
 */
public enum TipoActuacionSolicitud {
  /** Alta de la solicitud (sistema). */
  REGISTRO("Registro de la solicitud", false),
  /** Observación registrada por el personal (no es una decisión). */
  OBSERVACION("Observación", false),
  /** Actuación de seguimiento descrita por el personal. */
  ACTUACION("Actuación", false),
  /** Se adjuntó un documento (sistema). */
  DOCUMENTO_AGREGADO("Documento adjuntado", false),
  /** Remisión de la solicitud a otra unidad (CPD, campus u otra), registrada por el personal. */
  DERIVACION_EXTERNA("Derivación a unidad externa", true),
  /**
   * Respuesta comunicada por otra unidad. Es un dato externo: no es una decisión de la Dirección ni
   * del sistema.
   */
  RESPUESTA_EXTERNA("Respuesta de unidad externa", true);

  private final String etiqueta;
  private final boolean externo;

  TipoActuacionSolicitud(String etiqueta, boolean externo) {
    this.etiqueta = etiqueta;
    this.externo = externo;
  }

  public String etiqueta() {
    return etiqueta;
  }

  /** Si la entrada se refiere a una unidad externa (derivación o respuesta). */
  public boolean externo() {
    return externo;
  }
}

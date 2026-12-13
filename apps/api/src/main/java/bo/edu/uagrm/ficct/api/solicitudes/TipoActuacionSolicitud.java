package bo.edu.uagrm.ficct.api.solicitudes;

/**
 * Entradas del historial de una solicitud. <strong>Catálogo inicial revisable</strong> (DEC-F-022):
 * no son estados ni transiciones (DEC-T-005 pendiente). Solo {@link #DETERMINACION} guarda lo que
 * resolvieron las autoridades; las derivaciones y respuestas externas se distinguen como eventos de
 * otra unidad.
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
  RESPUESTA_EXTERNA("Respuesta de unidad externa", true),
  /** El personal anotó qué requisitos se cumplen, faltan o no aplican. */
  REQUISITOS_REVISADOS("Requisitos verificados", false),
  /** Se pasó a revisión para la reunión de las autoridades. */
  EN_REVISION("En revisión", false),
  /** Lo que resolvieron las autoridades, registrado por el Director. */
  DETERMINACION("Determinación de las autoridades", false),
  /** El trámite terminó después de resolverse. */
  FINALIZACION("Trámite finalizado", false),
  /** Corrección de datos con motivo; guarda los valores anteriores. */
  CORRECCION("Corrección de datos", false),
  /** Anulación con motivo; la solicitud queda de solo lectura. */
  ANULACION("Anulación", false);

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

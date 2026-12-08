package bo.edu.uagrm.ficct.api.correspondencia;

/**
 * Tipos de entrada del historial de un oficio.
 *
 * <p><strong>Catálogo inicial revisable</strong> (FEAT-CORR-001: "catálogo de eventos por validar";
 * DEC-F-022). Solo distingue lo confirmado: respuesta externa y reiterativa relacionada. Otras
 * actuaciones (por ejemplo, una derivación) se registran como {@link #ACTUACION} con su descripción
 * libre, sin inventar un vocabulario. Los demás tipos los registra el sistema al operar.
 */
public enum TipoActuacion {
  /** Alta del registro (sistema). */
  REGISTRO("Registro"),
  /** Actuación descrita por el usuario. */
  ACTUACION("Actuación"),
  /** Respuesta recibida de otra unidad: dato externo, no decisión interna. */
  RESPUESTA_EXTERNA("Respuesta externa"),
  /** Se registró una reiterativa relacionada con este oficio (no se envía). */
  REITERATIVA_REGISTRADA("Reiterativa registrada"),
  /** Cambio de la fecha de seguimiento (sistema, con valor anterior y nuevo). */
  SEGUIMIENTO_ACTUALIZADO("Seguimiento actualizado"),
  /** Se adjuntó un documento (sistema). */
  ADJUNTO_AGREGADO("Documento adjuntado"),
  /** Se relacionó con otro registro de correspondencia (sistema). */
  RELACION_REGISTRADA("Relación registrada"),
  /** Corrección de metadatos con motivo; el detalle por campo está en las correcciones. */
  CORRECCION("Corrección de datos"),
  /** Anulación con motivo; el registro y su evidencia se conservan. */
  ANULACION("Anulación");

  private final String etiqueta;

  TipoActuacion(String etiqueta) {
    this.etiqueta = etiqueta;
  }

  public String etiqueta() {
    return etiqueta;
  }
}

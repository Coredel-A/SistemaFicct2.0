package bo.edu.uagrm.ficct.api.seguridad;

/**
 * Permisos de las operaciones implementadas hasta ahora.
 *
 * <p>Solo se declaran permisos de operaciones que existen en el código. Cada incremento añade los
 * suyos a esta enumeración y a {@link MatrizPermisos}.
 */
public enum Permiso {
  /** Consultar la propia sesión (CU-01). */
  CONSULTAR_SESION_PROPIA,

  /** Listar, crear y desactivar cuentas de Coordinación y Secretaría/Auxiliar (CU-02). */
  ADMINISTRAR_CUENTAS,

  /** Consultar y buscar correspondencia, su historial, alertas internas y adjuntos (CU-08). */
  CONSULTAR_CORRESPONDENCIA,

  /**
   * Registrar correspondencia, adjuntos, actuaciones, respuestas externas, reiterativas, relaciones
   * y fechas de seguimiento (CU-05, CU-06, CU-07).
   */
  REGISTRAR_CORRESPONDENCIA,

  /**
   * Corregir metadatos de un oficio con historial del valor anterior y nuevo, motivo, actor y fecha
   * (base provisional de FEAT-CORR-001). Corresponde a "modificar" / "modificar metadatos" de la
   * fila "Correspondencia y documentos" de la matriz inicial.
   */
  CORREGIR_CORRESPONDENCIA,

  /**
   * Anular un oficio conservando el registro y su evidencia. <strong>Ningún perfil lo
   * tiene:</strong> la matriz vigente no autoriza la anulación; queda denegada hasta que
   * Dirección/Secretaría definan quién puede anular.
   */
  ANULAR_CORRESPONDENCIA;

  /** Autoridad de Spring Security asociada (por ejemplo, {@code PERM_ADMINISTRAR_CUENTAS}). */
  public String autoridad() {
    return "PERM_" + name();
  }
}

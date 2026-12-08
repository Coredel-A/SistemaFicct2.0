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
  ADMINISTRAR_CUENTAS;

  /** Autoridad de Spring Security asociada (por ejemplo, {@code PERM_ADMINISTRAR_CUENTAS}). */
  public String autoridad() {
    return "PERM_" + name();
  }
}

package bo.edu.uagrm.ficct.api.seguridad;

/**
 * Perfiles fijos de acceso de la primera versión (DEC-F-001, DEC-F-012).
 *
 * <p>Son perfiles técnicos de acceso: no determinan quién tiene autoridad institucional para
 * resolver un trámite. Sus permisos están en {@link MatrizPermisos}.
 */
public enum Perfil {
  DIRECTOR("Director de Carrera"),
  COORDINACION("Coordinación Académica"),
  SECRETARIA("Secretaría/Auxiliar");

  private final String descripcion;

  Perfil(String descripcion) {
    this.descripcion = descripcion;
  }

  public String descripcion() {
    return descripcion;
  }

  /** Autoridad de Spring Security que identifica el perfil (por ejemplo, {@code ROLE_DIRECTOR}). */
  public String rol() {
    return "ROLE_" + name();
  }
}

package bo.edu.uagrm.ficct.api.seguridad;

/** Atributos que la API guarda en la sesión HTTP autenticada. Nunca contienen secretos. */
public final class AtributosSesion {

  public static final String USUARIO_ID = "ficct.usuarioId";
  public static final String AUTENTICADO_EN = "ficct.autenticadoEn";
  public static final String ULTIMA_ACTIVIDAD = "ficct.ultimaActividad";

  private AtributosSesion() {}
}

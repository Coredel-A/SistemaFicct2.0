package bo.edu.uagrm.ficct.api.seguridad;

import java.util.List;

/**
 * Cuerpo JSON de error con un código estable que la interfaz puede interpretar.
 *
 * @param codigo identificador del error (por ejemplo, {@code SESION_EXPIRADA})
 * @param mensaje texto para la persona usuaria, sin detalles internos
 * @param detalles aclaraciones opcionales (por ejemplo, reglas de contraseña incumplidas)
 */
public record RespuestaError(String codigo, String mensaje, List<String> detalles) {

  public RespuestaError(String codigo, String mensaje) {
    this(codigo, mensaje, List.of());
  }
}

package bo.edu.uagrm.ficct.api.cuentas;

import java.util.Locale;
import java.util.regex.Pattern;

/** Normalización y validación del nombre de usuario (coincide con la restricción de la tabla). */
public final class NombreUsuario {

  private static final Pattern FORMATO = Pattern.compile("^[a-z0-9._-]{3,64}$");

  private NombreUsuario() {}

  public static String normalizar(String valor) {
    return valor == null ? "" : valor.strip().toLowerCase(Locale.ROOT);
  }

  public static boolean esValido(String normalizado) {
    return FORMATO.matcher(normalizado).matches();
  }
}

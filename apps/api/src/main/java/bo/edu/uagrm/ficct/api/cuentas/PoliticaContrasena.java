package bo.edu.uagrm.ficct.api.cuentas;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Política mínima de contraseñas. Valores técnicos iniciales y configurables ({@code
 * ficct.contrasena.*}); revisables tras la validación de seguridad (DEC-T-004).
 *
 * @param longitudMinima caracteres mínimos
 * @param costeBcrypt factor de coste de BCrypt (RNF-04)
 */
@ConfigurationProperties("ficct.contrasena")
public record PoliticaContrasena(
    @DefaultValue("12") int longitudMinima, @DefaultValue("12") int costeBcrypt) {

  /** Límite de BCrypt: ignora lo que exceda 72 bytes, por lo que se rechaza. */
  static final int MAXIMO_BYTES = 72;

  public PoliticaContrasena {
    if (longitudMinima < 8) {
      throw new IllegalArgumentException("ficct.contrasena.longitud-minima no puede ser menor a 8");
    }
    if (costeBcrypt < 4 || costeBcrypt > 31) {
      throw new IllegalArgumentException("ficct.contrasena.coste-bcrypt debe estar entre 4 y 31");
    }
  }

  /** Devuelve los incumplimientos; lista vacía si la contraseña es aceptable. */
  public List<String> incumplimientos(String contrasena, String nombreUsuario) {
    List<String> errores = new ArrayList<>();
    if (contrasena == null || contrasena.isBlank()) {
      errores.add("La contraseña es obligatoria.");
      return errores;
    }
    if (contrasena.codePointCount(0, contrasena.length()) < longitudMinima) {
      errores.add("La contraseña debe tener al menos " + longitudMinima + " caracteres.");
    }
    if (contrasena.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
      errores.add("La contraseña es demasiado larga (máximo " + MAXIMO_BYTES + " bytes).");
    }
    if (nombreUsuario != null
        && !nombreUsuario.isBlank()
        && contrasena.toLowerCase(Locale.ROOT).contains(nombreUsuario.toLowerCase(Locale.ROOT))) {
      errores.add("La contraseña no puede contener el nombre de usuario.");
    }
    return errores;
  }
}

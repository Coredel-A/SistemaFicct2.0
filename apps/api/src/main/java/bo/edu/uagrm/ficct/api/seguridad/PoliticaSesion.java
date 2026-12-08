package bo.edu.uagrm.ficct.api.seguridad;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Tiempos de sesión (DEC-T-004, ADR-011). <strong>Valores iniciales revisables</strong>: 30 minutos
 * de inactividad y 8 horas como máximo. Se configuran con {@code ficct.sesion.*}.
 */
@ConfigurationProperties("ficct.sesion")
public record PoliticaSesion(
    @DefaultValue("30m") Duration inactividad, @DefaultValue("8h") Duration duracionMaxima) {

  public PoliticaSesion {
    if (inactividad.isNegative() || inactividad.isZero()) {
      throw new IllegalArgumentException("ficct.sesion.inactividad debe ser positiva");
    }
    if (duracionMaxima.compareTo(inactividad) < 0) {
      throw new IllegalArgumentException(
          "ficct.sesion.duracion-maxima no puede ser menor que ficct.sesion.inactividad");
    }
  }
}

package bo.edu.uagrm.ficct.api.ocr;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configuración del OCR (ADR-015). <strong>Deshabilitado por defecto</strong>: solo se habilita en
 * desarrollo, con el servicio local de {@code apps/ocr}. Valores técnicos iniciales, revisables.
 */
@Component
public class PropiedadesOcr {

  private final boolean habilitado;
  private final String url;
  private final String token;
  private final Duration tiempoMaximo;

  public PropiedadesOcr(
      @Value("${ficct.ocr.habilitado}") boolean habilitado,
      @Value("${ficct.ocr.url}") String url,
      @Value("${ficct.ocr.token-servicio}") String token,
      @Value("${ficct.ocr.tiempo-maximo}") Duration tiempoMaximo) {
    if (habilitado && (token == null || token.strip().length() < 16)) {
      throw new IllegalStateException(
          "Con el OCR habilitado, defina OCR_TOKEN_SERVICIO (al menos 16 caracteres), el mismo"
              + " que usa el servicio OCR.");
    }
    this.habilitado = habilitado;
    this.url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    this.token = token;
    this.tiempoMaximo = tiempoMaximo;
  }

  public boolean habilitado() {
    return habilitado;
  }

  public String url() {
    return url;
  }

  /** Token compartido con el servicio OCR. No se registra en logs ni en la bitácora. */
  String token() {
    return token;
  }

  public Duration tiempoMaximo() {
    return tiempoMaximo;
  }
}

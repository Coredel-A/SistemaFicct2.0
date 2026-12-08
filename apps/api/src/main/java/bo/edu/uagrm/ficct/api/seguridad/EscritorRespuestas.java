package bo.edu.uagrm.ficct.api.seguridad;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Escribe respuestas de error JSON desde filtros, fuera de Spring MVC. */
@Component
public class EscritorRespuestas {

  private final JsonMapper json;

  public EscritorRespuestas(JsonMapper json) {
    this.json = json;
  }

  public void escribir(HttpServletResponse response, int estado, RespuestaError error)
      throws IOException {
    response.setStatus(estado);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write(json.writeValueAsString(error));
  }
}

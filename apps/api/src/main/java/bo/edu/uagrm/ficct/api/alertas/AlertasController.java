package bo.edu.uagrm.ficct.api.alertas;

import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.Alerta;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.NuevaAtencion;
import bo.edu.uagrm.ficct.api.alertas.AlertasDtos.RespuestaAlertas;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Alertas operativas y su atención (Incremento 7, MOD-15). Sin modificación ni borrado. */
@RestController
public class AlertasController {

  private final AlertasService alertas;

  public AlertasController(AlertasService alertas) {
    this.alertas = alertas;
  }

  @GetMapping("/api/alertas")
  public RespuestaAlertas vigentes(@AuthenticationPrincipal UsuarioAutenticado actor) {
    return alertas.vigentes(actor);
  }

  @PostMapping("/api/alertas/atenciones")
  @ResponseStatus(HttpStatus.CREATED)
  public Alerta atender(
      @Valid @RequestBody NuevaAtencion datos,
      @AuthenticationPrincipal UsuarioAutenticado actor,
      HttpServletRequest request) {
    return alertas.atender(datos, actor, request.getRemoteAddr());
  }
}

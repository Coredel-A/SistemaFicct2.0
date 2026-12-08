package bo.edu.uagrm.ficct.api.seguridad;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

/**
 * Respuestas JSON claras para 401/403. Los accesos denegados a usuarios autenticados se auditan.
 */
@Component
public class ManejadoresSeguridad {

  private final EscritorRespuestas respuestas;
  private final RegistroAuditoria auditoria;

  public ManejadoresSeguridad(EscritorRespuestas respuestas, RegistroAuditoria auditoria) {
    this.respuestas = respuestas;
    this.auditoria = auditoria;
  }

  public AuthenticationEntryPoint noAutenticado() {
    return (request, response, excepcion) ->
        respuestas.escribir(
            response,
            HttpServletResponse.SC_UNAUTHORIZED,
            new RespuestaError("NO_AUTENTICADO", "Debe iniciar sesión."));
  }

  public AccessDeniedHandler accesoDenegado() {
    return (request, response, excepcion) -> {
      if (excepcion instanceof CsrfException) {
        respuestas.escribir(
            response,
            HttpServletResponse.SC_FORBIDDEN,
            new RespuestaError(
                "CSRF_INVALIDO",
                "La solicitud no es válida. Recargue la página e intente de nuevo."));
        return;
      }
      Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
      if (autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioAutenticado u) {
        auditoria.registrar(
            EventoAuditoria.de(AccionAuditoria.ACCESO_DENEGADO, ResultadoAuditoria.DENEGADO)
                .actor(u.id(), u.nombreUsuario())
                .ip(request.getRemoteAddr())
                .detalle("metodo", request.getMethod())
                .detalle("ruta", request.getRequestURI())
                .detalle("perfil", u.perfil().name())
                .construir());
      }
      respuestas.escribir(
          response,
          HttpServletResponse.SC_FORBIDDEN,
          new RespuestaError("ACCESO_DENEGADO", "No tiene permiso para realizar esta acción."));
    };
  }
}

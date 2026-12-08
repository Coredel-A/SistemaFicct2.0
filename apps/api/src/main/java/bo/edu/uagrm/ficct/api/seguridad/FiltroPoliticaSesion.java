package bo.edu.uagrm.ficct.api.seguridad;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.cuentas.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Aplica la política de sesión en cada petición autenticada a {@code /api}:
 *
 * <ul>
 *   <li>cierra la sesión tras el tiempo de inactividad configurado (30 min por defecto);
 *   <li>cierra la sesión al superar la duración máxima (8 h por defecto), aunque haya actividad;
 *   <li>cierra la sesión si la cuenta fue desactivada.
 * </ul>
 *
 * <p>El contenedor también expira la sesión por inactividad; este filtro lo hace de forma
 * explícita, auditada y comprobable. Se registra dentro de la cadena de seguridad (no como filtro
 * global).
 */
public class FiltroPoliticaSesion extends OncePerRequestFilter {

  /** Rutas que no requieren sesión: una sesión vencida se descarta y la petición continúa. */
  private static final Set<String> RUTAS_SIN_SESION = Set.of("/api/auth/login", "/api/auth/csrf");

  private final PoliticaSesion politica;
  private final UsuarioRepository usuarios;
  private final RegistroAuditoria auditoria;
  private final EscritorRespuestas respuestas;
  private final Clock reloj;

  public FiltroPoliticaSesion(
      PoliticaSesion politica,
      UsuarioRepository usuarios,
      RegistroAuditoria auditoria,
      EscritorRespuestas respuestas,
      Clock reloj) {
    this.politica = politica;
    this.usuarios = usuarios;
    this.auditoria = auditoria;
    this.respuestas = respuestas;
    this.reloj = reloj;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith(request.getContextPath() + "/api/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain cadena)
      throws ServletException, IOException {
    HttpSession sesion = request.getSession(false);
    if (sesion == null || sesion.getAttribute(AtributosSesion.AUTENTICADO_EN) == null) {
      cadena.doFilter(request, response);
      return;
    }

    Instant ahora = reloj.instant();
    Instant autenticadoEn = (Instant) sesion.getAttribute(AtributosSesion.AUTENTICADO_EN);
    Instant ultimaActividad = (Instant) sesion.getAttribute(AtributosSesion.ULTIMA_ACTIVIDAD);
    Long usuarioId = (Long) sesion.getAttribute(AtributosSesion.USUARIO_ID);

    String motivo = null;
    if (ultimaActividad == null
        || Duration.between(ultimaActividad, ahora).compareTo(politica.inactividad()) >= 0) {
      motivo = "INACTIVIDAD";
    } else if (Duration.between(autenticadoEn, ahora).compareTo(politica.duracionMaxima()) >= 0) {
      motivo = "DURACION_MAXIMA";
    } else if (usuarioId == null || !usuarios.consultarActivo(usuarioId).orElse(false)) {
      motivo = "CUENTA_DESACTIVADA";
    }

    if (motivo == null) {
      sesion.setAttribute(AtributosSesion.ULTIMA_ACTIVIDAD, ahora);
      cadena.doFilter(request, response);
      return;
    }

    sesion.invalidate();
    SecurityContextHolder.clearContext();
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.SESION_FINALIZADA, ResultadoAuditoria.EXITO)
            .actor(usuarioId, null)
            .entidad("usuario", usuarioId)
            .ip(request.getRemoteAddr())
            .detalle("motivo", motivo)
            .construir());

    String ruta = request.getRequestURI().substring(request.getContextPath().length());
    if (RUTAS_SIN_SESION.contains(ruta)) {
      cadena.doFilter(request, response);
      return;
    }
    String mensaje =
        "CUENTA_DESACTIVADA".equals(motivo)
            ? "Su cuenta fue desactivada. Consulte a Dirección."
            : "Su sesión expiró. Inicie sesión nuevamente.";
    respuestas.escribir(
        response,
        HttpServletResponse.SC_UNAUTHORIZED,
        new RespuestaError("SESION_EXPIRADA", mensaje));
  }
}

package bo.edu.uagrm.ficct.api.autenticacion;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.autenticacion.SesionDtos.SesionVigente;
import bo.edu.uagrm.ficct.api.autenticacion.SesionDtos.SolicitudInicioSesion;
import bo.edu.uagrm.ficct.api.cuentas.NombreUsuario;
import bo.edu.uagrm.ficct.api.cuentas.Usuario;
import bo.edu.uagrm.ficct.api.cuentas.UsuarioRepository;
import bo.edu.uagrm.ficct.api.seguridad.AtributosSesion;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.PoliticaSesion;
import bo.edu.uagrm.ficct.api.seguridad.RespuestaError;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Inicio, consulta y cierre de sesión de las cuentas internas (RF-01, CU-01). */
@RestController
@RequestMapping("/api/auth")
public class AutenticacionController {

  private static final String CREDENCIALES_INVALIDAS = "Usuario o contraseña incorrectos.";

  private final AuthenticationManager gestorAutenticacion;
  private final SecurityContextRepository repositorioContexto;
  private final UsuarioRepository usuarios;
  private final RegistroAuditoria auditoria;
  private final PoliticaSesion politicaSesion;
  private final Clock reloj;

  public AutenticacionController(
      AuthenticationManager gestorAutenticacion,
      SecurityContextRepository repositorioContexto,
      UsuarioRepository usuarios,
      RegistroAuditoria auditoria,
      PoliticaSesion politicaSesion,
      Clock reloj) {
    this.gestorAutenticacion = gestorAutenticacion;
    this.repositorioContexto = repositorioContexto;
    this.usuarios = usuarios;
    this.auditoria = auditoria;
    this.politicaSesion = politicaSesion;
    this.reloj = reloj;
  }

  /**
   * Emite la cookie {@code XSRF-TOKEN} que la interfaz devuelve en la cabecera {@code X-XSRF-TOKEN}
   * de cada petición que modifica datos.
   */
  @GetMapping("/csrf")
  public ResponseEntity<Void> csrf(CsrfToken token) {
    token.getToken();
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/login")
  public ResponseEntity<?> iniciarSesion(
      @Valid @RequestBody SolicitudInicioSesion solicitud,
      HttpServletRequest request,
      HttpServletResponse response) {
    Authentication autenticacion;
    try {
      autenticacion =
          gestorAutenticacion.authenticate(
              UsernamePasswordAuthenticationToken.unauthenticated(
                  solicitud.nombreUsuario(), solicitud.contrasena()));
    } catch (AuthenticationException e) {
      registrarFallo(solicitud.nombreUsuario(), e, request);
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(new RespuestaError("CREDENCIALES_INVALIDAS", CREDENCIALES_INVALIDAS));
    }

    UsuarioAutenticado usuario = (UsuarioAutenticado) autenticacion.getPrincipal();
    Instant ahora = reloj.instant();

    // Nueva sesión en cada inicio: evita la fijación de sesión.
    HttpSession anterior = request.getSession(false);
    if (anterior != null) {
      anterior.invalidate();
    }
    HttpSession sesion = request.getSession(true);
    sesion.setMaxInactiveInterval((int) politicaSesion.inactividad().toSeconds());
    sesion.setAttribute(AtributosSesion.USUARIO_ID, usuario.id());
    sesion.setAttribute(AtributosSesion.AUTENTICADO_EN, ahora);
    sesion.setAttribute(AtributosSesion.ULTIMA_ACTIVIDAD, ahora);

    SecurityContext contexto = SecurityContextHolder.createEmptyContext();
    contexto.setAuthentication(autenticacion);
    SecurityContextHolder.setContext(contexto);
    repositorioContexto.saveContext(contexto, request, response);

    // Rotación del token CSRF tras autenticarse: la interfaz solicita uno nuevo en /csrf.
    CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null, request, response);

    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.INICIO_SESION, ResultadoAuditoria.EXITO)
            .actor(usuario.id(), usuario.nombreUsuario())
            .entidad("usuario", usuario.id())
            .ip(request.getRemoteAddr())
            .detalle("perfil", usuario.perfil().name())
            .construir());
    return ResponseEntity.ok(sesionVigente(usuario, ahora));
  }

  @GetMapping("/sesion")
  public SesionVigente sesion(
      @AuthenticationPrincipal UsuarioAutenticado usuario, HttpServletRequest request) {
    HttpSession sesion = request.getSession(false);
    Instant autenticadoEn =
        sesion == null
            ? reloj.instant()
            : (Instant) sesion.getAttribute(AtributosSesion.AUTENTICADO_EN);
    return sesionVigente(usuario, autenticadoEn);
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> cerrarSesion(
      @AuthenticationPrincipal UsuarioAutenticado usuario,
      HttpServletRequest request,
      HttpServletResponse response) {
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.CIERRE_SESION, ResultadoAuditoria.EXITO)
            .actor(usuario.id(), usuario.nombreUsuario())
            .entidad("usuario", usuario.id())
            .ip(request.getRemoteAddr())
            .construir());
    HttpSession sesion = request.getSession(false);
    if (sesion != null) {
      sesion.invalidate();
    }
    SecurityContextHolder.clearContext();
    CookieCsrfTokenRepository.withHttpOnlyFalse().saveToken(null, request, response);
    return ResponseEntity.noContent().build();
  }

  private SesionVigente sesionVigente(UsuarioAutenticado usuario, Instant autenticadoEn) {
    return new SesionVigente(
        usuario.id(),
        usuario.nombreUsuario(),
        usuario.nombreCompleto(),
        usuario.perfil(),
        usuario.perfil().descripcion(),
        MatrizPermisos.permisosDe(usuario.perfil()),
        politicaSesion.inactividad().toSeconds(),
        autenticadoEn.plus(politicaSesion.duracionMaxima()));
  }

  /**
   * Audita el intento fallido. Solo se guarda el nombre de usuario si corresponde a una cuenta
   * existente: así no se almacena texto arbitrario (por ejemplo, una contraseña escrita por error
   * en el campo de usuario).
   */
  private void registrarFallo(
      String nombreUsuario, AuthenticationException excepcion, HttpServletRequest request) {
    Optional<Usuario> cuenta =
        usuarios.findByNombreUsuario(NombreUsuario.normalizar(nombreUsuario));
    EventoAuditoria.Builder evento =
        EventoAuditoria.de(AccionAuditoria.INICIO_SESION_FALLIDO, ResultadoAuditoria.FALLO)
            .ip(request.getRemoteAddr());
    if (cuenta.isPresent()) {
      Usuario u = cuenta.get();
      evento
          .actor(u.getId(), u.getNombreUsuario())
          .entidad("usuario", u.getId())
          .detalle("motivo", u.isActivo() ? "CREDENCIALES_INVALIDAS" : "CUENTA_DESACTIVADA");
    } else {
      evento.detalle("motivo", "CUENTA_INEXISTENTE");
    }
    auditoria.registrar(evento.construir());
  }
}

package bo.edu.uagrm.ficct.api.docentes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.DetalleDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.EstadoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.NuevaVigencia;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.NuevoDocente;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.NuevosDatos;
import bo.edu.uagrm.ficct.api.docentes.DocenteDtos.ResumenDocente;
import bo.edu.uagrm.ficct.api.seguridad.MatrizPermisos;
import bo.edu.uagrm.ficct.api.seguridad.Permiso;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.shared.paginacion.Pagina;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Directorio mínimo de docentes activos (Incremento 4, MOD-09; FEAT-ACAD-001 etapa B; DEC-F-024).
 *
 * <p>El directorio se alimenta a mano desde el plantel docente oficial de la carrera (validado el
 * 2026-12-11); nunca se deduce de postulaciones (MOD-10) ni de ofertas históricas. Vigencia y datos
 * (correo institucional, categoría) son historiales de solo inserción. Los permisos definitivos
 * siguen pendientes.
 */
@Service
public class DocenteService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_DOCENTES')";
  static final String ADMINISTRAR = "hasAuthority('PERM_ADMINISTRAR_DOCENTES')";

  static final String AVISO =
      "El estado refleja la última vigencia registrada por el personal con su fuente; no acredita"
          + " por sí solo la condición laboral. Las asignaciones listadas provienen de ofertas"
          + " registradas y no prueban un vínculo vigente.";

  private final DocenteRepositorio repositorio;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;

  DocenteService(DocenteRepositorio repositorio, RegistroAuditoria auditoria, Clock reloj) {
    this.repositorio = repositorio;
    this.auditoria = auditoria;
    this.reloj = reloj;
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<ResumenDocente> listar(
      EstadoDocente estado, String texto, List<Long> ids, int pagina, int tamano) {
    if (ids != null && ids.size() > Pagina.TAMANO_MAXIMO) {
      throw ErrorOperacion.datosInvalidos(
          "DEMASIADOS_IDENTIFICADORES",
          "Se pueden consultar como máximo " + Pagina.TAMANO_MAXIMO + " docentes por id a la vez.");
    }
    return repositorio.listar(estado, texto(texto), ids, pagina, tamano);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleDocente detalle(long id) {
    ResumenDocente docente = buscar(id);
    return new DetalleDocente(
        docente,
        repositorio.historial(id),
        repositorio.historialDatos(id),
        repositorio.asignaciones(id),
        puedeVerPostulantes() ? repositorio.origen(id).orElse(null) : null,
        AVISO);
  }

  /** Los datos de postulantes son solo de Dirección (DEC-F-014). */
  private static boolean puedeVerPostulantes() {
    Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
    return autenticacion != null
        && autenticacion.getAuthorities().stream()
            .anyMatch(a -> Permiso.CONSULTAR_POSTULANTES.autoridad().equals(a.getAuthority()));
  }

  /** Alta en el directorio: crea el docente y su primera vigencia (activo) con la fuente. */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public DetalleDocente registrar(NuevoDocente s, UsuarioAutenticado actor, String ip) {
    String identificador = texto(s.identificador());
    if (identificador != null && repositorio.existeIdentificador(identificador)) {
      throw ErrorOperacion.conflicto(
          "IDENTIFICADOR_DUPLICADO", "Ya existe un docente con el identificador " + identificador);
    }
    Long postulacion = s.postulacionOrigenId();
    if (postulacion != null) {
      if (!MatrizPermisos.tienePermiso(actor.perfil(), Permiso.CONSULTAR_POSTULANTES)) {
        throw new ErrorOperacion(
            HttpStatus.FORBIDDEN,
            "ORIGEN_SOLO_DIRECTOR",
            "Solo el Director puede indicar la postulación de origen.");
      }
      if (repositorio.convocatoriaDePostulacion(postulacion).isEmpty()) {
        throw ErrorOperacion.datosInvalidos(
            "POSTULACION_INEXISTENTE", "No existe la postulación indicada.");
      }
      if (repositorio.postulacionYaUsada(postulacion)) {
        throw ErrorOperacion.conflicto(
            "POSTULACION_YA_USADA", "Esa postulación ya es el origen de otro docente.");
      }
    }
    Instant ahora = reloj.instant();
    long id =
        repositorio.insertarDocente(s.nombreCompleto().strip(), identificador, ahora, actor.id());
    repositorio.insertarVigencia(
        id, EstadoDocente.ACTIVO, s.activoDesde(), s.fuente().strip(), ahora, actor.id());
    repositorio.insertarDatos(
        id, correo(s.correoInstitucional()), s.categoria(), s.fuente().strip(), ahora, actor.id());
    if (postulacion != null) {
      repositorio.insertarOrigen(id, postulacion, ahora, actor.id());
    }
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.DOCENTE_REGISTRADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("docente", id)
            .ip(ip)
            .detalle("activoDesde", s.activoDesde().toString())
            .detalle("conPostulacionOrigen", String.valueOf(postulacion != null))
            .construir());
    return detalle(id);
  }

  /**
   * Agrega un evento de vigencia (activo/inactivo) al historial. Debe cambiar el estado vigente y
   * no puede fecharse antes de la vigencia actual; los eventos anteriores no se modifican.
   */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public DetalleDocente registrarVigencia(
      long id, NuevaVigencia s, UsuarioAutenticado actor, String ip) {
    repositorio.bloquear(id);
    ResumenDocente actual = buscar(id);
    if (actual.estado() == s.estado()) {
      throw ErrorOperacion.datosInvalidos(
          "ESTADO_SIN_CAMBIO",
          "El docente ya figura como "
              + s.estado().name().toLowerCase(Locale.ROOT)
              + " desde "
              + actual.estadoDesde()
              + ".");
    }
    if (s.desde().isBefore(actual.estadoDesde())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_ANTERIOR_A_VIGENCIA",
          "La fecha no puede ser anterior a la vigencia actual (" + actual.estadoDesde() + ").");
    }
    repositorio.insertarVigencia(
        id, s.estado(), s.desde(), s.fuente().strip(), reloj.instant(), actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.DOCENTE_VIGENCIA_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("docente", id)
            .ip(ip)
            .detalle("estado", s.estado().name())
            .detalle("desde", s.desde().toString())
            .construir());
    return detalle(id);
  }

  /** Registra un cambio de correo institucional o categoría; los datos anteriores se conservan. */
  @PreAuthorize(ADMINISTRAR)
  @Transactional
  public DetalleDocente registrarDatos(
      long id, NuevosDatos s, UsuarioAutenticado actor, String ip) {
    repositorio.bloquear(id);
    ResumenDocente actual = buscar(id);
    String correo = correo(s.correoInstitucional());
    if (correo.equals(actual.correoInstitucional()) && s.categoria() == actual.categoria()) {
      throw ErrorOperacion.datosInvalidos(
          "DATOS_SIN_CAMBIO", "El correo y la categoría coinciden con los registrados.");
    }
    repositorio.insertarDatos(
        id, correo, s.categoria(), s.fuente().strip(), reloj.instant(), actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.DOCENTE_DATOS_REGISTRADOS, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("docente", id)
            .ip(ip)
            .detalle("categoria", s.categoria().name())
            .construir());
    return detalle(id);
  }

  /** Correo normalizado: sin espacios exteriores y en minúsculas. */
  private static String correo(String valor) {
    return valor.strip().toLowerCase(Locale.ROOT);
  }

  private ResumenDocente buscar(long id) {
    return repositorio
        .docente(id)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado("DOCENTE_NO_ENCONTRADO", "No existe el docente indicado."));
  }

  private static String texto(String valor) {
    return valor == null || valor.isBlank() ? null : valor.strip();
  }
}

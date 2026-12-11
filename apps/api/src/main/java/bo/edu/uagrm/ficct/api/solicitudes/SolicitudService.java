package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaVersionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoRequisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Pagina;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Resumen;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudActuacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudDerivacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudRespuestaExterna;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoNota;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoTramite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ValorLimite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.VersionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.Filtro;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.NuevaActuacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.NuevaSolicitud;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Solicitudes estudiantiles registradas por el personal interno (FEAT-SOL-001; RF-09, RF-10, RF-11
 * parcial, RF-24; CU-09, CU-12, CU-13 parcial, CU-34).
 *
 * <p>Sin decisiones pendientes codificadas: no hay estados manuales ni transiciones (DEC-T-005), no
 * se registran determinaciones (autoridad que resuelve pendiente, DEC-F-016), no se validan
 * requisitos obligatorios ni elegibilidad (DEC-F-006, DEC-F-008) y no hay plazos. El historial y
 * los datos de la solicitud son de solo inserción. Derivaciones y respuestas externas se guardan
 * como eventos de otra unidad, con su resultado tal como fue comunicado (DEC-F-007).
 */
@Service
public class SolicitudService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_SOLICITUDES')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_SOLICITUDES')";
  static final String ADMINISTRAR_CATALOGO = "hasAuthority('PERM_ADMINISTRAR_CATALOGO_REQUISITOS')";

  private static final int TAMANO_PAGINA_MAXIMO = 100;

  private final SolicitudRepositorio repositorio;
  private final EnsambladorSolicitud ensamblador;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;

  SolicitudService(
      SolicitudRepositorio repositorio,
      EnsambladorSolicitud ensamblador,
      RegistroAuditoria auditoria) {
    this.repositorio = repositorio;
    this.ensamblador = ensamblador;
    this.auditoria = auditoria;
    this.reloj = ensamblador.reloj();
  }

  private LocalDate hoy() {
    return ensamblador.hoy();
  }

  // ---------- catálogo ----------

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<TipoTramite> tiposTramite() {
    return repositorio.tiposTramite();
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<VersionRequisitos> versionesRequisitos(String tipoTramite) {
    tipo(tipoTramite);
    return repositorio.versiones(tipoTramite);
  }

  /**
   * Registra una versión nueva del catálogo de requisitos (no modifica las anteriores ni las
   * solicitudes ya registradas). No se admite en tipos no habilitados: para la exención CUP/PSA los
   * requisitos no están confirmados (DEC-F-008).
   */
  @PreAuthorize(ADMINISTRAR_CATALOGO)
  @Transactional
  public VersionRequisitos registrarVersion(
      String tipoTramite, NuevaVersionRequisitos s, UsuarioAutenticado actor, String ip) {
    TipoTramite tipo = tipo(tipoTramite);
    exigirHabilitado(tipo);
    repositorio.bloquearTipoTramite(tipo.codigo());
    int numero = repositorio.siguienteNumeroVersion(tipo.codigo());
    long id =
        repositorio.insertarVersion(
            tipo.codigo(),
            numero,
            s.fuente().strip(),
            s.vigenteDesde(),
            texto(s.observacion()),
            reloj.instant(),
            actor.id());
    int orden = 1;
    for (NuevoRequisito r : s.requisitos()) {
      repositorio.insertarRequisito(id, orden++, r.descripcion().strip(), r.origen());
    }
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.REQUISITOS_VERSION_REGISTRADA, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("requisitos_version", id)
            .ip(ip)
            .detalle("tipoTramite", tipo.codigo())
            .detalle("numero", String.valueOf(numero))
            .construir());
    return repositorio.version(id).orElseThrow();
  }

  // ---------- solicitudes ----------

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Resumen> buscar(Filtro filtro) {
    if (filtro.pagina() < 0 || filtro.tamano() < 1 || filtro.tamano() > TAMANO_PAGINA_MAXIMO) {
      throw ErrorOperacion.datosInvalidos(
          "PAGINACION_INVALIDA", "La página debe ser 0 o mayor y el tamaño entre 1 y 100.");
    }
    return repositorio.buscar(
        new Filtro(
            texto(filtro.tipoTramite()),
            texto(filtro.periodo()),
            texto(filtro.texto()),
            filtro.pagina(),
            filtro.tamano()));
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Detalle detalle(long id) {
    return ensamblador.detalle(id);
  }

  /**
   * Registra una solicitud recibida. Guarda la versión del catálogo aplicable a la fecha de
   * recepción y, en casos especiales, el límite de materias vigente al registrar. Superar ese
   * límite solo se señala como advertencia: la solicitud se recibe igual (DEC-F-016).
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrar(SolicitudRegistro s, UsuarioAutenticado actor, String ip) {
    TipoTramite tipo = tipo(s.tipoTramite().strip());
    exigirHabilitado(tipo);
    if (s.fechaRecepcion().isAfter(hoy())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_FUTURA", "La fecha de recepción no puede ser posterior a hoy.");
    }
    List<MateriaSolicitada> materias =
        s.materias() == null
            ? List.of()
            : s.materias().stream()
                .map(m -> new MateriaSolicitada(m.materia().strip(), texto(m.grupo())))
                .toList();
    if (!tipo.casoEspecial() && (s.ppa() != null || !materias.isEmpty())) {
      // El PPA y el límite de materias se manejan solo en casos especiales (DEC-F-003).
      throw ErrorOperacion.datosInvalidos(
          "DATOS_SOLO_CASO_ESPECIAL",
          "El PPA y las materias solicitadas solo se registran en casos especiales académicos.");
    }
    Long limiteId = null;
    if (tipo.casoEspecial()) {
      limiteId = repositorio.limiteVigente(hoy()).map(ValorLimite::id).orElse(null);
    }
    Long versionId = repositorio.versionAplicable(tipo.codigo(), s.fechaRecepcion()).orElse(null);
    Instant ahora = reloj.instant();
    long id =
        repositorio.insertar(
            new NuevaSolicitud(
                tipo.codigo(),
                s.estudianteNombre().strip(),
                texto(s.estudianteRegistro()),
                s.periodo().strip(),
                s.fechaRecepcion(),
                texto(s.descripcion()),
                versionId,
                s.ppa(),
                limiteId),
            ahora,
            actor.id());
    int orden = 1;
    for (MateriaSolicitada m : materias) {
      repositorio.insertarMateria(id, orden++, m);
    }
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacionSolicitud.REGISTRO,
            s.fechaRecepcion(),
            null,
            null,
            null,
            null,
            null,
            null),
        ahora,
        actor.id());
    // La bitácora no guarda el nombre del estudiante ni el PPA (están en la solicitud).
    auditar(AccionAuditoria.SOLICITUD_REGISTRADA, actor, ip, id, "tipoTramite", tipo.codigo());
    return ensamblador.detalle(id);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarActuacion(
      long id, SolicitudActuacion s, UsuarioAutenticado actor, String ip) {
    bloquear(id);
    if (s.fechaEvento() != null && s.fechaEvento().isAfter(hoy())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_FUTURA", "La fecha de la actuación no puede ser posterior a hoy.");
    }
    TipoActuacionSolicitud tipo =
        s.tipo() == TipoNota.OBSERVACION
            ? TipoActuacionSolicitud.OBSERVACION
            : TipoActuacionSolicitud.ACTUACION;
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id, tipo, s.fechaEvento(), s.descripcion().strip(), null, null, null, null, null),
        reloj.instant(),
        actor.id());
    auditar(AccionAuditoria.SOLICITUD_ACTUACION_REGISTRADA, actor, ip, id, "tipo", tipo.name());
    return ensamblador.detalle(id);
  }

  /**
   * Registra que la solicitud se remitió a una unidad externa. No supone ninguna respuesta ni
   * decisión; la relación exacta de cada trámite con CPD/campus sigue pendiente (DEC-F-007).
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarDerivacion(
      long id, SolicitudDerivacion s, UsuarioAutenticado actor, String ip) {
    bloquear(id);
    exigirNoFutura(s.fechaDerivacion());
    validarEvidencia(id, s.adjuntoEvidenciaId(), s.correspondenciaId(), "EMITIDA");
    long actuacionId =
        repositorio.insertarActuacion(
            new NuevaActuacion(
                id,
                TipoActuacionSolicitud.DERIVACION_EXTERNA,
                s.fechaDerivacion(),
                texto(s.descripcion()),
                s.unidadDestino().strip(),
                null,
                null,
                s.adjuntoEvidenciaId(),
                s.correspondenciaId()),
            reloj.instant(),
            actor.id());
    auditar(
        AccionAuditoria.SOLICITUD_DERIVACION_REGISTRADA,
        actor,
        ip,
        id,
        "actuacion",
        String.valueOf(actuacionId));
    return ensamblador.detalle(id);
  }

  /**
   * Registra la respuesta de una unidad externa. El resultado se guarda tal como fue comunicado: no
   * cambia ningún estado, no se atribuye a la Dirección y no es una decisión del sistema.
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarRespuestaExterna(
      long id, SolicitudRespuestaExterna s, UsuarioAutenticado actor, String ip) {
    bloquear(id);
    exigirNoFutura(s.fechaRespuesta());
    if (s.derivacionId() != null
        && repositorio
            .tipoActuacion(s.derivacionId(), id)
            .filter(t -> t == TipoActuacionSolicitud.DERIVACION_EXTERNA)
            .isEmpty()) {
      throw ErrorOperacion.datosInvalidos(
          "DERIVACION_NO_VALIDA", "La derivación indicada no pertenece a esta solicitud.");
    }
    validarEvidencia(id, s.adjuntoEvidenciaId(), s.correspondenciaId(), "RECIBIDA");
    long actuacionId =
        repositorio.insertarActuacion(
            new NuevaActuacion(
                id,
                TipoActuacionSolicitud.RESPUESTA_EXTERNA,
                s.fechaRespuesta(),
                texto(s.descripcion()),
                s.unidadOrigen().strip(),
                texto(s.resultadoComunicado()),
                s.derivacionId(),
                s.adjuntoEvidenciaId(),
                s.correspondenciaId()),
            reloj.instant(),
            actor.id());
    auditar(
        AccionAuditoria.SOLICITUD_RESPUESTA_EXTERNA_REGISTRADA,
        actor,
        ip,
        id,
        "actuacion",
        String.valueOf(actuacionId));
    return ensamblador.detalle(id);
  }

  // ---------- apoyo ----------

  private void bloquear(long id) {
    if (!repositorio.bloquear(id)) {
      throw noEncontrada(id);
    }
  }

  private void validarEvidencia(
      long solicitudId, Long adjuntoId, Long correspondenciaId, String tipoCorrespondencia) {
    if (adjuntoId != null && !repositorio.adjuntoPertenece(adjuntoId, solicitudId)) {
      throw ErrorOperacion.datosInvalidos(
          "EVIDENCIA_NO_VALIDA",
          "El adjunto indicado como evidencia no pertenece a esta solicitud.");
    }
    if (correspondenciaId != null) {
      String tipo =
          repositorio
              .tipoCorrespondencia(correspondenciaId)
              .orElseThrow(() ->
                  ErrorOperacion.datosInvalidos(
                      "EVIDENCIA_NO_VALIDA",
                      "No existe el registro de correspondencia " + correspondenciaId + "."));
      if (!tipo.equals(tipoCorrespondencia)) {
        throw ErrorOperacion.datosInvalidos(
            "EVIDENCIA_NO_VALIDA",
            "RECIBIDA".equals(tipoCorrespondencia)
                ? "La evidencia de una respuesta externa debe ser correspondencia recibida."
                : "La evidencia de una derivación debe ser correspondencia emitida.");
      }
    }
  }

  private void exigirNoFutura(LocalDate fecha) {
    if (fecha.isAfter(hoy())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_FUTURA", "La fecha del evento no puede ser posterior a hoy.");
    }
  }

  private TipoTramite tipo(String codigo) {
    return repositorio
        .tipoTramite(codigo)
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "TIPO_TRAMITE_NO_ENCONTRADO", "No existe el tipo de trámite " + codigo + "."));
  }

  private static void exigirHabilitado(TipoTramite tipo) {
    if (!tipo.habilitado()) {
      throw ErrorOperacion.conflicto(
          "TIPO_TRAMITE_NO_HABILITADO",
          "El tipo de trámite «"
              + tipo.nombre()
              + "» no está habilitado: "
              + (tipo.nota() == null ? "falta validación institucional." : tipo.nota()));
    }
  }

  static ErrorOperacion noEncontrada(long id) {
    return EnsambladorSolicitud.noEncontrada(id);
  }

  private void auditar(
      AccionAuditoria accion, UsuarioAutenticado actor, String ip, long id, String... detalle) {
    EventoAuditoria.Builder evento =
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("solicitud", id)
            .ip(ip);
    for (int i = 0; i + 1 < detalle.length; i += 2) {
      evento.detalle(detalle[i], detalle[i + 1]);
    }
    auditoria.registrar(evento.construir());
  }

  static String texto(String valor) {
    if (valor == null) {
      return null;
    }
    String limpio = valor.strip();
    return limpio.isEmpty() ? null : limpio;
  }
}

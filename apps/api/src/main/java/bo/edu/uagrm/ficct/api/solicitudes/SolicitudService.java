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
 * <p>Solo se recibe mientras la temporada del trámite está abierta (DEC-F-020). La situación se
 * deduce de los hechos registrados (DEC-T-005) y los requisitos solo generan avisos. Derivaciones y
 * respuestas externas se guardan como eventos de otra unidad, con su resultado tal como fue
 * comunicado (DEC-F-007). Lo que resuelven las autoridades, las correcciones y la anulación están
 * en {@link ResolucionService}.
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
   * solicitudes ya registradas).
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
    exigirPaginacion(filtro.pagina(), filtro.tamano());
    return repositorio.buscar(
        new Filtro(
            texto(filtro.tipoTramite()),
            texto(filtro.periodo()),
            texto(filtro.texto()),
            filtro.situacion(),
            filtro.pagina(),
            filtro.tamano()));
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<String> periodos() {
    return repositorio.periodos();
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Detalle detalle(long id) {
    return ensamblador.detalle(id);
  }

  /**
   * Registra una solicitud recibida en una temporada abierta. Guarda la versión del catálogo
   * aplicable a la fecha de recepción y, en casos especiales, el límite de materias vigente al
   * registrar. Superar ese límite solo se señala como advertencia: la solicitud se recibe igual
   * (DEC-F-016).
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
    List<MateriaSolicitada> materias = materias(s.materias());
    exigirDatosDelTramite(tipo, texto(s.procedencia()) != null, materias);
    ensamblador.exigirTemporadaAbierta(tipo, s.periodo().strip(), s.fechaRecepcion());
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
                texto(s.procedencia()),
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
    ensamblador.exigirNoFutura(s.fechaDerivacion());
    ensamblador.validarEvidencia(id, s.adjuntoEvidenciaId(), s.correspondenciaId(), "EMITIDA");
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
    ensamblador.exigirNoFutura(s.fechaRespuesta());
    if (s.derivacionId() != null
        && repositorio
            .tipoActuacion(s.derivacionId(), id)
            .filter(t -> t == TipoActuacionSolicitud.DERIVACION_EXTERNA)
            .isEmpty()) {
      throw ErrorOperacion.datosInvalidos(
          "DERIVACION_NO_VALIDA", "La derivación indicada no pertenece a esta solicitud.");
    }
    ensamblador.validarEvidencia(id, s.adjuntoEvidenciaId(), s.correspondenciaId(), "RECIBIDA");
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

  static void exigirPaginacion(int pagina, int tamano) {
    if (pagina < 0 || tamano < 1 || tamano > TAMANO_PAGINA_MAXIMO) {
      throw ErrorOperacion.datosInvalidos(
          "PAGINACION_INVALIDA", "La página debe ser 0 o mayor y el tamaño entre 1 y 100.");
    }
  }

  private void bloquear(long id) {
    ensamblador.bloquearVigente(id);
  }

  static List<MateriaSolicitada> materias(List<MateriaSolicitada> materias) {
    return materias == null
        ? List.of()
        : materias.stream()
            .map(m -> new MateriaSolicitada(m.materia().strip(), texto(m.grupo())))
            .toList();
  }

  /** Cada trámite admite solo los datos que se usan para analizarlo. */
  static void exigirDatosDelTramite(
      TipoTramite tipo, boolean procedencia, List<MateriaSolicitada> materias) {
    String sobra =
        procedencia && !tipo.pideProcedencia()
            ? "La procedencia"
            : !materias.isEmpty() && !tipo.casoEspecial() ? "La lista de materias" : null;
    if (sobra != null) {
      throw ErrorOperacion.datosInvalidos(
          "DATO_NO_CORRESPONDE", sobra + " no se registra en «" + tipo.nombre() + "».");
    }
  }

  private TipoTramite tipo(String codigo) {
    return repositorio.tipoTramite(codigo).orElseThrow(() -> tipoNoEncontrado(codigo));
  }

  static ErrorOperacion tipoNoEncontrado(String codigo) {
    return ErrorOperacion.noEncontrado(
        "TIPO_TRAMITE_NO_ENCONTRADO", "No existe el tipo de trámite " + codigo + ".");
  }

  static void exigirHabilitado(TipoTramite tipo) {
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

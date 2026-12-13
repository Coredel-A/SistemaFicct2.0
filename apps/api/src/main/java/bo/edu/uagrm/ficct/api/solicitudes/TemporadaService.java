package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.Contenido;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.CambioFechas;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ClaseVentana;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.DetalleTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.EstadoTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.FilaTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaTemporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Pagina;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Temporada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoTramite;
import bo.edu.uagrm.ficct.api.solicitudes.TemporadaRepositorio.DatosFechas;
import bo.edu.uagrm.ficct.api.solicitudes.TemporadaRepositorio.FiltroSolicitudes;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Temporadas de recepción (DEC-F-020, CU-13): el Director o Coordinación abre un trámite para un
 * periodo con sus fechas; mientras está abierta se reciben solicitudes y, al cerrarse, la lista
 * pasa a la reunión de las autoridades. El orden por PPA es solo una forma de ver la lista: no
 * admite, rechaza ni prioriza.
 */
@Service
public class TemporadaService {

  static final String ADMINISTRAR = "hasAuthority('PERM_ADMINISTRAR_TEMPORADAS')";

  private final TemporadaRepositorio temporadas;
  private final SolicitudRepositorio solicitudes;
  private final ResolucionService resoluciones;
  private final EnsambladorSolicitud ensamblador;
  private final DocumentosPlanificacion documentos;
  private final RegistroAuditoria auditoria;
  private final TransactionTemplate transaccion;

  TemporadaService(
      TemporadaRepositorio temporadas,
      SolicitudRepositorio solicitudes,
      ResolucionService resoluciones,
      EnsambladorSolicitud ensamblador,
      DocumentosPlanificacion documentos,
      RegistroAuditoria auditoria,
      TransactionTemplate transaccion) {
    this.temporadas = temporadas;
    this.solicitudes = solicitudes;
    this.resoluciones = resoluciones;
    this.ensamblador = ensamblador;
    this.documentos = documentos;
    this.auditoria = auditoria;
    this.transaccion = transaccion;
  }

  @PreAuthorize(SolicitudService.CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Temporada> listar(
      String tipoTramite, EstadoTemporada estado, int pagina, int tamano) {
    SolicitudService.exigirPaginacion(pagina, tamano);
    return temporadas.temporadas(
        SolicitudService.texto(tipoTramite), estado, ensamblador.hoy(), pagina, tamano);
  }

  @PreAuthorize(SolicitudService.CONSULTAR)
  @Transactional(readOnly = true)
  public DetalleTemporada detalle(long id) {
    Temporada t = temporada(id);
    return new DetalleTemporada(t, temporadas.fechas(t.tipoTramite().codigo(), t.periodo()));
  }

  @PreAuthorize(SolicitudService.CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<FilaTemporada> solicitudes(long id, FiltroSolicitudes filtro) {
    SolicitudService.exigirPaginacion(filtro.pagina(), filtro.tamano());
    return temporadas.solicitudes(temporada(id), filtro);
  }

  /** Abre el documento que autoriza unas fechas de la temporada. */
  @PreAuthorize(SolicitudService.CONSULTAR)
  public Contenido documento(long id, long documentoId, UsuarioAutenticado actor, String ip) {
    boolean suyo =
        detalle(id).fechas().stream()
            .anyMatch(f -> f.archivo() != null && f.archivo().id() == documentoId);
    if (!suyo) {
      throw DocumentosPlanificacion.noEncontrado();
    }
    return documentos.abrir(documentoId, "temporada_tramite", id, actor, ip);
  }

  /** {@code documento} es opcional: el que autoriza las fechas, en PDF. */
  @PreAuthorize(ADMINISTRAR)
  public DetalleTemporada crear(
      NuevaTemporada s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    return conDocumento(documento, actor, ip, archivo -> crear(s, archivo, actor, ip));
  }

  private DetalleTemporada crear(
      NuevaTemporada s, ArchivoValidado archivo, UsuarioAutenticado actor, String ip) {
    TipoTramite tipo =
        solicitudes
            .tipoTramite(s.tipoTramite().strip())
            .orElseThrow(() -> SolicitudService.tipoNoEncontrado(s.tipoTramite()));
    SolicitudService.exigirHabilitado(tipo);
    exigirOrden(s.desde(), s.hasta());
    String periodo = s.periodo().strip();
    Instant ahora = ensamblador.reloj().instant();
    long id =
        temporadas
            .insertar(tipo.codigo(), periodo, ahora, actor.id())
            .orElseThrow(() ->
                ErrorOperacion.conflicto(
                    "TEMPORADA_YA_EXISTE",
                    "Ya hay una temporada de «"
                        + tipo.nombre()
                        + "» para el periodo "
                        + periodo
                        + ". Ábrala y amplíe su plazo."));
    temporadas.insertarFechas(
        tipo.codigo(),
        periodo,
        new DatosFechas(
            ClaseVentana.APERTURA, s.desde(), s.hasta(), guardar(archivo, ahora, actor)),
        ahora,
        actor.id());
    auditar(AccionAuditoria.TEMPORADA_CREADA, actor, ip, id, "tipoTramite", tipo.codigo());
    return detalle(id);
  }

  /** Amplía el plazo o corrige las fechas. Las anteriores se conservan. */
  @PreAuthorize(ADMINISTRAR)
  public DetalleTemporada cambiarFechas(
      long id, CambioFechas s, MultipartFile documento, UsuarioAutenticado actor, String ip) {
    return conDocumento(documento, actor, ip, archivo -> cambiarFechas(id, s, archivo, actor, ip));
  }

  private DetalleTemporada cambiarFechas(
      long id, CambioFechas s, ArchivoValidado archivo, UsuarioAutenticado actor, String ip) {
    temporadas.bloquear(id);
    Temporada actual = temporada(id);
    if (s.clase() == ClaseVentana.APERTURA) {
      throw ErrorOperacion.datosInvalidos(
          "CLASE_NO_VALIDA",
          "La temporada ya tiene apertura. Amplíe el plazo o corrija las fechas.");
    }
    boolean amplia = s.clase() == ClaseVentana.AMPLIACION;
    LocalDate desde = amplia ? actual.desde() : s.desde();
    if (desde == null) {
      throw ErrorOperacion.datosInvalidos("FECHA_REQUERIDA", "Indique la fecha de inicio.");
    }
    exigirOrden(desde, s.hasta());
    if (amplia && !s.hasta().isAfter(actual.hasta())) {
      throw ErrorOperacion.datosInvalidos(
          "AMPLIACION_NO_VALIDA", "La ampliación debe terminar después del cierre actual.");
    }
    Instant ahora = ensamblador.reloj().instant();
    temporadas.insertarFechas(
        actual.tipoTramite().codigo(),
        actual.periodo(),
        new DatosFechas(s.clase(), desde, s.hasta(), guardar(archivo, ahora, actor)),
        ahora,
        actor.id());
    auditar(AccionAuditoria.VENTANA_RECEPCION_REGISTRADA, actor, ip, id, "clase", s.clase().name());
    return detalle(id);
  }

  /** Pasa a revisión todas las solicitudes que siguen recibidas. */
  @PreAuthorize(ResolucionService.REVISAR)
  @Transactional
  public DetalleTemporada pasarARevision(long id, UsuarioAutenticado actor, String ip) {
    List<Long> recibidas = temporadas.recibidas(temporada(id));
    if (recibidas.isEmpty()) {
      throw ErrorOperacion.conflicto(
          "SIN_RECIBIDAS", "No hay solicitudes recibidas para pasar a revisión.");
    }
    recibidas.forEach(s -> resoluciones.iniciarRevision(s, actor, ip));
    return detalle(id);
  }

  /** Valida el documento antes de la transacción (un rechazo se audita) y descarta el temporal. */
  private DetalleTemporada conDocumento(
      MultipartFile documento,
      UsuarioAutenticado actor,
      String ip,
      Function<ArchivoValidado, DetalleTemporada> operacion) {
    ArchivoValidado archivo =
        documento == null
            ? null
            : documentos.validar(documento, "El documento está vacío.", actor, ip);
    try {
      return transaccion.execute(estado -> operacion.apply(archivo));
    } finally {
      documentos.descartar(archivo);
    }
  }

  private Long guardar(ArchivoValidado archivo, Instant ahora, UsuarioAutenticado actor) {
    return archivo == null ? null : documentos.guardar(archivo, ahora, actor.id());
  }

  private Temporada temporada(long id) {
    return temporadas
        .temporada(id, ensamblador.hoy())
        .orElseThrow(() ->
            ErrorOperacion.noEncontrado(
                "TEMPORADA_NO_ENCONTRADA", "No existe la temporada " + id + "."));
  }

  private static void exigirOrden(LocalDate desde, LocalDate hasta) {
    if (hasta.isBefore(desde)) {
      throw ErrorOperacion.datosInvalidos(
          "FECHAS_NO_VALIDAS", "El cierre no puede ser anterior al inicio.");
    }
  }

  private void auditar(
      AccionAuditoria accion,
      UsuarioAutenticado actor,
      String ip,
      long id,
      String clave,
      String valor) {
    auditoria.registrar(
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("temporada_tramite", id)
            .ip(ip)
            .detalle(clave, valor)
            .construir());
  }
}

package bo.edu.uagrm.ficct.api.correspondencia;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Detalle;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Pagina;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.Resumen;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudActuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRegistro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudReiterativa;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRelacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudRespuesta;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaDtos.SolicitudSeguimiento;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.Bloqueo;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.Filtro;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.NuevaActuacion;
import bo.edu.uagrm.ficct.api.correspondencia.CorrespondenciaRepositorio.NuevoRegistro;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro y seguimiento de correspondencia (FEAT-CORR-001; RF-05..RF-08; CU-05, CU-07, CU-08).
 *
 * <p>Reglas aplicadas sin inventar decisiones pendientes: no se genera correlativo oficial (la
 * referencia externa se guarda tal cual); no hay fecha de seguimiento por defecto ni plazo global;
 * la reiterativa se registra relacionada con el original y nunca se envía; no hay vocabulario de
 * estados; los metadatos no se editan ni anulan hasta aprobar esas reglas. Cada cambio deja una
 * entrada en el historial del oficio y en la bitácora, en la misma transacción.
 */
@Service
public class CorrespondenciaService {

  static final String CONSULTAR = "hasAuthority('PERM_CONSULTAR_CORRESPONDENCIA')";
  static final String REGISTRAR = "hasAuthority('PERM_REGISTRAR_CORRESPONDENCIA')";

  private static final int TAMANO_PAGINA_MAXIMO = 100;

  private final CorrespondenciaRepositorio repositorio;
  private final RegistroAuditoria auditoria;
  private final Clock reloj;
  private final ZoneId zona;

  public CorrespondenciaService(
      CorrespondenciaRepositorio repositorio,
      RegistroAuditoria auditoria,
      Clock reloj,
      @Value("${ficct.zona-horaria}") ZoneId zona) {
    this.repositorio = repositorio;
    this.auditoria = auditoria;
    this.reloj = reloj;
    this.zona = zona;
  }

  /** Fecha de hoy en la zona horaria institucional (para comparar fechas de seguimiento). */
  LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), zona);
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Pagina<Resumen> buscar(Filtro filtro) {
    if (filtro.pagina() < 0 || filtro.tamano() < 1 || filtro.tamano() > TAMANO_PAGINA_MAXIMO) {
      throw ErrorOperacion.datosInvalidos(
          "PAGINACION_INVALIDA", "La página debe ser 0 o mayor y el tamaño entre 1 y 100.");
    }
    if (filtro.registradoDesde() != null
        && filtro.registradoHasta() != null
        && filtro.registradoDesde().isAfter(filtro.registradoHasta())) {
      throw ErrorOperacion.datosInvalidos(
          "RANGO_FECHAS_INVALIDO", "La fecha «desde» no puede ser posterior a «hasta».");
    }
    return repositorio.buscar(filtro, hoy(), zona);
  }

  /** Oficios con fecha de seguimiento alcanzada y sin respuesta registrada (RF-08). */
  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public List<Resumen> alertas() {
    return repositorio.alertas(hoy());
  }

  @PreAuthorize(CONSULTAR)
  @Transactional(readOnly = true)
  public Detalle detalle(long id) {
    return repositorio.detalle(id, hoy()).orElseThrow(() -> noEncontrada(id));
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrar(SolicitudRegistro s, UsuarioAutenticado actor, String ip) {
    validarFechas(s.tipo(), s.fechaRecepcion(), s.fechaEmision());
    NuevoRegistro registro =
        new NuevoRegistro(
            s.tipo(),
            texto(s.referenciaExterna()),
            texto(s.asunto()),
            texto(s.resumen()),
            texto(s.remitente()),
            texto(s.destinatario()),
            texto(s.unidadRelacionada()),
            s.fechaDocumento(),
            s.fechaRecepcion(),
            s.fechaEmision(),
            s.fechaSeguimiento());
    long id = crear(registro, actor);
    auditar(AccionAuditoria.CORRESPONDENCIA_REGISTRADA, actor, ip, id, "tipo", s.tipo().name());
    return detalle(id);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarActuacion(
      long id, SolicitudActuacion s, UsuarioAutenticado actor, String ip) {
    bloquear(id);
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.ACTUACION,
            s.fechaActuacion(),
            s.descripcion().strip(),
            null,
            null,
            null,
            null,
            null),
        ahora(),
        actor.id());
    auditar(AccionAuditoria.ACTUACION_REGISTRADA, actor, ip, id);
    return detalle(id);
  }

  /**
   * Registra la respuesta de otra unidad. Es un dato externo, no una decisión interna; se vincula
   * al oficio y, si se indica, a su evidencia (un adjunto del oficio o una correspondencia
   * recibida).
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarRespuesta(
      long id, SolicitudRespuesta s, UsuarioAutenticado actor, String ip) {
    bloquear(id);
    if (s.adjuntoEvidenciaId() != null
        && !repositorio.adjuntoPertenece(s.adjuntoEvidenciaId(), id)) {
      throw ErrorOperacion.datosInvalidos(
          "EVIDENCIA_NO_VALIDA", "El adjunto indicado como evidencia no pertenece a este oficio.");
    }
    Long respuestaId = s.correspondenciaRespuestaId();
    if (respuestaId != null) {
      if (respuestaId == id) {
        throw ErrorOperacion.datosInvalidos(
            "RELACION_MISMO_REGISTRO", "Un oficio no puede ser su propia respuesta.");
      }
      TipoCorrespondencia tipo =
          repositorio.tipoDe(respuestaId).orElseThrow(() -> noEncontrada(respuestaId));
      if (tipo != TipoCorrespondencia.RECIBIDA) {
        throw ErrorOperacion.datosInvalidos(
            "RESPUESTA_NO_RECIBIDA",
            "La respuesta de otra unidad debe ser un registro de correspondencia recibida.");
      }
    }
    Instant ahora = ahora();
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.RESPUESTA_EXTERNA,
            s.fechaRespuesta(),
            texto(s.descripcion()),
            s.origenExterno().strip(),
            s.adjuntoEvidenciaId(),
            respuestaId,
            null,
            null),
        ahora,
        actor.id());
    repositorio.marcarRespuesta(id, ahora);
    if (respuestaId != null
        && !repositorio.existeRelacion(id, respuestaId, TipoRelacion.RELACIONADA_CON)) {
      repositorio.insertarRelacion(
          respuestaId, id, TipoRelacion.RELACIONADA_CON, ahora, actor.id());
    }
    auditar(AccionAuditoria.RESPUESTA_REGISTRADA, actor, ip, id);
    return detalle(id);
  }

  /**
   * Registra una reiterativa como nueva correspondencia emitida relacionada con el original. No la
   * envía ni calcula plazos (DEC-F-015). Devuelve el detalle de la reiterativa.
   */
  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle registrarReiterativa(
      long originalId, SolicitudReiterativa s, UsuarioAutenticado actor, String ip) {
    bloquear(originalId);
    NuevoRegistro registro =
        new NuevoRegistro(
            TipoCorrespondencia.EMITIDA,
            texto(s.referenciaExterna()),
            texto(s.asunto()),
            texto(s.resumen()),
            null,
            texto(s.destinatario()),
            texto(s.unidadRelacionada()),
            s.fechaDocumento(),
            null,
            s.fechaEmision(),
            s.fechaSeguimiento());
    long reiterativaId = crear(registro, actor);
    Instant ahora = ahora();
    repositorio.insertarRelacion(
        reiterativaId, originalId, TipoRelacion.REITERATIVA_DE, ahora, actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            originalId,
            TipoActuacion.REITERATIVA_REGISTRADA,
            null,
            null,
            null,
            null,
            reiterativaId,
            null,
            null),
        ahora,
        actor.id());
    auditar(
        AccionAuditoria.REITERATIVA_REGISTRADA,
        actor,
        ip,
        reiterativaId,
        "oficioOriginal",
        String.valueOf(originalId));
    return detalle(reiterativaId);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle actualizarSeguimiento(
      long id, SolicitudSeguimiento s, UsuarioAutenticado actor, String ip) {
    Bloqueo actual = bloquear(id);
    LocalDate nueva = s.fechaSeguimiento();
    if (Objects.equals(actual.fechaSeguimiento(), nueva)) {
      return detalle(id);
    }
    repositorio.actualizarSeguimiento(id, nueva);
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.SEGUIMIENTO_ACTUALIZADO,
            null,
            null,
            null,
            null,
            null,
            fecha(actual.fechaSeguimiento()),
            fecha(nueva)),
        ahora(),
        actor.id());
    auditar(
        AccionAuditoria.SEGUIMIENTO_ACTUALIZADO,
        actor,
        ip,
        id,
        "anterior",
        String.valueOf(fecha(actual.fechaSeguimiento())),
        "nueva",
        String.valueOf(fecha(nueva)));
    return detalle(id);
  }

  @PreAuthorize(REGISTRAR)
  @Transactional
  public Detalle relacionar(long id, SolicitudRelacion s, UsuarioAutenticado actor, String ip) {
    long otroId = s.correspondenciaId();
    if (otroId == id) {
      throw ErrorOperacion.datosInvalidos(
          "RELACION_MISMO_REGISTRO", "Un registro no se puede relacionar consigo mismo.");
    }
    // Se bloquean en orden de id para evitar bloqueos cruzados.
    bloquear(Math.min(id, otroId));
    bloquear(Math.max(id, otroId));
    if (repositorio.existeRelacion(id, otroId, TipoRelacion.RELACIONADA_CON)) {
      throw ErrorOperacion.conflicto("RELACION_EXISTENTE", "Los registros ya están relacionados.");
    }
    Instant ahora = ahora();
    repositorio.insertarRelacion(id, otroId, TipoRelacion.RELACIONADA_CON, ahora, actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id, TipoActuacion.RELACION_REGISTRADA, null, null, null, null, otroId, null, null),
        ahora,
        actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            otroId, TipoActuacion.RELACION_REGISTRADA, null, null, null, null, id, null, null),
        ahora,
        actor.id());
    auditar(
        AccionAuditoria.RELACION_REGISTRADA,
        actor,
        ip,
        id,
        "relacionadoCon",
        String.valueOf(otroId));
    return detalle(id);
  }

  private long crear(NuevoRegistro registro, UsuarioAutenticado actor) {
    Instant ahora = ahora();
    long id = repositorio.insertar(registro, ahora, actor.id());
    repositorio.insertarActuacion(
        new NuevaActuacion(
            id,
            TipoActuacion.REGISTRO,
            null,
            null,
            null,
            null,
            null,
            null,
            fecha(registro.fechaSeguimiento())),
        ahora,
        actor.id());
    return id;
  }

  Bloqueo bloquear(long id) {
    return repositorio.bloquear(id).orElseThrow(() -> noEncontrada(id));
  }

  private static void validarFechas(
      TipoCorrespondencia tipo, LocalDate fechaRecepcion, LocalDate fechaEmision) {
    if (fechaRecepcion != null && tipo != TipoCorrespondencia.RECIBIDA) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_NO_CORRESPONDE", "La fecha de recepción solo corresponde a oficios recibidos.");
    }
    if (fechaEmision != null && tipo != TipoCorrespondencia.EMITIDA) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_NO_CORRESPONDE", "La fecha de emisión solo corresponde a oficios emitidos.");
    }
  }

  static ErrorOperacion noEncontrada(long id) {
    return ErrorOperacion.noEncontrado(
        "CORRESPONDENCIA_NO_ENCONTRADA", "No existe el registro de correspondencia " + id + ".");
  }

  private Instant ahora() {
    return reloj.instant();
  }

  /**
   * Registra el evento en la bitácora (misma transacción que el cambio). El detalle se pasa como
   * pares clave/valor y nunca incluye contenido de documentos ni datos personales del oficio.
   */
  private void auditar(
      AccionAuditoria accion,
      UsuarioAutenticado actor,
      String ip,
      long entidadId,
      String... detalle) {
    EventoAuditoria.Builder evento =
        EventoAuditoria.de(accion, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("correspondencia", entidadId)
            .ip(ip);
    for (int i = 0; i + 1 < detalle.length; i += 2) {
      evento.detalle(detalle[i], detalle[i + 1]);
    }
    auditoria.registrar(evento.construir());
  }

  private static String texto(String valor) {
    if (valor == null) {
      return null;
    }
    String limpio = valor.strip();
    return limpio.isEmpty() ? null : limpio;
  }

  private static String fecha(LocalDate fecha) {
    return fecha == null ? null : fecha.toString();
  }
}

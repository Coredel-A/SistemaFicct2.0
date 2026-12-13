package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.ResolucionRepositorio.Datos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Cambio;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevaDeterminacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Requisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.ResultadoDeterminacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.RevisionRequisitos;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SituacionRequisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SituacionSolicitud;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudAnulacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudCorreccion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.SolicitudFinalizacion;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.VerificacionRequisito;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.NuevaActuacion;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verificación de requisitos, determinación de las autoridades, corrección y anulación de una
 * solicitud (RF-11, RF-12, RF-13; CU-10, CU-11). Todo queda en el historial. La determinación es un
 * hecho que se registra: nunca se calcula ni depende del PPA, los cupos o los requisitos.
 */
@Service
public class ResolucionService {

  static final String CORREGIR = "hasAuthority('PERM_CORREGIR_SOLICITUDES')";
  static final String ANULAR = "hasAuthority('PERM_ANULAR_SOLICITUDES')";
  static final String REVISAR = "hasAuthority('PERM_REVISAR_SOLICITUDES')";
  static final String DETERMINAR = "hasAuthority('PERM_REGISTRAR_DETERMINACIONES')";

  private final SolicitudRepositorio repositorio;
  private final ResolucionRepositorio resoluciones;
  private final EnsambladorSolicitud ensamblador;
  private final RegistroAuditoria auditoria;

  ResolucionService(
      SolicitudRepositorio repositorio,
      ResolucionRepositorio resoluciones,
      EnsambladorSolicitud ensamblador,
      RegistroAuditoria auditoria) {
    this.repositorio = repositorio;
    this.resoluciones = resoluciones;
    this.ensamblador = ensamblador;
    this.auditoria = auditoria;
  }

  /** Anota qué requisitos se cumplen, faltan o no aplican. Solo guarda los que cambian. */
  @PreAuthorize(SolicitudService.REGISTRAR)
  @Transactional
  public Detalle verificarRequisitos(
      long id, RevisionRequisitos s, UsuarioAutenticado actor, String ip) {
    ensamblador.bloquearVigente(id);
    Detalle actual = ensamblador.detalle(id);
    Set<Long> aplicables =
        actual.requisitos() == null
            ? Set.of()
            : actual.requisitos().requisitos().stream()
                .map(Requisito::id)
                .collect(Collectors.toSet());
    Map<Long, SituacionRequisito> anteriores = new HashMap<>();
    actual.verificaciones().forEach(v -> anteriores.put(v.requisitoId(), v.situacion()));
    Map<Long, VerificacionRequisito> nuevas = new java.util.LinkedHashMap<>();
    for (VerificacionRequisito v : s.requisitos()) {
      if (!aplicables.contains(v.requisitoId())) {
        throw ErrorOperacion.datosInvalidos(
            "REQUISITO_NO_VALIDO", "Uno de los requisitos no corresponde a esta solicitud.");
      }
      nuevas.put(v.requisitoId(), v);
    }
    List<VerificacionRequisito> cambios =
        nuevas.values().stream()
            .filter(v -> v.situacion() != anteriores.get(v.requisitoId()))
            .toList();
    String observacion = SolicitudService.texto(s.observacion());
    if (cambios.isEmpty() && observacion == null) {
      throw sinCambios();
    }
    long actuacionId =
        actuacion(id, TipoActuacionSolicitud.REQUISITOS_REVISADOS, null, observacion, actor);
    cambios.forEach(v -> resoluciones.insertarVerificacion(id, actuacionId, v));
    auditar(
        AccionAuditoria.SOLICITUD_REQUISITOS_VERIFICADOS,
        actor,
        ip,
        id,
        "requisitos",
        String.valueOf(cambios.size()));
    return ensamblador.detalle(id);
  }

  /** Pasa a revisión una solicitud recibida u observada. */
  @PreAuthorize(REVISAR)
  @Transactional
  public Detalle iniciarRevision(long id, UsuarioAutenticado actor, String ip) {
    ensamblador.bloquearVigente(id);
    exigirSituacion(
        id,
        Set.of(SituacionSolicitud.RECIBIDA, SituacionSolicitud.OBSERVADA),
        "Solo pasan a revisión las solicitudes recibidas u observadas.");
    actuacion(id, TipoActuacionSolicitud.EN_REVISION, null, null, actor);
    auditar(AccionAuditoria.SOLICITUD_EN_REVISION, actor, ip, id);
    return ensamblador.detalle(id);
  }

  /** Da por terminado el trámite de una solicitud aprobada o rechazada. */
  @PreAuthorize(REVISAR)
  @Transactional
  public Detalle finalizar(long id, SolicitudFinalizacion s, UsuarioAutenticado actor, String ip) {
    ensamblador.bloquearVigente(id);
    exigirSituacion(
        id,
        Set.of(SituacionSolicitud.APROBADA, SituacionSolicitud.RECHAZADA),
        "Solo se finalizan las solicitudes aprobadas o rechazadas.");
    actuacion(
        id,
        TipoActuacionSolicitud.FINALIZACION,
        null,
        SolicitudService.texto(s.descripcion()),
        actor);
    auditar(AccionAuditoria.SOLICITUD_FINALIZADA, actor, ip, id);
    return ensamblador.detalle(id);
  }

  private void exigirSituacion(long id, Set<SituacionSolicitud> admitidas, String mensaje) {
    if (!admitidas.contains(resoluciones.situacion(id))) {
      throw ErrorOperacion.conflicto("SITUACION_NO_VALIDA", mensaje);
    }
  }

  /**
   * Registra lo que resolvieron las autoridades. Una determinación nueva no borra las anteriores:
   * una solicitud rechazada u observada puede corregirse y volver a resolverse.
   */
  @PreAuthorize(DETERMINAR)
  @Transactional
  public Detalle registrarDeterminacion(
      long id, NuevaDeterminacion s, UsuarioAutenticado actor, String ip) {
    ensamblador.bloquearVigente(id);
    ensamblador.exigirNoFutura(s.fecha());
    if (s.fecha().isBefore(ensamblador.detalle(id).fechaRecepcion())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_NO_VALIDA", "La determinación no puede ser anterior a la recepción.");
    }
    String motivo = SolicitudService.texto(s.motivo());
    if (motivo == null && s.resultado() != ResultadoDeterminacion.APROBADA) {
      throw ErrorOperacion.datosInvalidos(
          "MOTIVO_REQUERIDO", "Indique el motivo del rechazo u observación.");
    }
    ensamblador.validarEvidencia(id, s.adjuntoEvidenciaId(), s.correspondenciaId(), null);
    long actuacionId =
        repositorio.insertarActuacion(
            new NuevaActuacion(
                id,
                TipoActuacionSolicitud.DETERMINACION,
                s.fecha(),
                motivo,
                null,
                null,
                null,
                s.adjuntoEvidenciaId(),
                s.correspondenciaId()),
            ahora(),
            actor.id());
    resoluciones.insertarDeterminacion(id, actuacionId, s, motivo);
    auditar(
        AccionAuditoria.SOLICITUD_DETERMINACION_REGISTRADA,
        actor,
        ip,
        id,
        "resultado",
        s.resultado().name());
    return ensamblador.detalle(id);
  }

  /**
   * Corrige datos de la solicitud y guarda los anteriores. La lista de requisitos y el límite de
   * materias aplicados no cambian. El trámite no se corrige: se anula y se registra de nuevo.
   */
  @PreAuthorize(CORREGIR)
  @Transactional
  public Detalle corregir(long id, SolicitudCorreccion s, UsuarioAutenticado actor, String ip) {
    ensamblador.bloquearVigente(id);
    Detalle actual = ensamblador.detalle(id);
    exigirVersion(actual, s.version());
    ensamblador.exigirNoFutura(s.fechaRecepcion());
    List<MateriaSolicitada> materias = SolicitudService.materias(s.materias());
    Datos nuevos =
        new Datos(
            s.estudianteNombre().strip(),
            SolicitudService.texto(s.estudianteRegistro()),
            s.periodo().strip(),
            s.fechaRecepcion(),
            SolicitudService.texto(s.descripcion()),
            s.ppa(),
            SolicitudService.texto(s.procedencia()));
    SolicitudService.exigirDatosDelTramite(
        actual.tipoTramite(), nuevos.procedencia() != null, materias);
    boolean otroPeriodo = !nuevos.periodo().equals(actual.periodo());
    if (otroPeriodo || !nuevos.fechaRecepcion().equals(actual.fechaRecepcion())) {
      ensamblador.exigirFechaEnTemporada(
          actual.tipoTramite(), nuevos.periodo(), nuevos.fechaRecepcion(), otroPeriodo);
    }

    List<Cambio> cambios = new ArrayList<>();
    comparar(cambios, "Estudiante", actual.estudianteNombre(), nuevos.estudianteNombre());
    comparar(
        cambios,
        "Registro universitario",
        actual.estudianteRegistro(),
        nuevos.estudianteRegistro());
    comparar(cambios, "Periodo", actual.periodo(), nuevos.periodo());
    comparar(
        cambios,
        "Fecha de recepción",
        actual.fechaRecepcion().toString(),
        nuevos.fechaRecepcion().toString());
    comparar(cambios, "Descripción", actual.descripcion(), nuevos.descripcion());
    if (!mismoNumero(actual.ppa(), nuevos.ppa())) {
      comparar(cambios, "PPA", numero(actual.ppa()), numero(nuevos.ppa()));
    }
    comparar(cambios, "Procedencia", actual.procedencia(), nuevos.procedencia());
    boolean cambianMaterias = !materias.equals(actual.materias());
    if (cambianMaterias) {
      comparar(cambios, "Materias", lista(actual.materias()), lista(materias));
    }
    if (cambios.isEmpty()) {
      throw sinCambios();
    }

    long actuacionId =
        actuacion(id, TipoActuacionSolicitud.CORRECCION, null, s.motivo().strip(), actor);
    cambios.forEach(c -> resoluciones.insertarCorreccion(id, actuacionId, c));
    resoluciones.autorizarCambio(id);
    resoluciones.actualizar(id, nuevos);
    if (cambianMaterias) {
      resoluciones.borrarMaterias(id);
      int orden = 1;
      for (MateriaSolicitada m : materias) {
        repositorio.insertarMateria(id, orden++, m);
      }
    }
    // La bitácora registra qué campos cambiaron, no sus valores.
    auditar(
        AccionAuditoria.SOLICITUD_CORREGIDA,
        actor,
        ip,
        id,
        "campos",
        cambios.stream().map(Cambio::etiqueta).collect(Collectors.joining(",")));
    return ensamblador.detalle(id);
  }

  /** Anula la solicitud: se conserva completa y de solo lectura. No se revierte. */
  @PreAuthorize(ANULAR)
  @Transactional
  public Detalle anular(long id, SolicitudAnulacion s, UsuarioAutenticado actor, String ip) {
    ensamblador.bloquearVigente(id);
    exigirVersion(ensamblador.detalle(id), s.version());
    String motivo = s.motivo().strip();
    actuacion(id, TipoActuacionSolicitud.ANULACION, null, motivo, actor);
    resoluciones.autorizarCambio(id);
    resoluciones.anular(id, ahora(), actor.id(), motivo);
    auditar(AccionAuditoria.SOLICITUD_ANULADA, actor, ip, id);
    return ensamblador.detalle(id);
  }

  // ---------- apoyo ----------

  private Instant ahora() {
    return ensamblador.reloj().instant();
  }

  private long actuacion(
      long id,
      TipoActuacionSolicitud tipo,
      LocalDate fecha,
      String descripcion,
      UsuarioAutenticado actor) {
    return repositorio.insertarActuacion(
        new NuevaActuacion(id, tipo, fecha, descripcion, null, null, null, null, null),
        ahora(),
        actor.id());
  }

  private static void exigirVersion(Detalle actual, int version) {
    if (actual.version() != version) {
      throw ErrorOperacion.conflicto(
          "VERSION_DESACTUALIZADA",
          "Otra persona cambió esta solicitud. Vuelva a abrirla para ver los datos actuales.");
    }
  }

  private static ErrorOperacion sinCambios() {
    return ErrorOperacion.datosInvalidos("SIN_CAMBIOS", "No hay ningún cambio que guardar.");
  }

  private static void comparar(List<Cambio> cambios, String campo, String anterior, String nuevo) {
    if (!Objects.equals(anterior, nuevo)) {
      cambios.add(new Cambio(campo, anterior, nuevo));
    }
  }

  private static boolean mismoNumero(BigDecimal a, BigDecimal b) {
    return a == null || b == null ? a == b : a.compareTo(b) == 0;
  }

  private static String numero(BigDecimal valor) {
    return valor == null ? null : valor.toPlainString();
  }

  private static String lista(List<MateriaSolicitada> materias) {
    return materias.isEmpty()
        ? null
        : materias.stream()
            .map(m -> m.grupo() == null ? m.materia() : m.materia() + " (" + m.grupo() + ")")
            .collect(Collectors.joining(", "));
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
}

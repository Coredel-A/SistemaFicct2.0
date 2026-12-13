package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LimiteAplicado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.RecepcionAplicable;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.TipoTramite;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.Fila;
import bo.edu.uagrm.ficct.api.solicitudes.TemporadaRepositorio.Fechas;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Arma el detalle de una solicitud y reúne las comprobaciones comunes a los servicios de
 * solicitudes. Sin autorización propia: solo lo usan servicios que ya autorizaron la operación y
 * abrieron la transacción.
 */
@Component
class EnsambladorSolicitud {

  private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final SolicitudRepositorio repositorio;
  private final ResolucionRepositorio resoluciones;
  private final TemporadaRepositorio temporadas;
  private final Clock reloj;
  private final ZoneId zona;

  EnsambladorSolicitud(
      SolicitudRepositorio repositorio,
      ResolucionRepositorio resoluciones,
      TemporadaRepositorio temporadas,
      Clock reloj,
      @Value("${ficct.zona-horaria}") ZoneId zona) {
    this.repositorio = repositorio;
    this.resoluciones = resoluciones;
    this.temporadas = temporadas;
    this.reloj = reloj;
    this.zona = zona;
  }

  Clock reloj() {
    return reloj;
  }

  /** Fecha de hoy en la zona horaria institucional. */
  LocalDate hoy() {
    return LocalDate.ofInstant(reloj.instant(), zona);
  }

  /** Bloquea la solicitud para cambiarla; falla si no existe o está anulada. */
  void bloquearVigente(long id) {
    boolean anulada = repositorio.bloquear(id).orElseThrow(() -> noEncontrada(id));
    if (anulada) {
      throw ErrorOperacion.conflicto(
          "SOLICITUD_ANULADA", "La solicitud está anulada: se conserva solo para consulta.");
    }
  }

  void exigirNoFutura(LocalDate fecha) {
    if (fecha.isAfter(hoy())) {
      throw ErrorOperacion.datosInvalidos("FECHA_FUTURA", "La fecha no puede ser posterior a hoy.");
    }
  }

  /**
   * Comprueba la evidencia opcional: un documento de la solicitud o un registro de correspondencia
   * del tipo indicado ({@code null}: cualquiera).
   */
  void validarEvidencia(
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
      if (tipoCorrespondencia != null && !tipo.equals(tipoCorrespondencia)) {
        throw ErrorOperacion.datosInvalidos(
            "EVIDENCIA_NO_VALIDA",
            "RECIBIDA".equals(tipoCorrespondencia)
                ? "La evidencia de una respuesta externa debe ser correspondencia recibida."
                : "La evidencia de una derivación debe ser correspondencia emitida.");
      }
    }
  }

  /** Solo se recibe mientras la temporada está abierta; para recibir más, se amplía su plazo. */
  void exigirTemporadaAbierta(TipoTramite tipo, String periodo, LocalDate recibida) {
    Fechas f = exigirFechaEnTemporada(tipo, periodo, recibida, true);
    if (hoy().isAfter(f.hasta())) {
      throw ErrorOperacion.conflicto(
          "TEMPORADA_CERRADA",
          "La temporada cerró el "
              + DIA.format(f.hasta())
              + ". Para recibir más solicitudes, amplíe su plazo.");
    }
  }

  /**
   * Comprueba que la fecha esté dentro de la temporada del trámite y periodo. Si no la hay, falla
   * cuando es {@code obligatoria} (las solicitudes anteriores a las temporadas no la tienen).
   */
  Fechas exigirFechaEnTemporada(
      TipoTramite tipo, String periodo, LocalDate recibida, boolean obligatoria) {
    if (temporadas.idDe(tipo.codigo(), periodo).isEmpty()) {
      if (!obligatoria) {
        return null;
      }
      throw ErrorOperacion.conflicto(
          "SIN_TEMPORADA",
          "No hay una temporada de «" + tipo.nombre() + "» para el periodo " + periodo + ".");
    }
    Fechas f = temporadas.fechasAplicables(tipo.codigo(), periodo).orElseThrow();
    if (recibida.isBefore(f.desde()) || recibida.isAfter(f.hasta())) {
      throw ErrorOperacion.datosInvalidos(
          "FECHA_FUERA_DE_TEMPORADA",
          "La temporada recibe del "
              + DIA.format(f.desde())
              + " al "
              + DIA.format(f.hasta())
              + ": la fecha de recepción debe estar entre esas fechas.");
    }
    return f;
  }

  private RecepcionAplicable recepcion(Fila s) {
    return temporadas
        .fechasAplicables(s.tipoTramite().codigo(), s.periodo())
        .map(f ->
            new RecepcionAplicable(
                f.desde(),
                f.hasta(),
                s.fechaRecepcion().isBefore(f.desde()) || s.fechaRecepcion().isAfter(f.hasta())))
        .orElse(null);
  }

  Detalle detalle(long id) {
    Fila f = repositorio.fila(id).orElseThrow(() -> noEncontrada(id));
    List<MateriaSolicitada> materias = repositorio.materias(id);
    return new Detalle(
        f.id(),
        f.tipoTramite(),
        f.estudianteNombre(),
        f.estudianteRegistro(),
        f.periodo(),
        f.fechaRecepcion(),
        f.descripcion(),
        f.ppa(),
        f.procedencia(),
        materias,
        limiteAplicado(f.limiteMateriasId(), materias.size()),
        f.requisitosVersionId() == null
            ? null
            : repositorio.version(f.requisitosVersionId()).orElse(null),
        resoluciones.verificaciones(id),
        f.creadoEn(),
        f.creadoPor(),
        f.version(),
        resoluciones.situacion(id),
        resoluciones.determinaciones(id),
        recepcion(f),
        temporadas.idDe(f.tipoTramite().codigo(), f.periodo()).orElse(null),
        f.anulacion(),
        repositorio.indicadores(id),
        repositorio.adjuntos(id),
        repositorio.historial(id, resoluciones.cambios(id)));
  }

  /**
   * Límite aplicado al registrar la solicitud. Superarlo es solo una advertencia: no impide recibir
   * ni analizar la solicitud.
   */
  LimiteAplicado limiteAplicado(Long limiteId, int materias) {
    if (limiteId == null) {
      return null;
    }
    return repositorio
        .valorLimite(limiteId)
        .map(v ->
            new LimiteAplicado(v.id(), v.valor(), v.vigenteDesde(), materias, materias > v.valor()))
        .orElse(null);
  }

  static ErrorOperacion noEncontrada(long id) {
    return ErrorOperacion.noEncontrado(
        "SOLICITUD_NO_ENCONTRADA", "No existe la solicitud " + id + ".");
  }
}

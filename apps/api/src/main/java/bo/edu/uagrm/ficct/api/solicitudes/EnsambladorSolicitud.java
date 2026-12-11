package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.Detalle;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LimiteAplicado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.MateriaSolicitada;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudRepositorio.Fila;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Arma el detalle de una solicitud y da la fecha institucional. Sin autorización propia: solo lo
 * usan servicios que ya autorizaron la operación y abrieron la transacción.
 */
@Component
class EnsambladorSolicitud {

  private final SolicitudRepositorio repositorio;
  private final Clock reloj;
  private final ZoneId zona;

  EnsambladorSolicitud(
      SolicitudRepositorio repositorio, Clock reloj, @Value("${ficct.zona-horaria}") ZoneId zona) {
    this.repositorio = repositorio;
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
        materias,
        limiteAplicado(f.limiteMateriasId(), materias.size()),
        f.requisitosVersionId() == null
            ? null
            : repositorio.version(f.requisitosVersionId()).orElse(null),
        f.creadoEn(),
        f.creadoPor(),
        repositorio.indicadores(id),
        repositorio.adjuntos(id),
        repositorio.historial(id));
  }

  /**
   * Límite aplicado al registrar la solicitud. Superarlo es solo una advertencia: no impide recibir
   * ni analizar la solicitud.
   */
  private LimiteAplicado limiteAplicado(Long limiteId, int materias) {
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

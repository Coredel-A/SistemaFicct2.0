package bo.edu.uagrm.ficct.api.solicitudes;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.LimiteMaterias;
import bo.edu.uagrm.ficct.api.solicitudes.SolicitudDtos.NuevoLimiteMaterias;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Límite provisional de materias de los casos especiales (RF-14, CU-14, DEC-F-003), con historial.
 * Superarlo solo genera un aviso en la solicitud; no se aplica a otros trámites.
 */
@Service
public class CasosEspecialesService {

  static final String CONFIGURAR_LIMITE = "hasAuthority('PERM_CONFIGURAR_LIMITE_MATERIAS')";

  private final SolicitudRepositorio repositorio;
  private final EnsambladorSolicitud solicitudes;
  private final RegistroAuditoria auditoria;

  CasosEspecialesService(
      SolicitudRepositorio repositorio,
      EnsambladorSolicitud solicitudes,
      RegistroAuditoria auditoria) {
    this.repositorio = repositorio;
    this.solicitudes = solicitudes;
    this.auditoria = auditoria;
  }

  // ---------- límite de materias ----------

  @PreAuthorize(SolicitudService.CONSULTAR)
  @Transactional(readOnly = true)
  public LimiteMaterias limiteMaterias() {
    return new LimiteMaterias(
        repositorio.limiteVigente(solicitudes.hoy()).orElse(null), repositorio.historialLimite());
  }

  /**
   * Registra un valor nuevo del límite con vigencia, motivo, actor y fecha. No modifica valores
   * anteriores ni el límite ya aplicado a solicitudes registradas, y no admite vigencia
   * retroactiva.
   */
  @PreAuthorize(CONFIGURAR_LIMITE)
  @Transactional
  public LimiteMaterias cambiarLimite(NuevoLimiteMaterias s, UsuarioAutenticado actor, String ip) {
    if (s.vigenteDesde().isBefore(solicitudes.hoy())) {
      throw ErrorOperacion.datosInvalidos(
          "VIGENCIA_RETROACTIVA",
          "La vigencia no puede ser anterior a hoy: un cambio no reescribe periodos pasados.");
    }
    var anterior = repositorio.limiteVigente(solicitudes.hoy());
    long id =
        repositorio.insertarLimite(
            s.valor(),
            s.vigenteDesde(),
            s.motivo().strip(),
            SolicitudService.texto(s.fuente()),
            solicitudes.reloj().instant(),
            actor.id());
    auditoria.registrar(
        EventoAuditoria.de(AccionAuditoria.LIMITE_MATERIAS_MODIFICADO, ResultadoAuditoria.EXITO)
            .actor(actor.id(), actor.nombreUsuario())
            .entidad("parametro_historial", id)
            .ip(ip)
            .detalle("anterior", anterior.map(v -> String.valueOf(v.valor())).orElse("ninguno"))
            .detalle("nuevo", String.valueOf(s.valor()))
            .detalle("vigenteDesde", s.vigenteDesde().toString())
            .construir());
    return limiteMaterias();
  }
}

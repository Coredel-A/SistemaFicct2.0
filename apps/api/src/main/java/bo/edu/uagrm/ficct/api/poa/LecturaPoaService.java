package bo.edu.uagrm.ficct.api.poa;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr;
import bo.edu.uagrm.ficct.api.ocr.PropiedadesOcr;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion;
import bo.edu.uagrm.ficct.api.planificacion.DocumentosPlanificacion.ArchivoValidado;
import bo.edu.uagrm.ficct.api.poa.PoaDtos.LecturaPoa;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.util.concurrent.Semaphore;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Lee el PDF de un POA para completar su registro (RF-22, CU-22). Lee una copia temporal que se
 * borra al terminar; no guarda nada: el Director comprueba los datos y los registra. Solo usa el
 * servicio OCR local y la bitácora no incluye montos ni textos (RNF-08).
 */
@Service
public class LecturaPoaService {

  private final DocumentosPlanificacion documentos;
  private final PropiedadesOcr ocr;
  private final MotorOcr motor;
  private final RegistroAuditoria auditoria;

  /** Una lectura a la vez. Valor técnico inicial. */
  private final Semaphore turno = new Semaphore(1);

  LecturaPoaService(
      DocumentosPlanificacion documentos,
      PropiedadesOcr ocr,
      MotorOcr motor,
      RegistroAuditoria auditoria) {
    this.documentos = documentos;
    this.ocr = ocr;
    this.motor = motor;
    this.auditoria = auditoria;
  }

  @PreAuthorize(PoaService.REGISTRAR)
  public LecturaPoa leer(MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    ArchivoValidado copia = documentos.validar(archivo, "Elija el PDF del POA.", actor, ip);
    try {
      LecturaPoa lectura = leer(copia);
      if (lectura.actividades().isEmpty() && lectura.partidas().isEmpty()) {
        throw ErrorOperacion.datosInvalidos(
            "POA_NO_RECONOCIDO",
            "No se reconoció ninguna tabla de actividades o partidas en el documento. Puede"
                + " completar los datos a mano.");
      }
      auditoria.registrar(
          EventoAuditoria.de(AccionAuditoria.POA_DOCUMENTO_LEIDO, ResultadoAuditoria.EXITO)
              .actor(actor.id(), actor.nombreUsuario())
              .ip(ip)
              .detalle("digital", String.valueOf(lectura.digital()))
              .detalle("actividades", String.valueOf(lectura.actividades().size()))
              .detalle("partidas", String.valueOf(lectura.partidas().size()))
              .construir());
      return lectura;
    } finally {
      documentos.descartar(copia);
    }
  }

  private LecturaPoa leer(ArchivoValidado copia) {
    if (!ocr.habilitado()) {
      throw ErrorOperacion.conflicto(
          "LECTURA_DESHABILITADA",
          "La lectura de documentos no está habilitada. Complete los datos a mano.");
    }
    if (!turno.tryAcquire()) {
      throw noLeido("LECTURA_OCUPADA", "Se está leyendo otro POA. Intente en un momento.");
    }
    try {
      return LectorPoa.leer(motor.tablas(copia.temporal(), FormatoDocumento.PDF));
    } catch (MotorOcr.FalloOcr e) {
      throw noLeido(
          e.codigo(),
          "No se pudo leer el documento. Intente de nuevo o complete los datos a mano.");
    } finally {
      turno.release();
    }
  }

  private static ErrorOperacion noLeido(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.SERVICE_UNAVAILABLE, codigo, mensaje);
  }
}

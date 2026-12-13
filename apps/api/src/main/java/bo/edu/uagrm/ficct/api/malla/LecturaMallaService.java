package bo.edu.uagrm.ficct.api.malla;

import bo.edu.uagrm.ficct.api.auditoria.AccionAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.EventoAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.RegistroAuditoria;
import bo.edu.uagrm.ficct.api.auditoria.ResultadoAuditoria;
import bo.edu.uagrm.ficct.api.documentos.FormatoDocumento;
import bo.edu.uagrm.ficct.api.malla.BorradorDtos.LecturaMalla;
import bo.edu.uagrm.ficct.api.malla.DocumentoFuenteMalla.ArchivoValidado;
import bo.edu.uagrm.ficct.api.ocr.MotorOcr;
import bo.edu.uagrm.ficct.api.ocr.PropiedadesOcr;
import bo.edu.uagrm.ficct.api.seguridad.UsuarioAutenticado;
import bo.edu.uagrm.ficct.api.web.ErrorOperacion;
import java.io.IOException;
import java.util.concurrent.Semaphore;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Lee una malla de una hoja de cálculo, un PDF o una imagen para empezar un borrador (CU-18,
 * CU-24). El archivo se lee de una copia temporal que se borra al terminar: no se guarda nada, y lo
 * leído queda por comprobar.
 */
@Service
public class LecturaMallaService {

  private final DocumentoFuenteMalla documentos;
  private final PropiedadesOcr ocr;
  private final MotorOcr motor;
  private final RegistroAuditoria auditoria;

  /** Cada recuadro se lee aparte: una lectura a la vez. Valor técnico inicial. */
  private final Semaphore turno = new Semaphore(1);

  LecturaMallaService(
      DocumentoFuenteMalla documentos,
      PropiedadesOcr ocr,
      MotorOcr motor,
      RegistroAuditoria auditoria) {
    this.documentos = documentos;
    this.ocr = ocr;
    this.motor = motor;
    this.auditoria = auditoria;
  }

  @PreAuthorize(MallaService.ADMINISTRAR)
  public LecturaMalla leer(MultipartFile archivo, UsuarioAutenticado actor, String ip) {
    documentos.exigirCargaHabilitada();
    ArchivoValidado copia = documentos.validar(archivo);
    try {
      LecturaMalla lectura = leer(copia);
      if (lectura.materias().isEmpty()) {
        throw ErrorOperacion.datosInvalidos(
            "MALLA_NO_RECONOCIDA",
            "No se reconocieron materias en el archivo. Puede empezar la malla a mano.");
      }
      auditoria.registrar(
          EventoAuditoria.de(AccionAuditoria.MALLA_ARCHIVO_LEIDO, ResultadoAuditoria.EXITO)
              .actor(actor.id(), actor.nombreUsuario())
              .ip(ip)
              .detalle("formato", copia.formato().name())
              .detalle("materias", String.valueOf(lectura.materias().size()))
              .construir());
      return lectura;
    } finally {
      documentos.descartar(copia);
    }
  }

  private LecturaMalla leer(ArchivoValidado copia) {
    FormatoDocumento formato = copia.formato();
    if (formato == FormatoDocumento.XLSX || formato == FormatoDocumento.CSV) {
      try {
        return LectorHojaMalla.leer(HojaCalculo.leer(copia.temporal(), formato));
      } catch (IOException e) {
        throw ErrorOperacion.datosInvalidos(
            "HOJA_ILEGIBLE", "No se pudo leer la hoja de cálculo. Guárdela de nuevo en XLSX.");
      }
    }
    if (!MotorOcr.FORMATOS_ADMITIDOS.contains(formato)) {
      throw ErrorOperacion.datosInvalidos(
          "FORMATO_SIN_LECTURA", "La malla se lee de XLSX, CSV, PDF, JPG, PNG o TIFF.");
    }
    if (!ocr.habilitado()) {
      throw ErrorOperacion.conflicto(
          "LECTURA_DESHABILITADA",
          "La lectura de PDF e imágenes no está habilitada. Use una hoja de cálculo o empiece a"
              + " mano.");
    }
    if (!turno.tryAcquire()) {
      throw noLeido("LECTURA_OCUPADA", "Se está leyendo otra malla. Intente en un momento.");
    }
    try {
      return LectorDiagramaMalla.leer(motor.posiciones(copia.temporal(), formato));
    } catch (MotorOcr.FalloOcr e) {
      throw noLeido(e.codigo(), "No se pudo leer el archivo. Intente de nuevo o empiece a mano.");
    } finally {
      turno.release();
    }
  }

  private static ErrorOperacion noLeido(String codigo, String mensaje) {
    return new ErrorOperacion(HttpStatus.SERVICE_UNAVAILABLE, codigo, mensaje);
  }
}
